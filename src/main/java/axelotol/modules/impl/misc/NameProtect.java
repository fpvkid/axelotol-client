package axelotol.modules.impl.misc;

import lombok.Getter;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import net.minecraft.client.MinecraftClient;
import axelotol.events.api.EventHandler;
import axelotol.events.api.events.render.TextFactoryEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.TextSetting;
import axelotol.util.repository.friend.Friend;
import axelotol.util.repository.friend.FriendUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@FunctionRegister(name = "NameProtect", category = ModuleCategory.MISC, description = "Скрытие реальных никнеймов игроков")
public class NameProtect extends ModuleStructure {

    private static final int MEMO_LIMIT = 512;
    private static final Map<String, String> MEMO = new HashMap<>();

    @NonFinal private static NameProtect live;
    @NonFinal private static int memoKey = Integer.MIN_VALUE;
    @NonFinal private static String quoted = "";
    @NonFinal private static String[] watch = new String[0];
    @NonFinal private static Pattern[] patterns = new Pattern[0];
    @NonFinal private static int minLen = Integer.MAX_VALUE;
    @NonFinal private static long nextSync;

    TextSetting nameSetting = new TextSetting("Имя", "Никнейм, который будет заменен на ваш").setText("Protected").setMax(32);
    BooleanSetting friendsSetting = new BooleanSetting("Друзья", "Скрывает никнеймы друзей").setValue(true);

    public NameProtect() {
        super();
        settings(nameSetting, friendsSetting);
        live = this;
    }

    @EventHandler
    public void onTextFactory(TextFactoryEvent e) {
        e.setText(replace(e.getText()));
    }

    public static boolean isEnabled() {
        NameProtect instance = live;
        return instance != null && instance.isState();
    }

    public static boolean protectsFriends() {
        NameProtect instance = live;
        return instance != null && instance.isState() && instance.friendsSetting.isValue();
    }

    public static String getProtectedName() {
        NameProtect instance = live;
        if (instance == null) return "Protected";
        String text = instance.nameSetting.getText();
        return (text == null || text.isBlank()) ? "Protected" : text;
    }

    public static String replace(String text) {
        NameProtect instance = live;
        if (instance == null || !instance.isState() || text == null || text.isEmpty()) return text;
        long now = System.nanoTime();
        if (now >= nextSync) {
            nextSync = now + 50_000_000L;
            sync(instance);
        }
        if (watch.length == 0 || text.length() < minLen) return text;
        String hit = MEMO.get(text);
        if (hit != null) return hit;
        boolean touch = false;
        for (String name : watch) {
            if (has(text, name)) {
                touch = true;
                break;
            }
        }
        String result = text;
        if (touch) {
            for (int i = 0; i < watch.length; i++) {
                if (!has(result, watch[i])) continue;
                if (patterns[i] == null) patterns[i] = Pattern.compile(Pattern.quote(watch[i]), Pattern.CASE_INSENSITIVE);
                result = patterns[i].matcher(result).replaceAll(quoted);
            }
        }
        if (MEMO.size() >= MEMO_LIMIT) MEMO.clear();
        MEMO.put(text, result);
        return result;
    }

    private static void sync(NameProtect instance) {
        String rep = instance.nameSetting.getText();
        if (rep == null || rep.isBlank()) rep = "Protected";
        boolean friends = instance.friendsSetting.isValue();
        int rev = FriendUtils.getRevision();
        var client = MinecraftClient.getInstance();
        String self = client != null && client.getSession() != null ? client.getSession().getUsername() : null;
        String profile = client != null && client.player != null ? client.player.getGameProfile().name() : null;
        String shown = client != null && client.player != null ? client.player.getName().getString() : null;
        int sig = Objects.hash(rev, friends, rep, self, profile, shown);
        if (sig == memoKey) return;
        memoKey = sig;
        quoted = Matcher.quoteReplacement(rep);
        List<String> names = new java.util.ArrayList<>();
        addName(names, self);
        addName(names, profile);
        addName(names, shown);
        if (friends) {
            List<Friend> list = FriendUtils.getFriends();
            for (int i = 0, size = list.size(); i < size; i++) addName(names, list.get(i).getName());
        }
        watch = names.toArray(String[]::new);
        patterns = new Pattern[watch.length];
        minLen = Integer.MAX_VALUE;
        for (String name : watch) minLen = Math.min(minLen, name.length());
        if (watch.length == 0) minLen = Integer.MAX_VALUE;
        MEMO.clear();
    }

    private static void addName(List<String> names, String name) {
        if (name == null || name.isEmpty()) return;
        for (int i = 0; i < names.size(); i++) if (names.get(i).equalsIgnoreCase(name)) return;
        names.add(name);
    }

    private static boolean has(String text, String name) {
        int length = name.length();
        int last = text.length() - length;
        for (int i = 0; i <= last; i++) {
            if (text.regionMatches(true, i, name, 0, length)) return true;
        }
        return false;
    }
}
