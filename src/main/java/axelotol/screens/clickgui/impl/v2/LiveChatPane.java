package axelotol.screens.clickgui.impl.v2;

import net.minecraft.client.MinecraftClient;
import axelotol.live.ChatLine;
import axelotol.live.LiveChat;
import axelotol.live.ChatText;
import axelotol.util.lang.Lang;
import axelotol.util.mods.cloud.CloudExplorer;
import axelotol.util.render.Render2D;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import org.lwjgl.glfw.GLFW;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

public final class LiveChatPane {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());
    private static final Pattern SHARE = Pattern.compile("\\bNX-[A-Za-z0-9-]+");
    private static final String[] MENU = {"chat.copy.name", "chat.dm", "chat.friend", "chat.share", "chat.ignore"};
    private static final Icon[] MENU_ICONS = {Icon.COPY, Icon.CHAT, Icon.PERSON, Icon.CLOUD, Icon.VISIBILITY_OFF};
    private final Zones zones = new Zones();
    private final Spring scroll = new Spring(0f, 24f);
    private final Map<Integer, String> drafts = new HashMap<>();
    private final List<Message> messages = new ArrayList<>();
    private List<ChatLine> snapshot = List.of();
    private String input = "";
    private String notice = "";
    private String menuName = "";
    private boolean focus, selecting, importing;
    private int cursor, anchor = -1, room, menuUser, menuRow;
    private float x, y, w, h, listY, listH, fieldX, fieldY, fieldW, fieldH;
    private float menuX, menuY, menuW, menuH, target, content, inputScroll;
    private float cachedWidth = -1f, cachedSize;
    private long frame, epoch = -1, cachedRevision = -1, noticeAt;
    private float cachedScale;

    private record Message(ChatLine line, List<String> rows, String time, String share, float height) {}

    public boolean editing() {
        return focus || menuUser > 0;
    }

    public void blur() {
        focus = selecting = false;
        anchor = -1;
        menuUser = 0;
    }

    public void render(float x, float y, float w, float h, float mx, float my, int a, GuiLayout g) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        long now = System.nanoTime();
        float dt = frame == 0L ? 0.016f : Math.min(0.05f, (now - frame) / 1_000_000_000f);
        frame = now;
        LiveChat chat = LiveChat.get();
        if (epoch != chat.epoch()) {
            epoch = chat.epoch();
            drafts.clear();
            input = notice = "";
            cursor = 0;
            anchor = -1;
            menuUser = 0;
            room = chat.dmTarget();
            target = 0;
            scroll.snap(0);
            cachedWidth = -1;
        }
        if (room != chat.dmTarget()) {
            drafts.put(room, input);
            room = chat.dmTarget();
            input = drafts.getOrDefault(room, "");
            cursor = input.length();
            anchor = -1;
            target = 0f;
            scroll.snap(0f);
            cachedWidth = -1f;
            notice = "";
        }
        zones.begin(y, y + h);
        if (room > 0) {
            float headH = g.scaled(20f);
            float titleX = x + g.scaled(4f);
            zones.add("back", x, y, g.scaled(18f), headH);
            Icon.BACK.drawInBox(x, y, g.scaled(18f), headH, g.iconSm, UiTheme.icon(a));
            titleX += g.scaled(18f);
            Ui.titleClipRow(chat.dmName(), titleX, y, headH,
                    w - (titleX - x) - g.scaled(80f), g.settingNameSize, UiTheme.text(a));
            Ui.textRightRow(Lang.t("chat.private"),
                    x + w - g.scaled(4f), y, headH, g.metaSize, UiTheme.textFaint(a));
            listY = y + g.scaled(25f);
            listH = Math.max(0f, h - g.scaled(62f));
        } else {
            listY = y;
            listH = Math.max(0f, h - g.scaled(37f));
        }
        rebuild(room > 0 ? chat.dm() : chat.global(), w - g.scaled(36f), g);
        target = Math.clamp(target, 0f, Math.max(0f, content - listH));
        float offset = scroll.set(target).update(dt);
        float rowY = listY + Math.max(0f, listH - content) - Math.max(0f, content - listH) + offset;
        zones.clip(listY, listY + listH);
        Ui.clipStart(x, listY, w, listH);
        if (messages.isEmpty()) {
            float centerY = listY + listH * 0.45f;
            Icon.CHAT.drawCentered(x + w * 0.5f, centerY - g.scaled(12f), g.iconLg, UiTheme.icon(a));
            Ui.titleCentered(Lang.t("chat.empty"), x + w * 0.5f, centerY, g.settingValueSize, UiTheme.textDim(a));
            Ui.textCentered(Lang.t("chat.empty.hint"), x + w * 0.5f, centerY + g.scaled(11f), g.metaSize, UiTheme.textFaint(a));
        }
        for (int i = 0; i < messages.size(); i++) {
            Message message = messages.get(i);
            if (rowY + message.height > listY && rowY < listY + listH) message(message, i, rowY, mx, my, a, g);
            rowY += message.height;
        }
        Ui.clipEnd();
        zones.clip(y, y + h);
        Ui.scrollbar(x + w - g.scaled(2f), listY, listH, content,
                Math.max(0f, content - listH - offset), g.scaled(1.5f), a);
        if (target > g.scaled(12f)) {
            float bw = Ui.textWidth(Lang.t("chat.latest"), g.metaSize) + g.scaled(14f);
            float bx = x + w - bw - g.scaled(6f);
            float by = listY + listH - g.scaled(17f);
            zones.add("latest", bx, by, bw, g.scaled(15f));
            Ui.fill(bx, by, bw, g.scaled(15f), g.radiusControl, UiTheme.raisedHi(a));
            Ui.textCenteredRow(Lang.t("chat.latest"), bx, by, bw, g.scaled(15f), g.metaSize, UiTheme.text(a));
        }
        composer(mx, my, a, g);
        if (menuUser > 0) menu(mx, my, a, g);
    }

    private void rebuild(List<ChatLine> source, float width, GuiLayout g) {
        long revision = LiveChat.get().revision();
        float scale = Ui.size(g.settingValueSize);
        if (revision == cachedRevision && cachedWidth == width && cachedSize == g.settingValueSize && scale == cachedScale) return;
        float old = content;
        ChatLine anchorLine = null;
        float anchorOffset = 0, rowTop = 0;
        if (target > 0) {
            float viewTop = Math.max(0f, old - listH) - target;
            for (Message message : messages) {
                if (rowTop + message.height > viewTop) { anchorLine = message.line; anchorOffset = viewTop - rowTop; break; }
                rowTop += message.height;
            }
        }
        snapshot = List.copyOf(source);
        cachedRevision = revision;
        cachedScale = scale;
        cachedWidth = width;
        cachedSize = g.settingValueSize;
        messages.clear();
        content = 0f;
        for (ChatLine line : snapshot) {
            if (LiveChat.get().ignored(line.userId)) continue;
            List<String> rows = wrap(line.text, width, cachedSize);
            var match = SHARE.matcher(line.text);
            String share = match.find() ? match.group() : "";
            float height = g.scaled(18f) + rows.size() * g.scaled(11f) + (share.isEmpty() ? 0f : g.scaled(17f));
            messages.add(new Message(line, rows, line.time > 0L ? TIME.format(Instant.ofEpochMilli(line.time)) : "", share, height));
            content += height;
        }
        if (target > 0f) {
            target = Math.max(0f, target + content - old);
            rowTop = 0;
            for (Message message : messages) {
                ChatLine line = message.line;
                if (anchorLine != null && (anchorLine.id > 0 && anchorLine.id == line.id
                        || anchorLine.userId == line.userId && anchorLine.text.equals(line.text) && Math.abs(anchorLine.time - line.time) <= 1000L)) {
                    target = Math.max(0f, content - listH - rowTop - anchorOffset);
                    scroll.snap(target);
                    break;
                }
                rowTop += message.height;
            }
        }
    }

    private void message(Message message, int index, float top, float mx, float my, int a, GuiLayout g) {
        ChatLine line = message.line;
        boolean own = line.userId > 0 && line.userId == LiveChat.get().selfId();
        float tx = x + g.scaled(26f);
        String name = line.name.isBlank() ? own ? LiveChat.get().selfName() : LiveChat.get().dmName() : line.name;
        if (name.isBlank()) name = Lang.t("chat.user");
        float nameW = Math.max(0f, Math.min(w - g.scaled(80f), Ui.FONT.getWidth(name, Ui.size(g.metaSize))));
        if (own) Ui.fill(x + g.scaled(2f), top, w - g.scaled(6f), message.height - g.scaled(4f),
                g.radiusRow, UiTheme.raised((int) (a * 0.38f)));
        float av = g.scaled(16f);
        float avX = x + g.scaled(4f);
        float avY = top + g.scaled(2f);
        String avUrl = line.avatar != null && !line.avatar.isBlank() ? line.avatar
                : own ? LiveChat.get().selfAvatar() : "";
        net.minecraft.util.Identifier avatar = null;
        if (avatar != null) {
            Ui.fill(avX, avY, av, av, g.radiusControl, UiTheme.raised(a));
            Render2D.textureSmooth(avatar, avX, avY, av, av, UiTheme.alpha(0xFFFFFFFF, a), g.radiusControl);
        } else {
            Icon.PERSON.drawInBox(avX, avY, av, av, g.iconChip, roleColor(line.role, a));
        }
        zones.add("user", index, avX, top, tx + nameW + g.scaled(5f) - avX, g.scaled(18f));
        Ui.FONT.draw(Ui.FONT.clip(name, nameW, Ui.size(g.metaSize), "…"), tx, top + g.scaled(2f),
                Ui.size(g.metaSize), own ? UiTheme.accentLift(a) : roleColor(line.role, a));
        Ui.textRightRow(message.time, x + w - g.scaled(7f), top, g.scaled(11f), g.microSize, UiTheme.textGhost(a));
        float cy = top + g.scaled(13f);
        zones.add("message", index, tx, cy, w - g.scaled(32f), message.height - g.scaled(16f));
        for (String row : message.rows) {
            Ui.FONT.draw(row, tx, cy, Ui.size(g.settingValueSize), line.system ? UiTheme.textFaint(a) : UiTheme.text(a));
            cy += g.scaled(11f);
        }
        if (!message.share.isEmpty()) {
            float bw = Ui.textWidth(Lang.t("chat.import"), g.metaSize) + g.iconSm + g.scaled(13f);
            if (!importing) zones.add("import", index, tx, cy, bw, g.scaled(14f));
            Ui.chip(tx, cy, bw, g.scaled(14f), g.radiusControl, a, Ui.hit(mx, my, tx, cy, bw, g.scaled(14f)) ? 1f : 0f);
            Icon.CLOUD.drawInRow(tx + g.scaled(4f), cy, g.scaled(14f), g.iconSm, UiTheme.iconOn(a));
            Ui.textRow(Lang.t("chat.import"), tx + g.iconSm + g.scaled(8f), cy, g.scaled(14f), g.metaSize, UiTheme.textDim(a));
        }
    }

    private void composer(float mx, float my, int a, GuiLayout g) {
        fieldX = x + g.scaled(2f);
        fieldY = y + h - g.scaled(33f);
        fieldH = g.scaled(21f);
        float sendW = g.scaled(25f);
        fieldW = w - sendW - g.scaled(8f);
        zones.add("input", fieldX, fieldY, fieldW, fieldH);
        Ui.field(fieldX, fieldY, fieldW, fieldH, g.radiusControl, a, focus ? 1f : 0f,
                Ui.hit(mx, my, fieldX, fieldY, fieldW, fieldH));
        float size = Ui.size(g.settingValueSize);
        float tx = fieldX + g.scaled(6f);
        float room = fieldW - g.scaled(12f);
        float before = Ui.FONT.getWidth(input.substring(0, cursor), size);
        inputScroll = Math.max(0f, Math.min(inputScroll, before));
        if (before - inputScroll > room) inputScroll = before - room;
        Ui.clipStart(tx, fieldY, room + g.scaled(1f), fieldH);
        float ty = fieldY + (fieldH - Ui.textHeight(size)) * 0.5f;
        if (selected()) {
            float left = Ui.FONT.getWidth(input.substring(0, Math.min(cursor, anchor)), size);
            float right = Ui.FONT.getWidth(input.substring(0, Math.max(cursor, anchor)), size);
            Ui.fill(tx + left - inputScroll, fieldY + g.scaled(4f), right - left, fieldH - g.scaled(8f),
                    g.radiusControl, UiTheme.accentWash(a, 0.3f));
        }
        if (input.isEmpty() && !focus) Ui.textRow(Lang.t("chat.placeholder"), tx, fieldY, fieldH, size, UiTheme.textFaint(a));
        else Ui.FONT.draw(input, tx - inputScroll, ty, size, UiTheme.text(a));
        if (focus && System.currentTimeMillis() % 1000L < 550L) Ui.caret(tx + before - inputScroll, fieldY, fieldH, size, a);
        Ui.clipEnd();
        float sendX = fieldX + fieldW + g.scaled(4f);
        boolean canSend = !input.isBlank() && LiveChat.get().authenticated() && !LiveChat.get().sending();
        if (canSend) zones.add("send", sendX, fieldY, sendW, fieldH);
        Ui.chip(sendX, fieldY, sendW, fieldH, g.radiusControl, a, canSend ? 0.8f : 0f);
        if (LiveChat.get().sending()) Icon.LOADER.drawSpinning(sendX + sendW * 0.5f, fieldY + fieldH * 0.5f,
                g.iconChip, UiTheme.accent(a), (System.currentTimeMillis() % 900L) / 900f * 360f);
        else Icon.SEND.drawInBox(sendX, fieldY, sendW, fieldH, g.iconChip, canSend ? UiTheme.accentLift(a) : UiTheme.textGhost(a));
        if (!notice.isEmpty() && !importing && System.currentTimeMillis() - noticeAt > 8000L) notice = "";
        String status = notice.isEmpty() ? LiveChat.get().notice() : notice;
        if (!LiveChat.get().authenticated()) status = Lang.t("chat.login");
        else if (LiveChat.get().sending()) status = Lang.t("chat.sending");
        Ui.textClipRow(status.isEmpty() ? Lang.t("chat.enter") : status, fieldX + g.scaled(4f), fieldY + fieldH,
                g.scaled(12f), w - g.scaled(46f), g.microSize, status.isEmpty() ? UiTheme.textGhost(a) : UiTheme.warn(a));
        if (focus) Ui.textRightRow(input.length() + "/" + ChatText.LIMIT, x + w - g.scaled(3f), fieldY + fieldH,
                g.scaled(12f), g.microSize, UiTheme.textGhost(a));
    }

    private void menu(float mx, float my, int a, GuiLayout g) {
        menuW = g.scaled(126f);
        menuH = g.scaled(20f + MENU.length * 17f);
        menuX = Math.clamp(menuX, x, Math.max(x, x + w - menuW));
        menuY = Math.clamp(menuY, y, Math.max(y, y + h - menuH));
        Ui.shadow(menuX, menuY, menuW, menuH, g.radiusCard, a);
        Ui.fill(menuX, menuY, menuW, menuH, g.radiusCard, UiTheme.raisedHi(a));
        Ui.titleClipRow(menuName, menuX + g.scaled(7f), menuY, g.scaled(20f), menuW - g.scaled(14f), g.metaSize, UiTheme.text(a));
        for (int i = 0; i < MENU.length; i++) {
            float ry = menuY + g.scaled(20f + i * 17f);
            boolean enabled = menuEnabled(i);
            boolean hovered = enabled && Ui.hit(mx, my, menuX, ry, menuW, g.scaled(17f));
            Ui.row(menuX + g.scaled(3f), ry, menuW - g.scaled(6f), g.scaled(17f), g.radiusControl, a,
                    enabled && (hovered || menuRow == i) ? 1f : 0f, 0f);
            MENU_ICONS[i].drawInRow(menuX + g.scaled(7f), ry, g.scaled(17f), g.iconSm, enabled ? UiTheme.icon(a) : UiTheme.textGhost(a));
            Ui.textRow(Lang.t(i == 5 && LiveChat.get().ignored(menuUser) ? "chat.unignore" : MENU[i]), menuX + g.scaled(12f) + g.iconSm, ry, g.scaled(17f), g.metaSize, enabled ? UiTheme.textDim(a) : UiTheme.textGhost(a));
        }
    }

    public boolean click(float mx, float my, int button, GuiLayout g) {
        if (menuUser > 0) {
            if (button == 0 && Ui.hit(mx, my, menuX, menuY + g.scaled(20f), menuW, menuH - g.scaled(20f))) {
                menuAction((int) ((my - menuY - g.scaled(20f)) / g.scaled(17f)));
                return true;
            }
            menuUser = 0;
            return true;
        }
        Zones.Zone zone = zones.at(mx, my);
        focus = zone != null && zone.id().equals("input");
        selecting = false;
        if (zone == null) return false;
        if (button != 0 && !zone.id().equals("message") && !zone.id().equals("user")) return true;
        switch (zone.id()) {
            case "back" -> LiveChat.get().closeDm();
            case "latest" -> target = 0f;
            case "send" -> send();
            case "input" -> {
                cursor = position(mx, g);
                anchor = cursor;
                selecting = true;
            }
            case "user" -> {
                ChatLine line = messages.get(zone.arg()).line;
                if (line.userId > 0) {
                    menuUser = line.userId;
                    menuName = line.name.isBlank() ? LiveChat.get().dmName() : line.name;
                    menuX = mx;
                    menuY = my;
                    menuRow = 0;
                }
            }
            case "message" -> {
                if (button == 1) MinecraftClient.getInstance().keyboard.setClipboard(messages.get(zone.arg()).line.text);
            }
            case "import" -> importCode(messages.get(zone.arg()).share);
            default -> { }
        }
        return true;
    }

    private void menuAction(int row) {
        if (!menuEnabled(row)) return;
        LiveChat chat = LiveChat.get();
        switch (row) {
            case 0 -> MinecraftClient.getInstance().keyboard.setClipboard(menuName);
            case 1 -> chat.openDm(menuUser, menuName);
            case 2 -> chat.friend(menuName);
            case 3 -> chat.shareConfig(menuUser, menuName);
            case 4 -> { chat.ignore(menuUser); cachedWidth = -1f; }
            default -> { }
        }
        menuUser = 0;
    }

    private boolean menuEnabled(int row) {
        return row == 0 || row > 0 && row < MENU.length && menuUser != LiveChat.get().selfId();
    }

    private void importCode(String code) {
        if (importing) return;
        importing = true;
        notice = Lang.t("chat.importing");
        noticeAt = System.currentTimeMillis();
        CompletableFuture.supplyAsync(() -> new CloudExplorer().importCode(code)).whenComplete((status, failure) ->
                MinecraftClient.getInstance().execute(() -> {
                    importing = false;
                    notice = Lang.t(failure == null && "success".equals(status) ? "chat.imported" : "chat.import.failed");
                    noticeAt = System.currentTimeMillis();
                }));
    }

    public boolean scroll(float mx, float my, double amount, GuiLayout g) {
        if (!Ui.hit(mx, my, x, listY, w, listH)) return false;
        target = Math.clamp(target + (float) amount * g.scaled(30f), 0f, Math.max(0f, content - listH));
        return true;
    }

    public boolean drag(float mx, GuiLayout g) {
        if (!selecting) return false;
        cursor = position(mx, g);
        return true;
    }

    public void release() {
        selecting = false;
    }

    private int position(float mx, GuiLayout g) {
        float px = mx - fieldX - g.scaled(6f) + inputScroll;
        float previous = 0f;
        for (int i = 0; i < input.length();) {
            int from = i;
            i = ChatText.next(input, i);
            float width = Ui.FONT.getWidth(input.substring(0, i), Ui.size(g.settingValueSize));
            if (px < (previous + width) * 0.5f) return from;
            previous = width;
        }
        return input.length();
    }

    public boolean key(int key, int mods) {
        if (menuUser > 0) {
            if (key == GLFW.GLFW_KEY_ESCAPE) menuUser = 0;
            else if (key == GLFW.GLFW_KEY_UP) menuRow = Math.floorMod(menuRow - 1, MENU.length);
            else if (key == GLFW.GLFW_KEY_DOWN) menuRow = (menuRow + 1) % MENU.length;
            else if (key == GLFW.GLFW_KEY_ENTER) menuAction(menuRow);
            return true;
        }
        if (!focus) return false;
        boolean ctrl = (mods & GLFW.GLFW_MOD_CONTROL) != 0;
        boolean shift = (mods & GLFW.GLFW_MOD_SHIFT) != 0;
        if (ctrl && key == GLFW.GLFW_KEY_A) { anchor = 0; cursor = input.length(); return true; }
        if (ctrl && (key == GLFW.GLFW_KEY_C || key == GLFW.GLFW_KEY_X)) {
            if (selected()) MinecraftClient.getInstance().keyboard.setClipboard(input.substring(Math.min(cursor, anchor), Math.max(cursor, anchor)));
            if (key == GLFW.GLFW_KEY_X) deleteSelection();
            return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_V) {
            insert(MinecraftClient.getInstance().keyboard.getClipboard().replaceAll("[\\r\\n\\t]", " "));
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) { blur(); return true; }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { send(); return true; }
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_HOME || key == GLFW.GLFW_KEY_END) {
            if (!shift && selected() && (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT)) {
                cursor = key == GLFW.GLFW_KEY_LEFT ? Math.min(cursor, anchor) : Math.max(cursor, anchor);
                anchor = -1;
                return true;
            }
            if (shift && anchor < 0) anchor = cursor;
            if (!shift) anchor = -1;
            cursor = switch (key) {
                case GLFW.GLFW_KEY_HOME -> 0;
                case GLFW.GLFW_KEY_END -> input.length();
                case GLFW.GLFW_KEY_LEFT -> ChatText.previous(input, cursor);
                default -> ChatText.next(input, cursor);
            };
        } else if (key == GLFW.GLFW_KEY_BACKSPACE) {
            if (!deleteSelection() && cursor > 0) {
                int from = ctrl ? 0 : ChatText.previous(input, cursor);
                input = input.substring(0, from) + input.substring(cursor);
                cursor = from;
            }
        } else if (key == GLFW.GLFW_KEY_DELETE && !deleteSelection() && cursor < input.length()) {
            input = input.substring(0, cursor) + input.substring(ChatText.next(input, cursor));
        }
        return true;
    }

    public boolean typed(char chr) {
        if (!focus) return false;
        if (!Character.isISOControl(chr)) insert(String.valueOf(chr));
        return true;
    }

    private boolean selected() {
        return anchor >= 0 && anchor != cursor;
    }

    private boolean deleteSelection() {
        if (!selected()) { anchor = -1; return false; }
        int from = Math.min(cursor, anchor);
        input = input.substring(0, from) + input.substring(Math.max(cursor, anchor));
        cursor = from;
        anchor = -1;
        return true;
    }

    private void insert(String value) {
        int from = selected() ? Math.min(cursor, anchor) : cursor;
        int to = selected() ? Math.max(cursor, anchor) : cursor;
        int tail = input.length() - to;
        input = ChatText.insert(input, value, from, to);
        cursor = input.length() - tail;
        anchor = -1;
        notice = "";
    }

    private void send() {
        String sent = input;
        int sentRoom = room;
        if (!LiveChat.get().send(sent, ok -> {
            if (!ok) return;
            if (room == sentRoom && input.equals(sent)) { input = ""; cursor = 0; anchor = -1; target = 0f; }
            else if (sent.equals(drafts.get(sentRoom))) drafts.put(sentRoom, "");
        })) return;
        focus = true;
        notice = "";
    }

    private static List<String> wrap(String text, float width, float size) {
        List<String> rows = new ArrayList<>();
        for (String paragraph : text.split("\\R", -1)) {
            int start = 0;
            while (start < paragraph.length()) {
                int end = start, space = -1;
                float measured = 0f;
                while (end < paragraph.length()) {
                    int chr = paragraph.codePointAt(end);
                    measured += Ui.FONT.getWidth(new String(Character.toChars(chr)), Ui.size(size));
                    if (measured > width && end > start) break;
                    if (chr == ' ') space = end;
                    end += Character.charCount(chr);
                }
                if (end < paragraph.length() && space > start) end = space;
                rows.add(paragraph.substring(start, end));
                start = end;
                while (start < paragraph.length() && paragraph.charAt(start) == ' ') start++;
            }
            if (paragraph.isEmpty()) rows.add("");
        }
        return rows;
    }

    private static int roleColor(String role, int alpha) {
        return switch (role) {
            case "founder" -> UiTheme.accentLift(alpha);
            case "admin" -> UiTheme.bad(alpha);
            case "tester" -> UiTheme.good(alpha);
            default -> UiTheme.textFaint(alpha);
        };
    }
}
