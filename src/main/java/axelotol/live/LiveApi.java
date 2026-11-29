package axelotol.live;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

public final class LiveApi {
    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();

    private LiveApi() {}

    public static String token() {
        return "";
    }

    public static String base() {
        return "";
    }

    public static String wsUrl() {
        return "";
    }

    public static JsonObject get(String path) {
        return send("GET", path, null);
    }

    public static JsonObject post(String path, JsonObject body) {
        return send("POST", path, body);
    }

    public static JsonObject delete(String path) {
        return send("DELETE", path, null);
    }

    public static CompletableFuture<JsonObject> getAsync(String path) {
        return sendAsync("GET", path, null);
    }

    public static CompletableFuture<JsonObject> postAsync(String path, JsonObject body) {
        return sendAsync("POST", path, body);
    }

    public static JsonObject send(String method, String path, JsonObject body) {
        String token = token();
        if (token.isBlank()) return error("Нет сессии");
        try {
            return read(CLIENT.send(request(base(), method, path, body, token), HttpResponse.BodyHandlers.ofString()));
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return error(interrupted.getMessage());
        } catch (Exception failure) {
            return error(failure.getMessage());
        }
    }

    private static CompletableFuture<JsonObject> sendAsync(String method, String path, JsonObject body) {
        String token = token();
        String base = base();
        JsonObject payload = body == null ? null : body.deepCopy();
        return CompletableFuture.supplyAsync(() -> {
            if (token.isBlank()) return CompletableFuture.completedFuture(error("Нет сессии"));
            if (!token.equals(token()) || !base.equals(base())) return CompletableFuture.completedFuture(error("Сессия изменилась"));
            return CLIENT.sendAsync(request(base, method, path, payload, token), HttpResponse.BodyHandlers.ofString())
                    .thenApply(LiveApi::read);
        }).thenCompose(response -> response).exceptionally(failure ->
                error((failure.getCause() == null ? failure : failure.getCause()).getMessage()));
    }

    private static HttpRequest request(String base, String method, String path, JsonObject body, String token) {
        byte[] payload = body == null ? new byte[0] : body.toString().getBytes(StandardCharsets.UTF_8);
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(base + path))
                .header("Authorization", "Bearer " + token)
                .header("x-session-token", token)
                .timeout(Duration.ofSeconds(12));
        if (body != null) builder.header("Content-Type", "application/json");
        return builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofByteArray(payload)).build();
    }

    private static JsonObject read(HttpResponse<String> response) {
        String body = response.body();
        int code = response.statusCode();
        JsonObject obj = new JsonObject();
        if (body != null && !body.isBlank()) {
            try {
                JsonElement parsed = JsonParser.parseString(body);
                obj = parsed.isJsonObject() ? parsed.getAsJsonObject() : error("Некорректный ответ сервера");
            } catch (RuntimeException failure) {
                obj = error("Некорректный ответ сервера");
            }
        }
        if (code < 200 || code >= 300) {
            obj.addProperty("status", "error");
            if (str(obj, "message").isBlank()) obj.addProperty("message", switch (code) {
                case 401 -> "Сессия истекла. Войди в Axelotol снова";
                case 403 -> "Действие недоступно для этой учётной записи";
                case 429 -> "Слишком много запросов. Подожди немного";
                default -> "Сервер недоступен (HTTP " + code + ")";
            });
        } else if (!obj.has("status")) obj.addProperty("status", "success");
        obj.addProperty("http_status", code);
        return obj;
    }

    public static String str(JsonObject obj, String key) {
        if (obj == null || !obj.has(key) || !obj.get(key).isJsonPrimitive()) return "";
        return obj.get(key).getAsString();
    }

    public static int num(JsonObject obj, String key) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) return 0;
        try {
            return obj.get(key).getAsInt();
        } catch (Exception ignored) {
            return 0;
        }
    }

    public static long longNum(JsonObject obj, String key) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) return 0L;
        try {
            return obj.get(key).getAsLong();
        } catch (Exception ignored) {
            return 0L;
        }
    }

    public static boolean flag(JsonObject obj, String key) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) return false;
        JsonElement el = obj.get(key);
        if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isBoolean()) return el.getAsBoolean();
        return num(obj, key) != 0;
    }

    private static JsonObject error(String message) {
        JsonObject obj = new JsonObject();
        obj.addProperty("status", "error");
        obj.addProperty("message", message == null ? "error" : message);
        return obj;
    }
}
