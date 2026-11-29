package axelotol.util.discord;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import axelotol.util.IMinecraft;
import axelotol.AxelotolClient;
import axelotol.events.api.EventHandler;
import axelotol.events.api.EventManager;
import axelotol.events.impl.GameLeftEvent;

import java.io.EOFException;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public final class DiscordRPC implements IMinecraft {
    private static final DiscordRPC INSTANCE = new DiscordRPC();
    private static final String CLIENT_ID = resolveClientId();
    private static final String SITE_URL = System.getProperty("axelotol.site_url", "");
    private static final String TELEGRAM_URL = System.getProperty("axelotol.telegram_url", "");
    private static final String LARGE_IMAGE = resolveLargeImage();
    private static final int OP_HANDSHAKE = 0;
    private static final int OP_FRAME = 1;
    private static final int OP_CLOSE = 2;
    private static final int OP_PING = 3;
    private static final int OP_PONG = 4;
    private static final int MAX_BUTTON_LABEL_LEN = 31;
    private static final int MAX_FIELD_LEN = 128;
    private static final int MIN_FIELD_LEN = 2;
    private static final int MAX_PIPE_INDEX = 9;
    private static final int MAX_FRAME_SIZE = 65536;
    private static final int MAX_FRAMES_PER_EXCHANGE = 8;
    private static final int MAX_PENDING_TASKS = 4;
    private static final long UPDATE_INTERVAL_MS = 15000L;
    private static final long RECONNECT_INTERVAL_MS = 8000L;
    private static final long START_TIME = System.currentTimeMillis() / 1000L;
    private static final String STATUS_OFFLINE = "Не подключено";
    private static final String STATUS_CONNECTING = "Подключение";
    private static final String STATUS_ONLINE = "Подключено";
    private final AtomicBoolean shutdownHookRegistered = new AtomicBoolean(false);
    private final AtomicInteger pending = new AtomicInteger();
    private final ExecutorService executor = Executors.newSingleThreadExecutor(new RpcThreadFactory());
    private volatile RandomAccessFile pipeFile;
    private volatile boolean started;
    private volatile boolean connected;
    private volatile boolean registered;
    private volatile boolean disabled;
    private volatile long lastUpdate;
    private volatile long lastConnectAttempt;
    private volatile String lastDetails;
    private volatile String lastState;
    private volatile String lastUserName;
    private volatile String status = STATUS_OFFLINE;
    private DiscordRPC() {
    }
    public static DiscordRPC getInstance() {
        return INSTANCE;
    }
    public void start() {
        disabled = false;
        if (CLIENT_ID.isBlank()) return;
        if (started) {
            return;
        }
        if (!isSupportedSystem()) {
            disableUnavailable();
            return;
        }
        started = true;
        lastConnectAttempt = System.currentTimeMillis();
        registerEvents();
        registerShutdownHook();
        submit(this::connectTask);
    }
    public void stop() {
        started = false;
        connected = false;
        if (registered) {
            EventManager.unregister(this);
            registered = false;
        }
        closePipeBounded(250L);
        lastDetails = null;
        lastState = null;
        lastUserName = null;
        lastUpdate = 0L;
        status = STATUS_OFFLINE;
    }
    public String getDiscordUser() {
        return lastUserName != null ? lastUserName : status;
    }
    public String getStatus() {
        return status;
    }
    public boolean isAvailable() {
        return connected;
    }
    @EventHandler
    private void onGameLeft(GameLeftEvent event) {
        if (!started || !connected || disabled) {
            return;
        }
        lastDetails = null;
        lastState = null;
        lastUpdate = 0L;
    }
    public void tickRpc() {
        if (!started || disabled) {
            return;
        }
        long now = System.currentTimeMillis();
        if (!connected) {
            if (now - lastConnectAttempt >= RECONNECT_INTERVAL_MS) {
                lastConnectAttempt = now;
                submit(this::connectTask);
            }
            return;
        }
        if (now - lastUpdate < UPDATE_INTERVAL_MS) {
            return;
        }
        lastUpdate = now;
        String details = buildDetails();
        String state = buildState();
        submit(() -> presenceTask(details, state));
    }
    private void submit(Runnable task) {
        if (pending.get() >= MAX_PENDING_TASKS) {
            return;
        }
        pending.incrementAndGet();
        try {
            executor.execute(() -> {
                try {
                    task.run();
                } finally {
                    pending.decrementAndGet();
                }
            });
        } catch (Throwable ignored) {
            pending.decrementAndGet();
        }
    }
    private void connectTask() {
        if (!started || disabled || connected) {
            return;
        }
        closePipe();
        for (int index = 0; index <= MAX_PIPE_INDEX; index++) {
            try {
                pipeFile = new RandomAccessFile("\\\\.\\pipe\\discord-ipc-" + index, "rw");
                status = STATUS_CONNECTING;
                JsonObject handshake = new JsonObject();
                handshake.addProperty("v", 1);
                handshake.addProperty("client_id", CLIENT_ID);
                sendRaw(OP_HANDSHAKE, handshake.toString());
                if (!awaitReady()) {
                    closePipe();
                    continue;
                }
                connected = true;
                status = STATUS_ONLINE;
                lastUpdate = System.currentTimeMillis();
                presenceTask(buildDetails(), buildState());
                return;
            } catch (Throwable ignored) {
                closePipe();
            }
        }
        connected = false;
        status = STATUS_OFFLINE;
    }
    private boolean awaitReady() throws IOException {
        for (int i = 0; i < MAX_FRAMES_PER_EXCHANGE; i++) {
            Frame frame = readFrame();
            if (frame.opcode() == OP_CLOSE) {
                return false;
            }
            if (frame.opcode() == OP_PING) {
                sendRaw(OP_PONG, frame.payload());
                continue;
            }
            if (frame.opcode() != OP_FRAME) {
                continue;
            }
            JsonObject root = parse(frame.payload());
            if (root == null) {
                continue;
            }
            if ("READY".equalsIgnoreCase(getString(root, "evt"))) {
                JsonObject data = getObject(root, "data");
                JsonObject user = data != null ? getObject(data, "user") : null;
                String username = user != null ? getString(user, "username") : null;
                if (username != null && !username.isBlank()) {
                    lastUserName = username;
                }
                return true;
            }
        }
        return false;
    }
    private void presenceTask(String details, String state) {
        if (!started || disabled || pipeFile == null) {
            return;
        }
        try {
            String nonce = UUID.randomUUID().toString();
            JsonObject args = new JsonObject();
            args.addProperty("pid", ProcessHandle.current().pid());
            args.add("activity", buildActivity(details, state));
            JsonObject root = new JsonObject();
            root.addProperty("cmd", "SET_ACTIVITY");
            root.add("args", args);
            root.addProperty("nonce", nonce);
            sendRaw(OP_FRAME, root.toString());
            awaitReply(nonce);
            lastDetails = details;
            lastState = state;
            lastUpdate = System.currentTimeMillis();
        } catch (Throwable ignored) {
            dropConnection();
        }
    }
    private void awaitReply(String nonce) throws IOException {
        for (int i = 0; i < MAX_FRAMES_PER_EXCHANGE; i++) {
            Frame frame = readFrame();
            if (frame.opcode() == OP_CLOSE) {
                throw new EOFException("Discord closed the IPC connection");
            }
            if (frame.opcode() == OP_PING) {
                sendRaw(OP_PONG, frame.payload());
                continue;
            }
            if (frame.opcode() != OP_FRAME) {
                continue;
            }
            JsonObject root = parse(frame.payload());
            if (root != null && nonce.equals(getString(root, "nonce"))) {
                return;
            }
        }
    }
    private void sendRaw(int opcode, String json) throws IOException {
        RandomAccessFile active = pipeFile;
        if (active == null) {
            throw new IOException("Discord IPC is closed");
        }
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ByteBuffer buffer = ByteBuffer.allocate(8 + bytes.length).order(ByteOrder.LITTLE_ENDIAN);
        buffer.putInt(opcode);
        buffer.putInt(bytes.length);
        buffer.put(bytes);
        active.write(buffer.array());
    }
    private Frame readFrame() throws IOException {
        byte[] header = new byte[8];
        readFully(header);
        ByteBuffer buffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
        int opcode = buffer.getInt();
        int length = buffer.getInt();
        if (length < 0 || length > MAX_FRAME_SIZE) {
            throw new IOException("Invalid Discord IPC frame");
        }
        byte[] body = new byte[length];
        readFully(body);
        return new Frame(opcode, new String(body, StandardCharsets.UTF_8));
    }
    private void readFully(byte[] target) throws IOException {
        RandomAccessFile active = pipeFile;
        if (active == null) {
            throw new EOFException();
        }
        int offset = 0;
        while (offset < target.length) {
            int read = active.read(target, offset, target.length - offset);
            if (read < 0) {
                throw new EOFException();
            }
            if (read == 0) {
                try {
                    Thread.sleep(5L);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new EOFException();
                }
                continue;
            }
            offset += read;
        }
    }
    private void dropConnection() {
        connected = false;
        status = STATUS_OFFLINE;
        lastDetails = null;
        lastState = null;
        lastUpdate = 0L;
        closePipe();
    }
    private JsonObject buildActivity(String details, String state) {
        JsonObject activity = new JsonObject();
        activity.addProperty("type", 0);
        activity.addProperty("details", field(details, AxelotolClient.CLIENT_NAME));
        activity.addProperty("state", field(state, "Версия: " + AxelotolClient.VERSION));
        activity.addProperty("instance", false);
        JsonObject timestamps = new JsonObject();
        timestamps.addProperty("start", START_TIME);
        activity.add("timestamps", timestamps);
        if (!LARGE_IMAGE.isBlank()) {
            JsonObject assets = new JsonObject();
            assets.addProperty("large_image", LARGE_IMAGE);
            assets.addProperty("large_text", field(buildLargeImageText(), AxelotolClient.CLIENT_NAME));
            activity.add("assets", assets);
        }
        JsonArray buttons = new JsonArray();
        if (!SITE_URL.isBlank()) buttons.add(buildButton("Сайт Axelotol", SITE_URL));
        if (!TELEGRAM_URL.isBlank()) buttons.add(buildButton("Telegram", TELEGRAM_URL));
        if (!buttons.isEmpty()) activity.add("buttons", buttons);

        return activity;
    }
    private JsonObject buildButton(String label, String url) {
        JsonObject button = new JsonObject();
        button.addProperty("label", rpcButtonLabel(label));
        button.addProperty("url", url);
        return button;
    }
    private String buildDetails() {
        try {
            if (mc == null) {
                return AxelotolClient.CLIENT_NAME;
            }
            if (mc.getNetworkHandler() != null && mc.getCurrentServerEntry() != null) {
                return "Сервер: " + mc.getCurrentServerEntry().address;
            }
            if (mc.isInSingleplayer()) {
                return "Одиночная игра";
            }
            if (mc.player != null && mc.world != null) {
                return "Играет в мире";
            }
            return "В главном меню";
        } catch (Throwable ignored) {
            return "В главном меню";
        }
    }
    private String buildState() {
        return "Версия: " + AxelotolClient.VERSION;
    }
    private String buildLargeImageText() {
        if (lastUserName == null || lastUserName.isBlank()) {
            return AxelotolClient.CLIENT_NAME + " " + AxelotolClient.VERSION;
        }
        return AxelotolClient.CLIENT_NAME + " " + AxelotolClient.VERSION + " | " + lastUserName;
    }
    private static boolean isSupportedSystem() {
        String osName = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        return osName.contains("win");
    }

    private static String resolveClientId() {
        String property = System.getProperty("axelotol.discord.client_id");
        if (property != null && !property.isBlank()) {
            return property.trim();
        }
        String env = System.getenv("AXELOTOL_DISCORD_CLIENT_ID");
        if (env != null && !env.isBlank()) {
            return env.trim();
        }
        return "";
    }

    private static String resolveLargeImage() {
        String property = System.getProperty("axelotol.discord.large_image");
        if (property != null && !property.isBlank()) {
            return property.trim();
        }
        String env = System.getenv("AXELOTOL_DISCORD_LARGE_IMAGE");
        if (env != null && !env.isBlank()) {
            return env.trim();
        }
        return SITE_URL.isBlank() ? "" : SITE_URL + "/logo.png";
    }
    private void registerEvents() {
        if (!registered) {
            EventManager.register(this);
            registered = true;
        }
    }
    private void registerShutdownHook() {
        if (shutdownHookRegistered.compareAndSet(false, true)) {
            try {
                Runtime.getRuntime().addShutdownHook(new Thread(this::stop, "Axelotol-RPC-Shutdown"));
            } catch (Throwable ignored) {
            }
        }
    }
    private void disableUnavailable() {
        started = false;
        connected = false;
        disabled = true;
        status = STATUS_OFFLINE;
        if (registered) {
            EventManager.unregister(this);
            registered = false;
        }
        closePipe();
    }
    private void closePipe() {
        RandomAccessFile file = pipeFile;
        pipeFile = null;
        closeQuietly(file);
    }
    private void closePipeBounded(long timeoutMs) {
        RandomAccessFile file = pipeFile;
        pipeFile = null;
        if (file == null) {
            return;
        }
        Thread closer = new Thread(() -> closeQuietly(file), "Axelotol-RPC-Close");
        closer.setDaemon(true);
        closer.start();
        try {
            closer.join(timeoutMs);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
    private static void closeQuietly(AutoCloseable closeable) {
        if (closeable != null) {
            try {
                closeable.close();
            } catch (Throwable ignored) {
            }
        }
    }
    private static String rpcButtonLabel(String label) {
        if (label == null) {
            return "";
        }
        return label.length() <= MAX_BUTTON_LABEL_LEN ? label : label.substring(0, MAX_BUTTON_LABEL_LEN);
    }
    private static String trim(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max);
    }

    private static String field(String value, String fallback) {
        String result = value == null ? "" : value.trim();
        if (result.length() < MIN_FIELD_LEN) {
            result = fallback == null ? "" : fallback.trim();
        }
        if (result.length() < MIN_FIELD_LEN) {
            result = AxelotolClient.CLIENT_NAME;
        }
        return trim(result, MAX_FIELD_LEN);
    }
    private static JsonObject parse(String payload) {
        try {
            JsonElement element = JsonParser.parseString(payload);
            return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
        } catch (Throwable ignored) {
            return null;
        }
    }
    private static JsonObject getObject(JsonObject root, String key) {
        JsonElement element = root.get(key);
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
    }
    private static String getString(JsonObject root, String key) {
        JsonElement element = root.get(key);
        return element != null && element.isJsonPrimitive() ? element.getAsString() : null;
    }
    private record Frame(int opcode, String payload) {
    }
    private static final class RpcThreadFactory implements ThreadFactory {
        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, "Axelotol-RPC");
            thread.setDaemon(true);
            return thread;
        }
    }
}
