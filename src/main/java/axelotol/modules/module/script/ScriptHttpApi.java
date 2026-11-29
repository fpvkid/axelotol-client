package axelotol.modules.module.script;

import com.google.gson.JsonObject;
import axelotol.live.LiveApi;
import axelotol.modules.module.ScriptModule;
import axelotol.util.config.storage.AxelotolPaths;
import org.mozilla.javascript.Function;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public final class ScriptHttpApi {
    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();

    private final ScriptModule owner;
    private final Map<String, String> headers = new LinkedHashMap<>();
    private int timeout = 12;

    public ScriptHttpApi(ScriptModule owner) {
        this.owner = owner;
    }

    public void get(String url, Function callback) {
        request("GET", url, null, callback);
    }

    public void post(String url, String body, Function callback) {
        request("POST", url, body, callback);
    }

    public void put(String url, String body, Function callback) {
        request("PUT", url, body, callback);
    }

    public void delete(String url, Function callback) {
        request("DELETE", url, null, callback);
    }

    public void patch(String url, String body, Function callback) {
        request("PATCH", url, body, callback);
    }

    public void head(String url, Function callback) {
        request("HEAD", url, null, callback);
    }

    public String getSync(String url) {
        return syncRequest("GET", url, null);
    }

    public String postSync(String url, String body) {
        return syncRequest("POST", url, body);
    }

    private String syncRequest(String method, String url, String body) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(Math.max(1, Math.min(30, timeout))));
            headers.forEach(builder::header);
            if (body != null) {
                if (!headers.containsKey("Content-Type")) builder.header("Content-Type", "application/json");
                builder.method(method, HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
            } else {
                builder.method(method, HttpRequest.BodyPublishers.noBody());
            }
            HttpResponse<String> response = CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            return response.body();
        } catch (Exception e) {
            return "";
        }
    }

    public void request(String method, String url, String body, Function callback) {
        CompletableFuture.runAsync(() -> {
            try {
                HttpRequest.Builder builder = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .timeout(Duration.ofSeconds(Math.max(1, timeout)));
                headers.forEach(builder::header);
                if (body != null) {
                    if (!headers.containsKey("Content-Type")) builder.header("Content-Type", "application/json");
                    builder.method(method, HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
                } else {
                    builder.method(method, HttpRequest.BodyPublishers.noBody());
                }
                HttpResponse<String> response = CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofString());
                owner.httpResult(callback, response.statusCode(), response.body());
            } catch (Exception exception) {
                owner.httpResult(callback, 0, exception.getMessage());
            }
        });
    }

    public void download(String url, String fileName, Function callback) {
        CompletableFuture.runAsync(() -> {
            try {
                HttpRequest built = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .timeout(Duration.ofSeconds(Math.max(1, timeout) * 4L))
                        .GET()
                        .build();
                HttpResponse<byte[]> response = CLIENT.send(built, HttpResponse.BodyHandlers.ofByteArray());
                Path root = AxelotolPaths.scripts().resolve("data");
                AxelotolPaths.ensureDirectory(root);
                Path target = root.resolve(fileName == null || fileName.isBlank() ? "download.bin" : fileName);
                Files.write(target, response.body());
                owner.httpResult(callback, response.statusCode(), target.toString());
            } catch (Exception exception) {
                owner.httpResult(callback, 0, exception.getMessage());
            }
        });
    }

    public ScriptHttpApi header(String name, String value) {
        if (name != null && !name.isBlank()) {
            if (value == null) headers.remove(name);
            else headers.put(name, value);
        }
        return this;
    }

    public ScriptHttpApi clearHeaders() {
        headers.clear();
        return this;
    }

    public ScriptHttpApi bearer(String token) {
        return header("Authorization", token == null ? null : "Bearer " + token);
    }

    public ScriptHttpApi basicAuth(String user, String pass) {
        String raw = (user == null ? "" : user) + ":" + (pass == null ? "" : pass);
        String enc = java.util.Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
        return header("Authorization", "Basic " + enc);
    }

    public ScriptHttpApi timeout(double seconds) {
        timeout = (int) Math.max(1, Math.min(300, seconds));
        return this;
    }

    public String encode(String text) {
        return text == null ? "" : URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    public String query(String url, String key, String value) {
        if (url == null) return "";
        return url + (url.contains("?") ? "&" : "?") + encode(key) + "=" + encode(value);
    }

    public JsonObject api(String path) {
        return LiveApi.get(path);
    }

    public JsonObject apiPost(String path, String json) {
        JsonObject body = new JsonObject();
        if (json != null && !json.isBlank()) {
            try {
                body = com.google.gson.JsonParser.parseString(json).getAsJsonObject();
            } catch (Exception ignored) {
                body.addProperty("raw", json);
            }
        }
        return LiveApi.post(path, body);
    }
}
