package axelotol.util.mods.cloud;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import axelotol.live.LiveApi;
import axelotol.util.config.storage.AxelotolPaths;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class CloudExplorer {
    public record Node(String id, String name, String path, String kind, long size, String updated, String version, boolean published) {}
    public record Rev(String id, long size, String created) {}
    public record Item(int id, String title, String name, String kind, String user, float rating, int votes, boolean own) {}
    public record Listing(List<Node> files, long used, long quota, long revisions, long maxFile, int protocol) {}
    public record Detail(String text, boolean binary, List<Rev> revisions) {}
    private final CloudApi api;
    public CloudExplorer() { this(new CloudApi()); }
    public CloudExplorer(CloudApi api) { this.api = api; }

    public Listing list() throws Exception {
        JsonObject data = api.get("/client/cloud/files");
        List<Node> files = new ArrayList<>();
        for (var element : data.getAsJsonArray("files")) {
            JsonObject row = element.getAsJsonObject();
            files.add(new Node(str(row, "id"), str(row, "name"), str(row, "path"), str(row, "kind"), number(row, "size"),
                    str(row, "updatedAt"), str(row, "version"), LiveApi.flag(row, "published")));
        }
        return new Listing(List.copyOf(files), number(data, "used_bytes"), number(data, "quota_bytes"),
                number(data, "revision_bytes"), number(data, "max_file_bytes"), (int) number(data, "protocol"));
    }
    public List<Item> catalog() throws Exception {
        List<Item> items = new ArrayList<>();
        for (var element : api.get("/client/cloud/catalog").getAsJsonArray("items")) {
            JsonObject row = element.getAsJsonObject();
            items.add(new Item((int) number(row, "id"), str(row, "title"), str(row, "name"), str(row, "kind"), str(row, "username"),
                    row.has("rating") ? row.get("rating").getAsFloat() : 0, (int) number(row, "votes"), LiveApi.flag(row, "own")));
        }
        return List.copyOf(items);
    }
    public Detail detail(Node file) throws Exception {
        JsonObject data = api.get(route(file) + "/content");
        List<Rev> revisions = revisions(file);
        return new Detail(str(data, "text"), LiveApi.flag(data, "binary"), revisions);
    }
    public List<Rev> revisions(Node file) throws Exception {
        List<Rev> revisions = new ArrayList<>();
        for (var element : api.get(route(file) + "/revisions").getAsJsonArray("revisions")) {
            JsonObject row = element.getAsJsonObject();
            revisions.add(new Rev(str(row, "id"), number(row, "size"), str(row, "createdAt")));
        }
        return List.copyOf(revisions);
    }
    public String share(String id) throws Exception { return str(api.post("/client/cloud/share", body("fileId", id)), "code"); }
    public String shareCurrent() {
        try {
            Path path = AxelotolPaths.activeConfig();
            byte[] bytes = read(path);
            String id = "shared_" + UUID.randomUUID();
            api.upload(id, "profile.json", "profiles/profile.json", "-", bytes);
            return share(id);
        } catch (Exception e) { throw new java.util.concurrent.CompletionException(e); }
    }
    public String importCode(String code) {
        try {
            api.post("/client/cloud/import", body("code", code.strip()));
            return "success";
        } catch (Exception e) { throw new java.util.concurrent.CompletionException(e); }
    }
    public void upload(Path path, String folder) throws Exception {
        String name = path.getFileName().toString();
        api.upload("file_" + UUID.randomUUID(), name, folder.isBlank() ? "" : folder + "/" + name, "-", read(path));
    }
    public void rename(Node file, String name) throws Exception {
        JsonObject body = body("name", name);
        body.addProperty("expectedVersion", file.version());
        api.post(route(file) + "/rename", body);
    }
    public void delete(Node file) throws Exception { api.delete(route(file), file.version()); }
    public void revoke(Node file) throws Exception { api.delete(route(file) + "/share", file.version()); }
    public void publish(Node file) throws Exception {
        JsonObject body = body("fileId", file.id());
        body.addProperty("title", file.name());
        api.post("/client/cloud/catalog", body);
    }
    public void unpublish(Node file) throws Exception { api.delete(route(file) + "/publication", file.version()); }
    public void snapshot(Node file) throws Exception { api.post(route(file) + "/snapshot", body("expectedVersion", file.version())); }
    public void restore(Node file, Rev revision) throws Exception {
        JsonObject body = body("revision", revision.id());
        body.addProperty("expectedVersion", file.version());
        api.post(route(file) + "/restore", body);
    }
    public void deleteRevision(Node file, Rev revision) throws Exception { api.delete(route(file) + "/revisions/" + revision.id(), file.version()); }
    public void rate(Item item, int rating) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty("rating", rating);
        api.post("/client/cloud/catalog/" + item.id() + "/review", body);
    }
    public Path download(Node file, boolean profile) throws Exception {
        return install(file.name(), api.download(route(file) + "/download").bytes(), profile);
    }
    public Path download(Item item, boolean profile) throws Exception {
        CloudApi.Download file = api.download("/client/cloud/catalog/" + item.id() + "/content");
        return install(file.name().isBlank() ? item.name() : file.name(), file.bytes(), profile);
    }
    private Path install(String name, byte[] bytes, boolean profile) throws Exception {
        api.check();
        if (profile) {
            JsonObject data;
            try { data = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject(); }
            catch (RuntimeException e) { throw new IOException("Файл не является профилем JSON", e); }
            if (data.has("schema") || data.has("sections") || data.isEmpty()) throw new IOException("Этот JSON не является профилем клиента");
            if (!data.has("units") && data.entrySet().stream().noneMatch(entry -> entry.getValue().isJsonObject())) throw new IOException("В файле нет настроек модулей");
            if (data.has("units") && !data.get("units").isJsonObject()) throw new IOException("Повреждённые настройки профиля");
        }
        return store(profile ? AxelotolPaths.profiles() : AxelotolPaths.root().resolve("downloads"), name, bytes, profile);
    }
    static Path store(Path root, String name, byte[] bytes, boolean profile) throws IOException {
        if (name == null || name.isBlank() || name.contains("/") || name.contains("\\") || name.contains("..")
                || name.chars().anyMatch(ch -> ch < 32 || "<>:\"|?*".indexOf(ch) >= 0)) throw new IOException("Некорректное имя файла");
        root = root.toAbsolutePath().normalize();
        CloudArchive.safe(root);
        Files.createDirectories(root);
        String safe = AxelotolPaths.sanitizeFileName(name);
        int dot = name.lastIndexOf('.');
        String stem = AxelotolPaths.sanitizeFileName(dot > 0 ? name.substring(0, dot) : name);
        String ext = profile ? ".json" : dot > 0 ? name.substring(dot).toLowerCase(Locale.ROOT) : "";
        for (int index = 0; index < 1000; index++) {
            Path target = root.resolve(stem + (index == 0 ? "" : " (" + index + ")") + ext);
            CloudArchive.safe(target);
            try {
                Files.write(target, bytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
                return target;
            } catch (java.nio.file.FileAlreadyExistsException ignored) {}
        }
        throw new IOException("Слишком много файлов с этим именем");
    }
    private static byte[] read(Path path) throws IOException {
        CloudArchive.safe(path);
        if (!Files.isRegularFile(path) || Files.size(path) > CloudApi.LIMIT) throw new IOException("Файл недоступен или больше 64 МБ");
        try (var in = Files.newInputStream(path)) {
            byte[] bytes = in.readNBytes(CloudApi.LIMIT + 1);
            if (bytes.length > CloudApi.LIMIT) throw new IOException("Файл больше 64 МБ");
            return bytes;
        }
    }
    private static String route(Node file) { return "/client/cloud/files/" + file.id(); }
    private static JsonObject body(String key, String value) {
        JsonObject body = new JsonObject();
        body.addProperty(key, value);
        return body;
    }
    private static String str(JsonObject data, String key) { return LiveApi.str(data, key); }
    private static long number(JsonObject data, String key) { return data.has(key) ? data.get(key).getAsLong() : 0L; }
}

