package axelotol.modules.impl.misc;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import net.minecraft.text.TextColor;
import axelotol.AxelotolClient;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.ChatReceivedEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.screens.hud.NotificationCenter;
import axelotol.util.Instance;
import axelotol.util.repository.friend.FriendUtils;
import axelotol.util.sounds.SoundManager;
import axelotol.util.theme.Palette;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "BetterChat", category = ModuleCategory.MISC, description = "Упоминания, друзья, анти-спам, время и полная история чата")
public class BetterChat extends ModuleStructure {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter TIME_FORMAT_SECONDS = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final long SPAM_WINDOW_MS = 15_000L;
    private static final int SPAM_LIMIT = 96;
    private static final int LINE_HEIGHT = 9;
    private static final int FRIEND_COLOR = 0x4FD98C;
    private static final String MODE_BACKGROUND = "Фон";
    private static final String MODE_COLOR = "Цвет";

    BooleanSetting mention = new BooleanSetting("Упоминания", "Выделяет твой ник в тексте сообщений")
            .setValue(true);

    SelectSetting mentionMode = new SelectSetting("Стиль выделения", "Фон под ником или перекраска")
            .value(MODE_BACKGROUND, MODE_COLOR)
            .selected(MODE_BACKGROUND)
            .visible(() -> mention.isValue());

    ColorSetting mentionColor = new ColorSetting("Цвет выделения", "Оттенок подсветки")
            .value(0xFFFFAA00)
            .setColorMode(ColorSetting.CLIENT_MODE)
            .visible(() -> mention.isValue());

    BooleanSetting mentionSound = new BooleanSetting("Звук упоминания", "Тихий сигнал, когда назвали твой ник")
            .setValue(true)
            .visible(() -> mention.isValue());

    BooleanSetting mentionToast = new BooleanSetting("Уведомление", "Всплывашка, если чат не открыт")
            .setValue(true)
            .visible(() -> mention.isValue());

    BooleanSetting friendHighlight = new BooleanSetting("Отмечать друзей", "Подсвечивает ник друга в сообщении")
            .setValue(true);

    BooleanSetting antiSpam = new BooleanSetting("Анти-спам", "Скрывает повторы и помечает их счётчиком")
            .setValue(true);

    BooleanSetting timestamp = new BooleanSetting("Время", "Добавляет время перед сообщением")
            .setValue(true);

    BooleanSetting timeSeconds = new BooleanSetting("Секунды", "Показывать секунды во времени")
            .setValue(false)
            .visible(() -> timestamp.isValue());

    BooleanSetting unlimitedHistory = new BooleanSetting("Полная история", "Снимает ванильный лимит строк")
            .setValue(true);

    private static final class Repeat {
        final String key;
        int count;
        long lastAt;

        Repeat(String key) {
            this.key = key;
            this.count = 1;
            this.lastAt = System.currentTimeMillis();
        }
    }

    private static final class Mark {
        final int start;
        final int end;
        final int color;

        Mark(int start, int end, int color) {
            this.start = start;
            this.end = end;
            this.color = color;
        }
    }

    private final List<Repeat> repeats = new ArrayList<>();

    private ChatHud.Backend backend;
    private int lineY;
    private float lineOpacity;
    private long mentionSignalAt;

    public static BetterChat getInstance() {
        return Instance.get(BetterChat.class);
    }

    public BetterChat() {
        super();
        settings(mention, mentionMode, mentionColor, mentionSound, mentionToast,
                friendHighlight, antiSpam, timestamp, timeSeconds, unlimitedHistory);
    }

    @Override
    public void deactivate() {
        repeats.clear();
        backend = null;
    }

    public boolean isUnlimitedHistoryEnabled() {
        return isState() && unlimitedHistory.isValue();
    }

    private int accentColor() {
        if (mentionColor.isClientMode()) {
            return Palette.accent() & 0xFFFFFF;
        }
        return mentionColor.getColorNoAlpha() & 0xFFFFFF;
    }

    private static boolean isClientLine(String plain) {
        if (plain == null || plain.isEmpty()) {
            return false;
        }
        int index = 0;
        while (index < plain.length() && Character.isWhitespace(plain.charAt(index))) {
            index++;
        }
        return plain.startsWith(AxelotolClient.CHAT_NAME, index);
    }

    private static String selfName() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) {
            return "";
        }
        String name = client.player.getGameProfile() != null ? client.player.getGameProfile().name() : null;
        if (name == null || name.isBlank()) {
            name = client.player.getName().getString();
        }
        return name == null ? "" : name;
    }

    private static int senderEnd(String plain) {
        int angle = plain.indexOf('>');
        if (angle > 0 && angle < plain.length() - 1) {
            return angle + 1;
        }
        int colon = plain.indexOf(':');
        if (colon > 0 && colon < plain.length() - 1) {
            return colon + 1;
        }
        return 0;
    }

    @EventHandler
    public void onChatReceived(ChatReceivedEvent event) {
        if (!isState()) {
            return;
        }
        String raw = event.getMessage();
        if (raw == null || raw.isBlank() || isClientLine(raw)) {
            return;
        }

        if (mention.isValue()) {
            signalMention(raw);
        }

        if (!antiSpam.isValue()) {
            return;
        }

        String key = body(raw);
        if (key.isEmpty()) {
            return;
        }

        long now = System.currentTimeMillis();
        Iterator<Repeat> iterator = repeats.iterator();
        while (iterator.hasNext()) {
            if (now - iterator.next().lastAt > SPAM_WINDOW_MS) {
                iterator.remove();
            }
        }

        for (Repeat repeat : repeats) {
            if (repeat.key.equals(key)) {
                repeat.count++;
                repeat.lastAt = now;
                event.setCancelled(true);
                return;
            }
        }

        repeats.add(new Repeat(key));
        while (repeats.size() > SPAM_LIMIT) {
            repeats.remove(0);
        }
    }

    private void signalMention(String raw) {
        String self = selfName();
        if (self.length() < 3) {
            return;
        }
        int from = senderEnd(raw);
        String tail = raw.substring(Math.min(from, raw.length()));
        if (!tail.toLowerCase(Locale.ROOT).contains(self.toLowerCase(Locale.ROOT))) {
            return;
        }

        long now = System.currentTimeMillis();
        if (now - mentionSignalAt < 900L) {
            return;
        }
        mentionSignalAt = now;

        if (mentionSound.isValue()) {
            try {
                SoundManager.playSoundDirect(SoundManager.ON, 0.28f, 1.7f);
            } catch (Throwable ignored) {
            }
        }
        if (mentionToast.isValue() && !(MinecraftClient.getInstance().currentScreen instanceof ChatScreen)) {
            try {
                NotificationCenter.get().warn("Тебя упомянули в чате", 3200L);
            } catch (Throwable ignored) {
            }
        }
    }

    private int repeatCount(String plain) {
        if (!antiSpam.isValue()) {
            return 0;
        }
        String key = body(plain);
        if (key.isEmpty()) {
            return 0;
        }
        long now = System.currentTimeMillis();
        for (Repeat repeat : repeats) {
            if (repeat.key.equals(key) && now - repeat.lastAt <= SPAM_WINDOW_MS) {
                return repeat.count;
            }
        }
        return 0;
    }

    private static String body(String raw) {
        String value = raw == null ? "" : raw;
        int end = senderEnd(value);
        if (end > 0 && end < value.length()) {
            value = value.substring(end);
        }
        return value.strip();
    }

    public void beginLine(ChatHud.Backend target, int y, float opacity) {
        this.backend = target;
        this.lineY = y;
        this.lineOpacity = opacity;
    }

    public OrderedText decorate(OrderedText original) {
        if (!isState() || original == null) {
            return original;
        }

        try {
            List<Integer> codePoints = new ArrayList<>();
            List<Style> styles = new ArrayList<>();
            StringBuilder builder = new StringBuilder();
            original.accept((index, style, codePoint) -> {
                codePoints.add(codePoint);
                styles.add(style);
                builder.appendCodePoint(codePoint);
                return true;
            });

            int glyphs = codePoints.size();
            if (glyphs == 0) {
                return original;
            }

            String plain = builder.toString();
            if (isClientLine(plain)) {
                return original;
            }

            String prefix = timestamp.isValue()
                    ? "[" + LocalTime.now().format(timeSeconds.isValue() ? TIME_FORMAT_SECONDS : TIME_FORMAT) + "] "
                    : "";
            int count = repeatCount(plain);
            String suffix = count > 1 ? "  x" + count : "";

            List<Mark> marks = collectMarks(plain);
            boolean colorMode = mentionMode.isSelected(MODE_COLOR);

            if (!marks.isEmpty() && !colorMode) {
                paint(codePoints, styles, marks, prefix);
            }

            boolean recolor = !marks.isEmpty() && colorMode;
            if (prefix.isEmpty() && suffix.isEmpty() && !recolor) {
                return original;
            }

            Style prefixStyle = Style.EMPTY.withColor(TextColor.fromRgb(0x6E7684));
            Style suffixStyle = Style.EMPTY.withColor(TextColor.fromRgb(accentColor()));
            List<Mark> recolorMarks = recolor ? marks : List.of();

            return visitor -> {
                int cursor = 0;
                for (int i = 0; i < prefix.length(); i++) {
                    if (!visitor.accept(cursor++, prefixStyle, prefix.charAt(i))) {
                        return false;
                    }
                }
                int utf16 = 0;
                for (int k = 0; k < glyphs; k++) {
                    Style style = styles.get(k);
                    for (Mark mark : recolorMarks) {
                        if (utf16 >= mark.start && utf16 < mark.end) {
                            style = style.withColor(TextColor.fromRgb(mark.color));
                            break;
                        }
                    }
                    if (!visitor.accept(cursor, style, codePoints.get(k))) {
                        return false;
                    }
                    int charCount = Character.charCount(codePoints.get(k));
                    utf16 += charCount;
                    cursor += charCount;
                }
                for (int i = 0; i < suffix.length(); i++) {
                    if (!visitor.accept(cursor++, suffixStyle, suffix.charAt(i))) {
                        return false;
                    }
                }
                return true;
            };
        } catch (Throwable ignored) {
            return original;
        }
    }

    private List<Mark> collectMarks(String plain) {
        List<Mark> marks = new ArrayList<>();
        int from = senderEnd(plain);

        if (mention.isValue()) {
            String self = selfName();
            if (self.length() >= 3) {
                int accent = accentColor();
                String haystack = plain.toLowerCase(Locale.ROOT);
                String needle = self.toLowerCase(Locale.ROOT);
                int at = haystack.indexOf(needle, from);
                while (at >= 0) {
                    marks.add(new Mark(at, at + self.length(), accent));
                    at = haystack.indexOf(needle, at + self.length());
                }
            }
        }

        if (friendHighlight.isValue() && from > 0) {
            String header = plain.substring(0, from).toLowerCase(Locale.ROOT);
            for (axelotol.util.repository.friend.Friend friend : FriendUtils.getFriends()) {
                String name = friend.getName();
                if (name == null || name.length() < 3) {
                    continue;
                }
                int at = header.indexOf(name.toLowerCase(Locale.ROOT));
                if (at >= 0) {
                    marks.add(new Mark(at, at + name.length(), FRIEND_COLOR));
                    break;
                }
            }
        }

        return marks;
    }

    private void paint(List<Integer> codePoints, List<Style> styles, List<Mark> marks, String prefix) {
        ChatHud.Backend target = backend;
        if (target == null) {
            return;
        }
        backend = null;

        TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
        if (renderer == null) {
            return;
        }

        int offset = prefix.isEmpty() ? 0 : renderer.getWidth(prefix);
        float opacity = Math.max(0.25f, Math.min(1f, lineOpacity));
        int alpha = (int) (92f * opacity);

        for (Mark mark : marks) {
            int start = measure(renderer, codePoints, styles, mark.start);
            int end = measure(renderer, codePoints, styles, mark.end);
            if (end <= start) {
                continue;
            }
            target.fill(offset + start - 1, lineY - 1, offset + end + 1, lineY + LINE_HEIGHT,
                    (alpha << 24) | mark.color);
        }
    }

    private static int measure(TextRenderer renderer, List<Integer> codePoints, List<Style> styles,
                              int toUtf16) {
        if (toUtf16 <= 0) {
            return 0;
        }
        List<Integer> slicePoints = new ArrayList<>();
        List<Style> sliceStyles = new ArrayList<>();
        int utf16 = 0;
        for (int k = 0; k < codePoints.size() && utf16 < toUtf16; k++) {
            slicePoints.add(codePoints.get(k));
            sliceStyles.add(styles.get(k));
            utf16 += Character.charCount(codePoints.get(k));
        }
        if (slicePoints.isEmpty()) {
            return 0;
        }
        OrderedText slice = visitor -> {
            int position = 0;
            for (int k = 0; k < slicePoints.size(); k++) {
                if (!visitor.accept(position, sliceStyles.get(k), slicePoints.get(k))) {
                    return false;
                }
                position += Character.charCount(slicePoints.get(k));
            }
            return true;
        };
        return renderer.getWidth(slice);
    }
}
