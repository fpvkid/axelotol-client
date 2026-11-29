package axelotol.util.mods.cloud;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

public final class CloudApi {
    public static final int LIMIT = 64 * 1024 * 1024;
    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final String base;
    private final String token;

    public record Download(byte[] bytes, String version, String name) {}
    public static final class Failure extends IOException {
        public final int status;
        Failure(int status, String message) { super(message); this.status = status; }
    }

    public CloudApi() { this(""); }
    public CloudApi(String token) {
        this.token = token == null ? "" : token;
        this.base = "";
    }
    public boolean current() {
        return false;
    }
    public void check() throws IOException {
        if (!current()) throw new IOException("Сессия изменилась. Откройте облако заново.");
    }
    public JsonObject get(String path) throws Exception { return json("GET", path, null, Map.of()); }
    public JsonObject post(String path, JsonObject body) throws Exception { return json("POST", path, body, Map.of()); }
    public JsonObject delete(String path, String version) throws Exception {
        return json("DELETE", path, null, version == null || version.isBlank() ? Map.of() : Map.of("If-Match", "\"" + version + "\""));
    }
    private JsonObject json(String method, String path, JsonObject value, Map<String, String> headers) throws Exception {
        byte[] body = value == null ? null : value.toString().getBytes(StandardCharsets.UTF_8);
        HttpRequest.Builder builder = request(method, path, body).header("Content-Type", "application/json");
        headers.forEach(builder::header);
        return parse(send(builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(body)).build(), 4 * 1024 * 1024).bytes());
    }
    public Download download(String path) throws Exception {
        return send(request("GET", path, null).GET().build(), LIMIT);
    }
    public JsonObject upload(String id, String name, String folder, String version, byte[] data) throws Exception {
        if (data.length > LIMIT) throw new IOException("Файл больше 64 МБ. Сохраните меньше разделов.");
        String boundary = "Axelotol" + UUID.randomUUID().toString().replace("-", "");
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        field(body, boundary, "fileId", id);
        field(body, boundary, "name", name);
        if (folder != null && !folder.isBlank()) field(body, boundary, "path", folder);
        if (version != null) field(body, boundary, "expectedVersion", version);
        body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"upload.bin\"\r\nContent-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        body.write(data);
        body.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return parse(send(request("POST", "/client/cloud/files", null)
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build(), 1024 * 1024).bytes());
    }
    private static void field(ByteArrayOutputStream out, String boundary, String key, String value) throws IOException {
        out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + key + "\"\r\n\r\n" + value + "\r\n").getBytes(StandardCharsets.UTF_8));
    }
    private HttpRequest.Builder request(String method, String path, byte[] body) throws IOException {
        check();
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(base + path)).timeout(Duration.ofSeconds(60))
                .header("Authorization", "Bearer " + token).header("x-session-token", token);
        return builder;
    }
    private Download send(HttpRequest request, int limit) throws Exception {
        HttpResponse<InputStream> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofInputStream());
        byte[] bytes;
        try (InputStream in = response.body()) {
            bytes = in.readNBytes((response.statusCode() >= 400 ? 65536 : limit) + 1);
        }
        check();
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            String message = "Облако недоступно (HTTP " + response.statusCode() + ")";
            try {
                JsonObject error = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
                if (error.has("message")) message = error.get("message").getAsString();
            } catch (RuntimeException ignored) {}
            throw new Failure(response.statusCode(), message);
        }
        if (bytes.length > limit) throw new IOException("Ответ облака превышает допустимый размер");
        return new Download(bytes, response.headers().firstValue("ETag").orElse("").replace("\"", ""),
                response.headers().firstValue("X-Cloud-Name").map(value -> java.net.URLDecoder.decode(value, StandardCharsets.UTF_8)).orElse(""));
    }
    private static JsonObject parse(byte[] bytes) throws IOException {
        try {
            JsonObject data = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
            if (data.has("status") && "error".equals(data.get("status").getAsString())) {
                throw new IOException(data.has("message") ? data.get("message").getAsString() : "Ошибка облака");
            }
            return data;
        } catch (RuntimeException e) { throw new IOException("Сервер вернул некорректный ответ", e); }
    }
}
