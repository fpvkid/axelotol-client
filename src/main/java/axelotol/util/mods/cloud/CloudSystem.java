package axelotol.util.mods.cloud;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import axelotol.util.config.storage.AxelotolPaths;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class CloudSystem {
    public enum Section {
        PROFILES("profiles"), INTERFACE("interface"), SOCIAL("social"), BINDS("binds"), TOOLS("tools"),
        SCRIPTS("scripts"), ML_AC("ml_ac"), AUTOBUY("autobuy"), VANILLA("vanilla");
        private final String key;
        Section(String key) { this.key = key; }
        public String key() { return key; }
    }
    public record SectionInfo(long updatedAt, int files, long rawBytes, long storedBytes) {}
    public record BackupManifest(long updatedAt, Map<Section, SectionInfo> sections) {
        public BackupManifest { sections = Map.copyOf(sections); }
    }
    public record TransferResult(int sections, int files, long bytes) {}
    private record Backup(JsonObject data, String version) {}
    private CloudSystem() {}

    public static BackupManifest inspect(CloudApi api) throws Exception {
        JsonObject data;
        try { data = api.get("/client/cloud/backup"); }
        catch (CloudApi.Failure error) {
            if (error.status != 404) throw error;
            data = download(api, false).data();
        }
        EnumMap<Section, SectionInfo> result = new EnumMap<>(Section.class);
        if (data.has("sections") && data.get("sections").isJsonObject()) {
            JsonObject sections = data.getAsJsonObject("sections");
            for (Section section : Section.values()) {
                if (!sections.has(section.key())) continue;
                JsonObject item = sections.getAsJsonObject(section.key());
                result.put(section, new SectionInfo(number(item, "updatedAt"), (int) number(item, "files"), number(item, "rawBytes"), number(item, "storedBytes")));
            }
        }
        return new BackupManifest(number(data, "updatedAt"), result);
    }

    public static TransferResult save(CloudApi api, Set<Section> selected) throws Exception {
        if (selected.isEmpty()) throw new IOException("Выберите разделы для сохранения");
        Backup backup = download(api, false);
        JsonObject data = backup.data();
        JsonObject sections = data.has("sections") ? data.getAsJsonObject("sections") : new JsonObject();
        data.add("sections", sections);
        long now = System.currentTimeMillis(), bytes = 0;
        int files = 0;
        for (Section section : EnumSet.copyOf(selected)) {
            api.check();
            JsonObject packed = pack(section, now);
            sections.add(section.key(), packed);
            bytes += number(packed, "rawBytes");
            files += (int) number(packed, "files");
        }
        data.addProperty("schema", 2);
        data.addProperty("updatedAt", now);
        api.upload("backup_main", "backup_main.json", "backup/backup_main.json", backup.version(), data.toString().getBytes(StandardCharsets.UTF_8));
        return new TransferResult(selected.size(), files, bytes);
    }

    public static TransferResult load(CloudApi api, Set<Section> selected, boolean replace) throws Exception {
        if (selected.isEmpty()) throw new IOException("Выберите разделы для восстановления");
        JsonObject sections = download(api, true).data().getAsJsonObject("sections");
        int count = 0;
        try (CloudArchive archive = new CloudArchive()) {
            for (Section section : EnumSet.copyOf(selected)) {
                if (!sections.has(section.key())) continue;
                JsonObject value = sections.getAsJsonObject(section.key());
                byte[] zip = Base64.getDecoder().decode(value.get("archive").getAsString());
                archive.unpack(root(section), zip, path -> allowed(section, path), replace);
                count++;
            }
            if (count == 0) throw new IOException("Выбранных разделов нет в копии");
            api.check();
            archive.commit();
            return new TransferResult(count, archive.files(), archive.bytes());
        }
    }

    private static JsonObject pack(Section section, long now) throws Exception {
        Path root = root(section).toAbsolutePath().normalize();
        CloudArchive.safe(root);
        Path temporary = null;
        try {
            if (section == Section.ML_AC) {
                List<Path> source = files(root, section);
                checkSize(source);
                temporary = Files.createTempDirectory("axelotol-model-copy-");
                for (Path file : source) {
                    Path target = temporary.resolve(root.relativize(file));
                    Files.createDirectories(target.getParent());
                    Files.copy(file, target);
                }
                root = temporary;
            }
            List<Path> files = files(root, section);
            long size = checkSize(files);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            OutputStream bounded = new OutputStream() {
                public void write(int b) throws IOException { check(1); bytes.write(b); }
                public void write(byte[] data, int off, int len) throws IOException { check(len); bytes.write(data, off, len); }
                private void check(int len) throws IOException {
                    if ((long) bytes.size() + len > CloudApi.LIMIT * 3L / 4L - 4096) throw new IOException("Раздел слишком большой для облачной копии");
                }
            };
            try (ZipOutputStream zip = new ZipOutputStream(bounded, StandardCharsets.UTF_8)) {
                for (Path file : files) {
                    CloudArchive.safe(file);
                    ZipEntry entry = new ZipEntry(root.relativize(file).toString().replace('\\', '/'));
                    entry.setTime(Files.getLastModifiedTime(file).toMillis());
                    zip.putNextEntry(entry);
                    Files.copy(file, zip);
                    zip.closeEntry();
                }
            }
            JsonObject result = new JsonObject();
            result.addProperty("updatedAt", now);
            result.addProperty("files", files.size());
            result.addProperty("rawBytes", size);
            result.addProperty("storedBytes", bytes.size());
            result.addProperty("archive", Base64.getEncoder().encodeToString(bytes.toByteArray()));
            return result;
        } finally {
            if (temporary != null) try (var paths = Files.walk(temporary)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }

    private static List<Path> files(Path root, Section section) throws IOException {
        if (!Files.exists(root)) return List.of();
        try (var paths = Files.walk(root)) {
            return paths.filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
                    .filter(path -> allowed(section, root.relativize(path))).sorted().toList();
        }
    }
    private static long checkSize(List<Path> files) throws IOException {
        long size = 0;
        if (files.size() > 20000) throw new IOException("В разделе больше 20 000 файлов");
        for (Path file : files) {
            CloudArchive.safe(file);
            size += Files.size(file);
            if (size > 512L * 1024 * 1024) throw new IOException("Раздел больше 512 МБ. Сохраните его отдельно вручную.");
        }
        return size;
    }
    static Path root(Section section) {
        return switch (section) {
            case PROFILES -> AxelotolPaths.configs();
            case INTERFACE, SOCIAL, BINDS, TOOLS -> AxelotolPaths.data();
            case SCRIPTS -> AxelotolPaths.scripts();
            case AUTOBUY -> AxelotolPaths.autobuy();
            case VANILLA -> AxelotolPaths.gameDirectory();
            default -> AxelotolPaths.configs();
        };
    }
    static boolean allowed(Section section, Path relative) {
        String path = relative.toString().replace('\\', '/').toLowerCase(Locale.ROOT);
        if (path.endsWith(".tmp") || path.endsWith(".cloudtmp") || path.contains("../") || path.startsWith(".git/")) return false;
        return switch (section) {
            case PROFILES -> path.endsWith(".json");
            case INTERFACE -> Set.of("clickgui.json", "hud.json", "cosmetics.json").contains(path);
            case SOCIAL -> Set.of("friends.json", "staff.json").contains(path);
            case BINDS -> path.equals("client.json");
            case TOOLS -> Set.of("blockesp.json", "macros.json", "waypoints.json", "autobrew.json").contains(path);
            case SCRIPTS -> !path.startsWith(".git/");
            case ML_AC -> !path.startsWith("runtime/") && !path.startsWith("logs/") && !path.startsWith("cache/") && !path.startsWith("scripts/") && !path.contains(".git");
            case AUTOBUY -> true;
            case VANILLA -> path.equals("options.txt");
        };
    }
    private static Backup download(CloudApi api, boolean required) throws Exception {
        try {
            CloudApi.Download file = api.download("/client/cloud/files/backup_main/download");
            JsonObject data = JsonParser.parseString(new String(file.bytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            if (number(data, "schema") != 2 || !data.has("sections") || !data.get("sections").isJsonObject()) throw new IOException("Неподдерживаемый формат резервной копии");
            return new Backup(data, file.version().isBlank() ? null : file.version());
        } catch (CloudApi.Failure error) {
            if (error.status != 404 || required) throw error;
            return new Backup(new JsonObject(), "-");
        }
    }
    private static long number(JsonObject value, String key) { return value.has(key) ? value.get(key).getAsLong() : 0L; }
}

