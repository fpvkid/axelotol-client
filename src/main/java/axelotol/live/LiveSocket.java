package axelotol.live;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicBoolean;

public final class LiveSocket {
    private static final LiveSocket INSTANCE = new LiveSocket();
    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).build();
    private final AtomicBoolean started = new AtomicBoolean();
    private volatile Connection connection;
    private volatile String session = "";
    private volatile long lastConnect, lastPoll;
    private volatile boolean polling;
    private int loadingDm;
    private final java.util.concurrent.atomic.AtomicLong dmRequest = new java.util.concurrent.atomic.AtomicLong();

    private LiveSocket() {}
    public static LiveSocket get() { return INSTANCE; }
    private String key() { return LiveApi.base() + '\n' + LiveApi.token(); }
    public boolean connected() {
        Connection current = connection;
        return current != null && current.valid() && current.alive && System.currentTimeMillis() - current.received < 60000L;
    }

    public void start() {
        if (!started.compareAndSet(false, true)) return;
        Thread thread = new Thread(this::loop, "axelotol-live");
        thread.setDaemon(true);
        thread.start();
    }

    private void loop() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                String current = key();
                if (!session.equals(current)) {
                    Connection old = connection;
                    connection = null;
                    if (old != null && old.socket != null) old.socket.abort();
                    session = current;
                    polling = false;
                    lastConnect = lastPoll = 0;
                    MinecraftClient.getInstance().execute(() -> {
                        if (!current.equals(key())) return;
                        LiveChat.get().reset();
                        loadingDm = 0;
                        dmRequest.incrementAndGet();
                    });
                }
                if (!LiveApi.token().isBlank()) {
                    long now = System.currentTimeMillis();
                    Connection old = connection;
                    if (old != null && now - old.received > (old.alive ? 60000 : 10000)) old.close();
                    if (connection == null && now - lastConnect > 3000) connect();
                    if (now - lastPoll > (connected() ? 15000 : 3000)) sync();
                }
                Thread.sleep(400);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            } catch (RuntimeException failure) {
                lastConnect = System.currentTimeMillis();
            }
        }
    }

    private void connect() {
        lastConnect = System.currentTimeMillis();
        Connection next = new Connection(session);
        connection = next;
        try {
            CLIENT.newWebSocketBuilder()
                    .header("Authorization", "Bearer " + LiveApi.token())
                    .header("x-session-token", LiveApi.token())
                    .connectTimeout(Duration.ofSeconds(6))
                    .buildAsync(URI.create(LiveApi.wsUrl()), next)
                    .whenComplete((ws, error) -> { if (error != null) next.close(); });
        } catch (RuntimeException failure) {
            next.close();
        }
    }

    public void sync() {
        if (polling || LiveApi.token().isBlank()) return;
        polling = true;
        lastPoll = System.currentTimeMillis();
        String current = key();
        LiveApi.getAsync("/client/live/state").thenAccept(obj -> MinecraftClient.getInstance().execute(() -> {
            if (!current.equals(key())) return;
            polling = false;
            if ("success".equals(LiveApi.str(obj, "status"))) LiveChat.get().applyState(obj);
            if (LiveChat.get().dmTarget() > 0) loadDm(LiveChat.get().dmTarget());
        }));
    }

    public CompletableFuture<JsonObject> sendGlobal(String text) { return send("/client/live/chat", text, 0); }
    public CompletableFuture<JsonObject> sendDm(int target, String text) { return send("/client/live/dm", text, target); }

    private CompletableFuture<JsonObject> send(String path, String text, int target) {
        JsonObject body = new JsonObject();
        body.addProperty("text", text);
        if (target > 0) body.addProperty("target", target);
        return LiveApi.postAsync(path, body);
    }

    public void loadDm(int userId) {
        if (userId <= 0 || loadingDm == userId) return;
        loadingDm = userId;
        long request = dmRequest.incrementAndGet();
        String current = key();
        LiveApi.getAsync("/client/live/dm/" + userId).thenAccept(obj -> MinecraftClient.getInstance().execute(() -> {
            if (!current.equals(key()) || request != dmRequest.get()) return;
            loadingDm = 0;
            if (LiveChat.get().dmTarget() == userId) {
                if ("success".equals(LiveApi.str(obj, "status"))) LiveChat.get().applyDmList(obj);
                else LiveChat.get().notice(LiveApi.str(obj, "message"));
            }
        }));
    }

    private final class Connection implements WebSocket.Listener {
        private final String owner;
        private final StringBuilder frames = new StringBuilder();
        private volatile WebSocket socket;
        private volatile boolean alive;
        private volatile long received = System.currentTimeMillis();

        private Connection(String owner) { this.owner = owner; }
        private boolean valid() { return connection == this && owner.equals(key()); }
        private void close() {
            alive = false;
            if (socket != null) socket.abort();
            if (connection == this) connection = null;
        }
        @Override
        public void onOpen(WebSocket ws) {
            socket = ws;
            if (!valid()) { close(); return; }
            ws.request(1);
        }
        @Override
        public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
            if (!valid()) { close(); return null; }
            received = System.currentTimeMillis();
            if (frames.length() + data.length() > 1048576) { close(); return null; }
            frames.append(data);
            if (last) {
                try {
                    JsonObject obj = JsonParser.parseString(frames.toString()).getAsJsonObject();
                    if ("hello".equals(LiveApi.str(obj, "op")) && LiveApi.num(object(obj, "user"), "id") > 0) alive = true;
                    MinecraftClient.getInstance().execute(() -> {
                        if (!valid()) return;
                        LiveChat.get().applyEvent(obj);
                        if ("hello".equals(LiveApi.str(obj, "op"))) { sync(); }
                    });
                } catch (RuntimeException failure) {
                    close();
                }
                frames.setLength(0);
            }
            ws.request(1);
            return null;
        }
        @Override
        public CompletionStage<?> onPing(WebSocket ws, ByteBuffer data) {
            received = System.currentTimeMillis();
            ws.request(1);
            return ws.sendPong(data);
        }
        @Override
        public CompletionStage<?> onPong(WebSocket ws, ByteBuffer data) {
            received = System.currentTimeMillis();
            ws.request(1);
            return CompletableFuture.completedFuture(null);
        }
        @Override
        public CompletionStage<?> onBinary(WebSocket ws, ByteBuffer data, boolean last) {
            close();
            return null;
        }
        @Override
        public CompletionStage<?> onClose(WebSocket ws, int statusCode, String reason) {
            close();
            return null;
        }
        @Override
        public void onError(WebSocket ws, Throwable error) { close(); }
    }

    private static JsonObject object(JsonObject obj, String key) {
        return obj.has(key) && obj.get(key).isJsonObject() ? obj.getAsJsonObject(key) : null;
    }
}
