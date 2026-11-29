package axelotol.modules.module.script;

import com.google.gson.JsonObject;
import net.minecraft.client.MinecraftClient;
import axelotol.modules.module.ScriptModule;
import org.mozilla.javascript.Function;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public final class ScriptNetApi {
    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private static final ScriptEnvApi ENV = new ScriptEnvApi();

    private final ScriptModule owner;

    public ScriptNetApi(ScriptModule owner) {
        this.owner = owner;
    }

    public String server() {
        return ENV.server();
    }

    public String ip() {
        String s = server();
        int idx = s.indexOf(':');
        return idx > 0 ? s.substring(0, idx) : s;
    }

    public int port() {
        String s = server();
        int idx = s.indexOf(':');
        if (idx > 0) {
            try {
                return Integer.parseInt(s.substring(idx + 1));
            } catch (Exception ignored) {
            }
        }
        return s.isEmpty() ? 0 : 25565;
    }

    public int ping() {
        return ENV.ping();
    }

    public double tps() {
        return ENV.tps();
    }

    public int online() {
        return ENV.online();
    }

    public List<String> tabNames() {
        return ENV.names();
    }

    public boolean hasPlayer(String name) {
        if (name == null || name.isBlank()) return false;
        for (String n : tabNames()) {
            if (n.equalsIgnoreCase(name)) return true;
        }
        return false;
    }

    public void getJson(String url, Function callback) {
        CompletableFuture.runAsync(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .timeout(Duration.ofSeconds(10))
                        .header("Accept", "application/json")
                        .GET()
                        .build();
                HttpResponse<String> res = CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
                deliverJson(callback, res.statusCode(), res.body());
            } catch (Exception e) {
                deliverJson(callback, 0, null);
            }
        });
    }

    public void postJson(String url, Object payload, Function callback) {
        String body = owner.stringifyJson(payload);
        CompletableFuture.runAsync(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .timeout(Duration.ofSeconds(10))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                        .build();
                HttpResponse<String> res = CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
                deliverJson(callback, res.statusCode(), res.body());
            } catch (Exception e) {
                deliverJson(callback, 0, null);
            }
        });
    }

    public void webhook(String url, String content) {
        webhook(url, content, null);
    }

    public void webhook(String url, String content, Function callback) {
        if (url == null || url.isBlank() || content == null) return;
        JsonObject json = new JsonObject();
        json.addProperty("content", content);
        String body = json.toString();
        CompletableFuture.runAsync(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .timeout(Duration.ofSeconds(10))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                        .build();
                HttpResponse<String> res = CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
                if (callback != null) owner.httpResult(callback, res.statusCode(), res.body());
            } catch (Exception e) {
                if (callback != null) owner.httpResult(callback, 0, e.getMessage());
            }
        });
    }

    private void deliverJson(Function callback, int status, String body) {
        if (callback == null) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        Runnable task = () -> owner.fire(callback, status, body == null ? null : owner.parseJson(body));
        if (mc != null) mc.execute(task);
        else task.run();
    }
}
