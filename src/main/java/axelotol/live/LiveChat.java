package axelotol.live;

import com.google.gson.JsonObject;
import net.minecraft.client.MinecraftClient;
import axelotol.cmd.Chat;
import axelotol.util.mods.cloud.CloudExplorer;
import axelotol.util.repository.friend.FriendUtils;

import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public final class LiveChat {
    private static final LiveChat INSTANCE = new LiveChat();
    private final ChatHistory global = new ChatHistory();
    private final Map<Integer, ChatHistory> dialogs = new LinkedHashMap<>(16, 0.75f, true);
    private final Set<Integer> ignores = new HashSet<>(), muting = new HashSet<>();
    private int online, selfId, dmTarget;
    private String selfName = "", selfRole = "user", dmName = "", notice = "", lastText = "";
    private long lastSend, epoch, filterRevision;
    private boolean sending, loading;
    private String cacheBase = "";

    private LiveChat() {}
    public static LiveChat get() { return INSTANCE; }
    public List<ChatLine> global() { return global.lines(); }
    public List<ChatLine> dm() { return history(dmTarget).lines(); }
    public int online() { return online; }
    public long epoch() { return epoch; }
    public long revision() { return history(dmTarget).revision() + filterRevision; }
    public boolean sending() { return sending; }
    public boolean authenticated() { return !LiveApi.token().isBlank(); }

    public int selfId() {
        return selfId;
    }
    public String selfName() { return selfName; }
    public String selfRole() {
        return selfRole.isBlank() ? "user" : selfRole;
    }
    public String selfAvatar() { return ""; }
    public int dmTarget() { return dmTarget; }
    public String dmName() { return dmName; }
    public String notice() { return notice; }
    public void notice(String text) { notice = text == null ? "" : text; }
    public boolean ignored(int userId) { return ignores.contains(userId); }

    private ChatHistory history(int room) {
        if (room == 0) return global;
        if (!dialogs.containsKey(room) && dialogs.size() >= 32) {
            var iterator = dialogs.keySet().iterator();
            while (iterator.hasNext()) if (iterator.next() != dmTarget) { iterator.remove(); break; }
        }
        return dialogs.computeIfAbsent(room, id -> new ChatHistory());
    }

    public void reset() {
        epoch++;
        selfId = online = dmTarget = 0;
        selfName = dmName = notice = lastText = "";
        selfRole = "user";
        lastSend = 0;
        sending = loading = false;
        dialogs.clear();
        ignores.clear();
        muting.clear();
        filterRevision++;
        global.clear();
        cacheBase = LiveApi.base();
        reload();
    }

    public void reload() {
        if (loading) return;
        loading = true;
        long version = epoch;
        String base = LiveApi.base();
        ChatStore.load(base).thenAccept(lines -> onClient(() -> {
            if (version != epoch || !base.equals(LiveApi.base())) return;
            loading = false;
            global.merge(lines, false);
        }));
    }

    public void openDm(int userId, String name) {
        if (userId <= 0 || userId == selfId()) return;
        dmTarget = userId;
        dmName = name == null ? "" : name;
        notice = "";
        LiveSocket.get().loadDm(userId);
    }

    public void closeDm() { dmTarget = 0; dmName = ""; notice = ""; }

    public boolean send(String text) { return send(text, ok -> {}); }

    public boolean send(String text, Consumer<Boolean> done) {
        return sendTo(dmTarget, text, done);
    }

    private boolean sendTo(int room, String text, Consumer<Boolean> done) {
        if (text == null || text.isBlank()) return false;
        if (!authenticated()) { notice = "Войди в Axelotol, чтобы отправить сообщение"; return false; }
        if (sending) return false;
        long now = System.currentTimeMillis();
        String value = text.strip();
        if (value.length() > 400) { notice = "Не больше 400 символов"; return false; }
        if (now - lastSend < 700 || value.equals(lastText) && now - lastSend < 2500) {
            notice = "Подожди немного перед повторной отправкой";
            return false;
        }
        sending = true;
        notice = "";
        long version = epoch;
        String session = LiveApi.token();
        ChatHistory history = history(room);
        Set<ChatLine> before = new HashSet<>(history.lines());
        var request = room > 0 ? LiveSocket.get().sendDm(room, value) : LiveSocket.get().sendGlobal(value);
        request.thenAccept(obj -> onClient(() -> {
            if (version != epoch || !session.equals(LiveApi.token())) return;
            sending = false;
            boolean ok = success(obj);
            if (ok) {
                lastSend = System.currentTimeMillis();
                lastText = value;
                if (obj.has("message") && obj.get("message").isJsonObject()) {
                    JsonObject row = obj.getAsJsonObject("message");
                    observe(row);
                    history.add(ChatHistory.row(row));
                } else if (history.lines().stream().noneMatch(line -> !before.contains(line) && line.userId == selfId() && line.text.equals(value) && line.time >= now - 2000L)) {
                    history.add(new ChatLine(selfId(), selfName(), selfRole(), value, false, now, "", selfAvatar()));
                }
                if (room == 0) save();
            } else notice = error(obj);
            done.accept(ok);
        }));
        return true;
    }

    public void ignore(int userId) {
        if (userId <= 0 || userId == selfId() || !muting.add(userId)) return;
        JsonObject body = new JsonObject();
        body.addProperty("target", userId);
        long version = epoch;
        LiveApi.postAsync("/client/live/ignore", body).thenAccept(obj -> onClient(() -> {
            if (version != epoch) return;
            muting.remove(userId);
            if (!success(obj)) { notice = error(obj); return; }
            if (LiveApi.flag(obj, "ignored")) ignores.add(userId); else ignores.remove(userId);
            filterRevision++;
        }));
    }

    public void friend(String name) {
        if (name == null || name.isBlank()) return;
        FriendUtils.addFriendAndSave(name);
        Chat.ok(name + " в друзьях");
    }

    public void shareConfig() {
        shareConfig(dmTarget, dmName);
    }

    public void shareConfig(int target, String name) {
        if (target > 0) openDm(target, name);
        notice = "Подготавливаю профиль…";
        long version = epoch;
        axelotol.util.config.ConfigSystem.getInstance().markDirty();
        CompletableFuture.supplyAsync(() -> new CloudExplorer().shareCurrent()).whenComplete((code, failure) -> onClient(() -> {
            if (version != epoch) return;
            if (failure != null || code == null || code.isBlank()) { notice = "Не удалось получить профиль из облака"; return; }
            sendTo(target, code, ok -> {});
        }));
    }

    public void applyState(JsonObject obj) {
        if (!success(obj)) return;
        online = LiveApi.num(obj, "online");
        if (obj.has("user") && obj.get("user").isJsonObject()) self(obj.getAsJsonObject("user"));
        if (obj.has("ignores") && obj.get("ignores").isJsonArray()) {
            Set<Integer> next = new HashSet<>();
            for (var value : obj.getAsJsonArray("ignores")) if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) next.add(value.getAsInt());
            if (!ignores.equals(next)) { ignores.clear(); ignores.addAll(next); filterRevision++; }
        }
        if (obj.has("messages") && obj.get("messages").isJsonArray()) {
            for (var value : obj.getAsJsonArray("messages")) if (value.isJsonObject()) observe(value.getAsJsonObject());
            long before = global.revision();
            global.merge(ChatHistory.parse(obj.getAsJsonArray("messages")), true);
            if (global.revision() != before) save();
        }
    }

    private void self(JsonObject user) {
        selfId = LiveApi.num(user, "id");
        selfName = LiveApi.str(user, "username");
        selfRole = LiveApi.str(user, "role");
        observe(user);
    }

    private static void observe(JsonObject row) {
    }

    public void applyEvent(JsonObject msg) {
        String op = LiveApi.str(msg, "op");
        if ("online".equals(op)) { online = LiveApi.num(msg, "count"); return; }
        if ("hello".equals(op)) {
            if (msg.has("user") && msg.get("user").isJsonObject()) self(msg.getAsJsonObject("user"));
            online = LiveApi.num(msg, "online");
            return;
        }
        if (!"msg".equals(op) && !"dm".equals(op)) return;
        if ("msg".equals(op) && !"global".equals(LiveApi.str(msg, "room"))) return;
        ChatLine line = fromEvent(msg);
        if (line == null || ignored(line.userId)) return;
        if ("msg".equals(op)) { global.add(line); save(); return; }
        int target = LiveApi.num(msg, "target"), me = selfId();
        int room = line.userId == me ? target : line.userId;
        if (!ChatHistory.belongs(me, room, line.userId, target)) return;
        history(room).add(line);
    }

    private ChatLine fromEvent(JsonObject msg) {
        if (msg.has("message") && msg.get("message").isJsonObject()) {
            JsonObject row = msg.getAsJsonObject("message");
            observe(row);
            return ChatHistory.row(row);
        }
        if (!msg.has("user") || !msg.get("user").isJsonObject()) return null;
        JsonObject user = msg.getAsJsonObject("user");
        observe(user);
        return new ChatLine(LiveApi.longNum(msg, "id"), LiveApi.num(user, "id"), LiveApi.str(user, "username"),
                LiveApi.str(user, "role"), LiveApi.str(msg, "text"), false, ChatHistory.time(msg),
                LiveApi.str(user, "gradient"), LiveApi.str(user, "avatar"));
    }

    public void applyDmList(JsonObject obj) {
        if (!success(obj) || dmTarget <= 0 || !obj.has("messages") || !obj.get("messages").isJsonArray()) return;
        for (var value : obj.getAsJsonArray("messages")) if (value.isJsonObject()) observe(value.getAsJsonObject());
        history(dmTarget).merge(ChatHistory.parse(obj.getAsJsonArray("messages")), true);
    }

    private void save() { ChatStore.save(cacheBase.isBlank() ? LiveApi.base() : cacheBase, global.lines()); }
    private static boolean success(JsonObject obj) { return "success".equals(LiveApi.str(obj, "status")); }
    private static String error(JsonObject obj) {
        String message = LiveApi.str(obj, "message");
        return message.isBlank() ? "Сообщение не отправлено. Попробуй ещё раз" : message;
    }
    private static void onClient(Runnable action) { MinecraftClient.getInstance().execute(action); }
}
