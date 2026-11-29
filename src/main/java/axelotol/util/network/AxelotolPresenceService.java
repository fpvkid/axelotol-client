package axelotol.util.network;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

public final class AxelotolPresenceService {
    private static final AxelotolPresenceService INSTANCE = new AxelotolPresenceService();
    private static final long UPDATE_INTERVAL = 4000L;
    private final MinecraftClient mc = MinecraftClient.getInstance();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(4)).build();
    private final String clientId = UUID.randomUUID().toString();
    private final AtomicBoolean requestRunning = new AtomicBoolean();
    private volatile Set<UUID> users = Set.of();
    private volatile long lastUpdate;
    private volatile boolean desiredVisible;
    private volatile boolean pendingUpdate;
    private volatile Boolean publishedVisible;
    private volatile Boolean lastRequestedVisible;

    private AxelotolPresenceService() {
    }

    public static AxelotolPresenceService getInstance() {
        return INSTANCE;
    }

    public boolean isAxelotolUser(UUID uuid) {
        return uuid != null && users.contains(uuid);
    }

    public void update(boolean visible) {
        desiredVisible = visible;
        long now = System.currentTimeMillis();
        if (!visible && Boolean.FALSE.equals(publishedVisible)) return;
        if (Boolean.valueOf(visible).equals(lastRequestedVisible) && now - lastUpdate < UPDATE_INTERVAL) return;
        if (!visible) users = Set.of();
        if (!visible && publishedVisible == null && lastRequestedVisible == null) return;
        if (mc.player == null || mc.world == null || mc.getNetworkHandler() == null) return;
        if (!requestRunning.compareAndSet(false, true)) {
            pendingUpdate = true;
            return;
        }
        lastUpdate = now;
        lastRequestedVisible = visible;
        boolean requestedVisible = visible;

        JsonObject body = new JsonObject();
        body.addProperty("client_id", clientId);
        body.addProperty("minecraft_uuid", mc.player.getUuidAsString());
        body.addProperty("minecraft_username", mc.player.getGameProfile().name());
        body.addProperty("server_id", serverId());
        body.addProperty("visible", visible);

        String token = "";
        if (token.isBlank()) {
            requestRunning.set(false);
            return;
        }
        byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost"))
                .timeout(java.time.Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + token)
                .header("x-session-token", token);
        HttpRequest request = builder.POST(HttpRequest.BodyPublishers.ofByteArray(payload)).build();

        http.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenAccept(response -> {
                    if (response.statusCode() < 200 || response.statusCode() >= 300) return;
                    publishedVisible = requestedVisible;
                    if (!requestedVisible || !desiredVisible) return;
                    JsonArray array = JsonParser.parseString(response.body()).getAsJsonObject().getAsJsonArray("users");
                    if (array == null) return;
                    Set<UUID> detected = new HashSet<>();
                    array.forEach(element -> {
                        try {
                            detected.add(UUID.fromString(element.getAsJsonObject().get("minecraft_uuid").getAsString()));
                        } catch (RuntimeException ignored) {
                        }
                    });
                    users = Collections.unmodifiableSet(detected);
                })
                .exceptionally(error -> null)
                .whenComplete((unused, error) -> {
                    requestRunning.set(false);
                    if (pendingUpdate) {
                        pendingUpdate = false;
                        update(desiredVisible);
                    }
                });
    }

    private String serverId() {
        String address = mc.getCurrentServerEntry() != null ? mc.getCurrentServerEntry().address : "singleplayer";
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(address.toLowerCase().getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (Exception ignored) {
            return Integer.toHexString(address.toLowerCase().hashCode());
        }
    }
}
