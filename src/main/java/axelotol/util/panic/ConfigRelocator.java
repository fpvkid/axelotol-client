package axelotol.util.panic;

import axelotol.util.config.storage.AxelotolPaths;
import axelotol.util.config.storage.SourceGuard;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.DosFileAttributeView;
import java.util.UUID;

public final class ConfigRelocator {
    private final Path originalPath;
    private final Path hiddenPath;
    private final boolean recovery;
    private volatile boolean relocated;

    public ConfigRelocator() {
        this(resolveOriginalPath(), recoveryDirectory().resolve("{" + UUID.randomUUID() + "}"), false);
    }

    private static Path recoveryDirectory() {
        String local = System.getenv("LOCALAPPDATA");
        Path data = local == null || local.isBlank()
                ? Path.of(System.getProperty("user.home"), ".local", "share") : Path.of(local);
        return recoveryDirectory(resolveOriginalPath(), data.resolve("Axelotol").resolve("recovery"));
    }

    static Path recoveryDirectory(Path original, Path preferred) {
        Path game = original.toAbsolutePath().normalize().getParent();
        if (!preferred.toAbsolutePath().normalize().startsWith(game)
                && SourceGuard.writable(preferred) && sameVolume(original, preferred)) return preferred;

        for (Path parent = game.getParent(); parent != null; parent = parent.getParent()) {
            Path candidate = parent.resolve(".axelotol-recovery");
            if (Files.isWritable(parent) && SourceGuard.writable(candidate)
                    && sameVolume(original, candidate)) return candidate;
        }
        return preferred;
    }

    private static boolean sameVolume(Path first, Path second) {
        try {
            while (first != null && Files.notExists(first)) first = first.getParent();
            while (second != null && Files.notExists(second)) second = second.getParent();
            return first != null && second != null && Files.getFileStore(first).equals(Files.getFileStore(second));
        } catch (IOException failure) {
            return false;
        }
    }

    public ConfigRelocator(Path hiddenPath) {
        this(resolveOriginalPath(), hiddenPath, true);
        String name = this.hiddenPath.getFileName().toString();
        if (!hiddenPath.isAbsolute() || !(name.startsWith(".axelotol-panic-") || name.matches("\\{[0-9a-fA-F-]{36}\\}"))) {
            throw new IllegalArgumentException("Invalid config backup path");
        }
    }

    ConfigRelocator(Path originalPath, Path hiddenPath, boolean relocated) {
        this.originalPath = originalPath.toAbsolutePath().normalize();
        this.hiddenPath = hiddenPath.toAbsolutePath().normalize();
        this.recovery = relocated;
        this.relocated = relocated && Files.isDirectory(this.hiddenPath);
        if (this.originalPath.getFileName() == null
                || !this.originalPath.getFileName().toString().equalsIgnoreCase(AxelotolPaths.ROOT_NAME)
                || this.hiddenPath.startsWith(this.originalPath) || this.originalPath.startsWith(this.hiddenPath)) {
            throw new IllegalArgumentException("Invalid config relocation paths");
        }
    }

    private static Path resolveOriginalPath() {
        Path base = AxelotolPaths.gameDirectory();
        Path exact = base.resolve(AxelotolPaths.ROOT_NAME);
        if (Files.exists(exact)) return exact;
        Path lower = base.resolve("axelotol");
        return Files.exists(lower) ? lower : exact;
    }

    public static boolean isDev() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment();
    }

    public static void unhideDev() {
        unhideDirectory(resolveOriginalPath());
    }

    private static void unhideDirectory(Path path) {
        setHidden(path, false);
    }

    private static void setHidden(Path path, boolean hidden) {
        if (!SourceGuard.writable(path)) return;
        if (Files.isSymbolicLink(path)) return;
        try {
            DosFileAttributeView view = Files.getFileAttributeView(path, DosFileAttributeView.class);
            if (view != null) {
                view.setHidden(hidden);
                if (!hidden) view.setSystem(false);
            }
        } catch (IOException ignored) {}
    }

    public boolean relocate() {
        synchronized (AxelotolPaths.class) {
            return move();
        }
    }

    private boolean move() {
        if (!SourceGuard.writable(originalPath) || !SourceGuard.writable(hiddenPath)) return false;
        if (relocated) return extras();
        if (Files.isSymbolicLink(originalPath) || Files.exists(hiddenPath, LinkOption.NOFOLLOW_LINKS)) return false;
        if (Files.notExists(originalPath)) return extras();
        try {
            Files.createDirectories(hiddenPath.getParent());
            if (!Files.getFileStore(originalPath).equals(Files.getFileStore(hiddenPath.getParent()))) return false;
            Files.move(originalPath, hiddenPath);
            relocated = true;
            return extras();
        } catch (IOException failure) {
            return false;
        }
    }

    private boolean extras() {
        Path legacy = originalPath.getParent().resolve("config/axelotol");
        if (Files.notExists(legacy)) return true;
        if (!SourceGuard.writable(legacy) || Files.isSymbolicLink(legacy)) return false;
        Path target = hiddenPath.resolve("data/accounts");
        if (Files.exists(target)) target = target.resolve("legacy-" + UUID.randomUUID());
        try {
            SourceGuard.check(target);
            Files.createDirectories(target.getParent());
            Files.move(legacy, target);
            relocated = true;
            return true;
        } catch (IOException failure) {
            return false;
        }
    }

    public boolean restore() {
        if (!SourceGuard.writable(originalPath) || !SourceGuard.writable(hiddenPath)) return false;
        if (!relocated) {
            boolean present = !recovery || Files.isDirectory(originalPath);
            if (present) unhideDirectory(originalPath);
            return present;
        }
        if (Files.isSymbolicLink(hiddenPath) || Files.isSymbolicLink(originalPath)) return false;
        if (Files.notExists(hiddenPath) && Files.isDirectory(originalPath)) {
            relocated = false;
            return true;
        }
        Path conflict = null;
        try {
            if (Files.exists(originalPath, LinkOption.NOFOLLOW_LINKS)) {
                conflict = hiddenPath.resolveSibling(".axelotol-conflict-" + UUID.randomUUID());
                SourceGuard.check(conflict);
                Files.move(originalPath, conflict);
            }
            Files.move(hiddenPath, originalPath);
            unhideDirectory(originalPath);
            relocated = false;
            if (conflict != null) axelotol.util.config.storage.StorageLog.warn("Дополнительные файлы сохранены в " + conflict);
            return true;
        } catch (IOException failure) {
            if (conflict != null && Files.notExists(originalPath)) {
                try {
                    Files.move(conflict, originalPath);
                } catch (IOException ignored) {}
            }
            return false;
        }
    }

    public boolean isRelocated() {
        return relocated;
    }

    public Path getOriginalPath() {
        return originalPath;
    }

    public Path getHiddenPath() {
        return hiddenPath;
    }
}
