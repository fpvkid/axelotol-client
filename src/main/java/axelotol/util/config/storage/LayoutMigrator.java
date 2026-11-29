package axelotol.util.config.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class LayoutMigrator {

    private static final int LAYOUT_VERSION = 4;
    private static final String MARKER = ".layout";

    private static final String[][] DATA_MOVES = {
            {"friends.json", "friends.json"},
            {"staff.json", "staff.json"},
            {"waypoints.json", "waypoints.json"},
            {"macros.json", "macros.json"},
            {"blockesp.json", "blockesp.json"},
            {"autobrew.json", "autobrew.json"},
            {"draggables.json", "hud.json"},
            {"ClickGui.json", "clickgui.json"}
    };

    private static final String[] MEDIA_FILES = {
            "axelotol_album.png",
            "axelotol_album.tmp",
            "axelotol_media.ps1",
            "axelotol_media_cmd.ps1"
    };

    private final List<String> report = new ArrayList<>();

    private LayoutMigrator() {
    }

    public static List<String> runIfNeeded() {
        LayoutMigrator migrator = new LayoutMigrator();
        if (migrator.currentVersion() >= LAYOUT_VERSION) {
            return List.of();
        }
        migrator.migrate();
        migrator.writeVersion();
        return List.copyOf(migrator.report);
    }

    public static List<String> runForced() {
        LayoutMigrator migrator = new LayoutMigrator();
        migrator.migrate();
        migrator.writeVersion();
        return List.copyOf(migrator.report);
    }

    public static int layoutVersion() {
        return new LayoutMigrator().currentVersion();
    }

    public static int targetVersion() {
        return LAYOUT_VERSION;
    }

    private int currentVersion() {
        Path marker = AxelotolPaths.root().resolve(MARKER);
        if (!Files.isRegularFile(marker)) {
            return 0;
        }
        try {
            String raw = Files.readString(marker).trim();
            return Integer.parseInt(raw);
        } catch (Exception ignored) {
            return 0;
        }
    }

    private void writeVersion() {
        Path marker = AxelotolPaths.root().resolve(MARKER);
        try {
            SourceGuard.check(marker);
            AxelotolPaths.ensureDirectory(AxelotolPaths.root());
            Files.writeString(marker, String.valueOf(LAYOUT_VERSION));
        } catch (IOException exception) {
            StorageLog.warn("Не удалось записать метку структуры: " + exception.getMessage());
        }
    }

    private void migrate() {
        AxelotolPaths.createLayout();
        migrateStrayRootDirectory();
        migrateActiveConfig();
        migrateProfiles();
        migrateDataFiles();
        moveDirectory(AxelotolPaths.gameDirectory().resolve("config/axelotol"), AxelotolPaths.accounts());
        migrateMedia();
        migrateScripts();
        if (report.isEmpty()) {
            StorageLog.debug("Структура каталогов уже актуальна");
        } else {
            StorageLog.success("Структура каталогов обновлена: " + report.size() + " перемещений");
        }
    }

    private void migrateStrayRootDirectory() {
        Path stray;
        try {
            stray = Path.of("").toAbsolutePath().normalize().resolve(AxelotolPaths.ROOT_NAME);
        } catch (Exception ignored) {
            return;
        }
        Path target = AxelotolPaths.root();
        if (!stray.startsWith(AxelotolPaths.gameDirectory()) || !SourceGuard.writable(stray)) return;
        if (!Files.isDirectory(stray)) {
            return;
        }
        try {
            if (Files.isSameFile(stray, target)) {
                return;
            }
        } catch (IOException ignored) {
            return;
        }
        StorageLog.warn("Найден посторонний каталог " + AxelotolPaths.describe(stray) + " — сливаю в основной");
        mergeDirectory(stray, target);
        report.add(AxelotolPaths.describe(stray) + "/ -> " + AxelotolPaths.describe(target) + "/");
    }

    private void migrateActiveConfig() {
        Path legacy = AxelotolPaths.configs().resolve("autocfg").resolve("autoconfig.json");
        move(legacy, AxelotolPaths.activeConfig());
    }

    private void migrateProfiles() {
        Path legacyDir = AxelotolPaths.configs().resolve("autocfg");
        if (!Files.isDirectory(legacyDir)) {
            return;
        }
        AxelotolPaths.ensureDirectory(AxelotolPaths.profiles());
        try (Stream<Path> stream = Files.list(legacyDir)) {
            List<Path> files = stream.filter(Files::isRegularFile).toList();
            for (Path file : files) {
                String name = file.getFileName().toString();
                if (!name.toLowerCase(Locale.ROOT).endsWith(".json")) {
                    continue;
                }
                if (name.equalsIgnoreCase("autoconfig.json")) {
                    continue;
                }
                move(file, AxelotolPaths.profiles().resolve(name));
            }
        } catch (IOException exception) {
            StorageLog.warn("Перенос профилей не удался: " + exception.getMessage());
        }
        deleteIfEmpty(legacyDir);
    }

    private void migrateDataFiles() {
        Path configs = AxelotolPaths.configs();
        for (String[] pair : DATA_MOVES) {
            move(configs.resolve(pair[0]), AxelotolPaths.data(pair[1]));
        }
        mergeClientSettings();
    }

    private void mergeClientSettings() {
        Path prefixFile = AxelotolPaths.configs().resolve("prefix.json");
        Path bindFile = AxelotolPaths.configs().resolve("Bind.json");
        if (!Files.isRegularFile(prefixFile) && !Files.isRegularFile(bindFile)) {
            return;
        }
        JsonStore target = new JsonStore(AxelotolPaths.data("client.json"));
        com.google.gson.JsonObject root = target.readObject();
        if (root == null) {
            root = new com.google.gson.JsonObject();
        }
        com.google.gson.JsonObject prefixJson = new JsonStore(prefixFile).readObject();
        if (prefixJson != null && prefixJson.has("prefix")) {
            root.add("prefix", prefixJson.get("prefix"));
        }
        com.google.gson.JsonObject bindJson = new JsonStore(bindFile).readObject();
        if (bindJson != null && bindJson.has("BindKey")) {
            root.add("guiKey", bindJson.get("BindKey"));
        }
        if (target.write(root)) {
            delete(prefixFile);
            delete(bindFile);
            report.add("prefix.json + Bind.json -> data/client.json");
        }
    }

    private void migrateMedia() {
        Path root = AxelotolPaths.root();
        for (String name : MEDIA_FILES) {
            move(root.resolve(name), AxelotolPaths.media().resolve(name));
        }
    }

    private void migrateScripts() {
        Path scripts = AxelotolPaths.scripts();
        if (!Files.isDirectory(scripts)) {
            return;
        }
        AxelotolPaths.ensureDirectory(AxelotolPaths.scriptDocs());
        move(scripts.resolve("README.txt"), AxelotolPaths.scriptDocs().resolve("legacy-README.txt"));
        move(scripts.resolve("WIKI.txt"), AxelotolPaths.scriptDocs().resolve("legacy-WIKI.txt"));
    }

    private void moveAll(Path fromDir, Path toDir, String[][] pairs) {
        for (String[] pair : pairs) {
            move(fromDir.resolve(pair[0]), toDir.resolve(pair[1]));
        }
    }

    private void move(Path from, Path to) {
        if (!SourceGuard.writable(from) || !SourceGuard.writable(to)) return;
        if (from == null || to == null || !Files.isRegularFile(from)) {
            return;
        }
        try {
            if (Files.isSameFile(from, to)) {
                return;
            }
        } catch (IOException ignored) {
        }
        try {
            Path parent = to.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            if (Files.exists(to)) {
                Path keep = to.resolveSibling(to.getFileName() + ".old-" + java.util.UUID.randomUUID());
                Files.move(to, keep);
            }
            Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
            report.add(AxelotolPaths.describe(from) + " -> " + AxelotolPaths.describe(to));
        } catch (IOException exception) {
            StorageLog.warn("Не удалось перенести " + AxelotolPaths.describe(from) + ": " + exception.getMessage());
        }
    }

    private void moveDirectory(Path from, Path to) {
        if (!SourceGuard.writable(from) || !SourceGuard.writable(to)) return;
        if (from == null || to == null || !Files.isDirectory(from)) {
            return;
        }
        try {
            if (Files.isSameFile(from, to)) {
                return;
            }
        } catch (IOException ignored) {
        }
        try {
            Path parent = to.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            if (!Files.exists(to)) {
                Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
                report.add(AxelotolPaths.describe(from) + "/ -> " + AxelotolPaths.describe(to) + "/");
                return;
            }
            mergeDirectory(from, to);
            report.add(AxelotolPaths.describe(from) + "/ -> " + AxelotolPaths.describe(to) + "/");
        } catch (IOException exception) {
            StorageLog.warn("Не удалось перенести каталог " + AxelotolPaths.describe(from) + ": " + exception.getMessage());
        }
    }

    private void mergeDirectory(Path from, Path to) {
        if (!SourceGuard.writable(from) || !SourceGuard.writable(to)) return;
        try (Stream<Path> stream = Files.walk(from)) {
            List<Path> entries = stream.toList();
            for (Path entry : entries) {
                Path relative = from.relativize(entry);
                if (relative.toString().isEmpty()) {
                    continue;
                }
                Path destination = to.resolve(relative.toString());
                SourceGuard.check(entry, destination);
                if (Files.isSymbolicLink(entry)) continue;
                if (Files.isDirectory(entry)) {
                    Files.createDirectories(destination);
                    continue;
                }
                if (Files.exists(destination)) {
                    continue;
                }
                Path parent = destination.getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                Files.move(entry, destination);
            }
        } catch (IOException exception) {
            StorageLog.warn("Слияние каталогов не удалось: " + exception.getMessage());
            return;
        }
        prune(from);
    }

    private void delete(Path path) {
        if (!SourceGuard.writable(path)) return;
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
        }
    }

    private void deleteIfEmpty(Path directory) {
        if (!SourceGuard.writable(directory)) return;
        if (directory == null || !Files.isDirectory(directory)) {
            return;
        }
        try (Stream<Path> stream = Files.list(directory)) {
            if (stream.findAny().isEmpty()) {
                Files.delete(directory);
            }
        } catch (IOException ignored) {
        }
    }

    private void prune(Path directory) {
        if (!SourceGuard.writable(directory)) return;
        if (directory == null || !Files.exists(directory)) {
            return;
        }
        try (Stream<Path> stream = Files.walk(directory)) {
            List<Path> entries = new ArrayList<>(stream.toList());
            for (int i = entries.size() - 1; i >= 0; i--) {
                Path entry = entries.get(i);
                if (Files.isDirectory(entry, java.nio.file.LinkOption.NOFOLLOW_LINKS)) deleteIfEmpty(entry);
            }
        } catch (IOException ignored) {
        }
    }
}
