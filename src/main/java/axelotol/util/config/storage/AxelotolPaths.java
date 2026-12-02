package axelotol.util.config.storage;

import net.fabricmc.loader.api.FabricLoader;
import axelotol.util.panic.SelfDestructController;
import axelotol.util.panic.SelfDestructGuard;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public final class AxelotolPaths {

    public static final String ROOT_NAME = "axelotol";

    private static final String DIR_CONFIGS = "configs";
    private static final String DIR_PROFILES = "profiles";
    private static final String DIR_DATA = "data";
    private static final String DIR_NEURO = "neuro";
    private static final String DIR_SCRIPTS = "scripts";
    private static final String DIR_CACHE = "cache";
    private static final String DIR_MEDIA = "media";
    private static final String DIR_BACKUP = "backups";
    private static final String DIR_ICONS = "icons";
    private static final String DIR_TEXTURES = "textures";

    private static final String FILE_ACTIVE_CONFIG = "autoconfig.json";

    private static volatile Path gameDirectory;

    private AxelotolPaths() {
    }

    public static void init() {
        if (gameDirectory == null) {
            synchronized (AxelotolPaths.class) {
                if (gameDirectory == null) {
                    gameDirectory = resolveGameDirectory();
                }
            }
        }
    }

    private static Path resolveGameDirectory() {
        try {
            return FabricLoader.getInstance().getGameDir().toAbsolutePath().normalize();
        } catch (Throwable ignored) {
            return Path.of("").toAbsolutePath().normalize();
        }
    }

    public static Path gameDirectory() {
        init();
        return gameDirectory;
    }

    public static Path root() {
        init();
        Path relocated = relocatedRoot();
        return relocated != null ? relocated : gameDirectory.resolve(ROOT_NAME);
    }

    private static Path relocatedRoot() {
        try {
            if (!SelfDestructGuard.isActive()) {
                return null;
            }
            SelfDestructController controller = SelfDestructController.getInstance();
            if (controller == null || controller.getConfigRelocator() == null) {
                return null;
            }
            if (!controller.getConfigRelocator().isRelocated()) {
                return null;
            }
            return controller.getConfigRelocator().getHiddenPath();
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static Path configs() {
        return root().resolve(DIR_CONFIGS);
    }

    public static Path activeConfig() {
        return configs().resolve(FILE_ACTIVE_CONFIG);
    }

    public static Path profiles() {
        return configs().resolve(DIR_PROFILES);
    }

    public static Path profile(String name) {
        return profiles().resolve(sanitizeFileName(name) + ".json");
    }

    public static Path data() {
        return root().resolve(DIR_DATA);
    }

    public static Path data(String fileName) {
        return data().resolve(fileName);
    }

    public static Path accounts() {
        return data().resolve("accounts");
    }

    public static Path textures() {
        return root().resolve(DIR_TEXTURES);
    }

    public static Path texturePack() {
        return textures().resolve("pack");
    }

    public static Path customCrosshair() {
        return textures().resolve("crosshair.png");
    }

    public static Path external() {
        String local = System.getenv("LOCALAPPDATA");
        Path base = local == null || local.isBlank() ? Path.of(System.getProperty("user.home"), ".local", "share") : Path.of(local);
        return external(gameDirectory(), base);
    }

    public static Path external(Path game, Path base) {
        String id = game.toAbsolutePath().normalize().toString();
        if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) id = id.toLowerCase(Locale.ROOT);
        try {
            byte[] hash = java.security.MessageDigest.getInstance("SHA-256").digest(id.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return base.toAbsolutePath().normalize().resolve("D3DSCache").resolve("instances")
                    .resolve(java.util.HexFormat.of().formatHex(hash, 0, 16));
        } catch (java.security.NoSuchAlgorithmException failure) {
            throw new IllegalStateException(failure);
        }
    }

    public static Path scripts() {
        return root().resolve(DIR_SCRIPTS);
    }

    public static Path scriptDocs() {
        return scripts().resolve("docs");
    }

    public static Path scriptExamples() {
        return scripts().resolve("examples");
    }

    public static Path scriptStorage() {
        return scripts().resolve("storage");
    }

    public static Path scriptDisabled() {
        return scripts().resolve("disabled");
    }

    public static Path cache() {
        return root().resolve(DIR_CACHE);
    }

    public static Path icons() {
        return root().resolve(DIR_ICONS);
    }

    public static Path media() {
        return root().resolve(DIR_MEDIA);
    }

    public static Path backups() {
        return root().resolve(DIR_BACKUP);
    }

    public static Path autobuy() {
        return root().resolve("autobuy");
    }

    public static Path[] managedDirectories() {
        return new Path[]{
                root(),
                configs(),
                profiles(),
                data(),
                scripts(),
                scriptDocs(),
                scriptExamples(),
                scriptStorage(),
                cache(),
                media(),
                backups()
        };
    }

    public static void createLayout() {
        if (SelfDestructGuard.isActive()) return;
        for (Path directory : managedDirectories()) {
            ensureDirectory(directory);
        }
    }

    public static boolean ensureDirectory(Path directory) {
        if (directory == null || SelfDestructGuard.isActive()) return false;
        if (!SourceGuard.writable(directory)) return false;
        try {
            Files.createDirectories(directory);
            return true;
        } catch (IOException exception) {
            StorageLog.error("Не удалось создать каталог " + directory + ": " + exception.getMessage());
            return false;
        }
    }

    public static String sanitizeFileName(String raw) {
        if (raw == null) {
            return "unnamed";
        }
        String name = raw.trim();
        if (name.toLowerCase(Locale.ROOT).endsWith(".json")) {
            name = name.substring(0, name.length() - 5);
        }
        name = name.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        name = name.replaceAll("[^\\p{L}\\p{N}._\\-]", "_");
        while (name.contains("..")) {
            name = name.replace("..", "_");
        }
        name = name.replaceAll("^[._]+", "");
        if (name.isEmpty()) {
            return "unnamed";
        }
        if (name.length() > 64) {
            name = name.substring(0, 64);
        }
        return name;
    }

    public static String describe(Path path) {
        if (path == null) {
            return "?";
        }
        try {
            Path base = gameDirectory();
            Path normalized = path.toAbsolutePath().normalize();
            if (normalized.startsWith(base)) {
                return base.relativize(normalized).toString().replace('\\', '/');
            }
            return normalized.toString();
        } catch (Throwable ignored) {
            return path.toString();
        }
    }

    public static boolean open(Path path) {
        if (path == null) return false;
        ensureDirectory(Files.isDirectory(path) ? path : path.getParent());
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String target = path.toAbsolutePath().toString();
        try {
            if (os.contains("win")) {
                new ProcessBuilder("explorer.exe", target).start();
                return true;
            } else if (os.contains("mac")) {
                new ProcessBuilder("open", target).start();
                return true;
            } else if (os.contains("nix") || os.contains("nux")) {
                new ProcessBuilder("xdg-open", target).start();
                return true;
            }
        } catch (Throwable ignored) {}
        try {
            net.minecraft.util.Util.getOperatingSystem().open(path.toFile());
            return true;
        } catch (Throwable ignored) {}
        try {
            if (java.awt.Desktop.isDesktopSupported()) {
                java.awt.Desktop.getDesktop().open(path.toFile());
                return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }
}
