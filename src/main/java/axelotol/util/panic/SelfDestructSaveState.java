package axelotol.util.panic;

import axelotol.util.config.storage.AxelotolPaths;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class SelfDestructSaveState {
    record State(boolean active, String hiddenPath) {}
    private static final State EMPTY = new State(false, null);

    public static boolean saveSelfDestructed(boolean active) {
        return saveSelfDestructed(active, null);
    }

    public static boolean saveSelfDestructed(boolean active, String hiddenPath) {
        return write(getStoragePath(), new State(active, hiddenPath));
    }

    public static boolean readSelfDestructed() {
        return readState().active();
    }

    public static String readHiddenPath() {
        return readState().hiddenPath();
    }

    static State readState() {
        Path file = getStoragePath();
        Path old = AxelotolPaths.gameDirectory().resolve(".axelotol-state");
        if (!migrate(old, file) && Files.exists(old) && Files.notExists(file)) return read(old);
        if (Files.exists(file)) return read(file);
        Path game = AxelotolPaths.gameDirectory();
        if (Files.exists(game.resolve("Axelotol")) || Files.exists(game.resolve("axelotol"))) return EMPTY;
        Path legacy = legacyPath();
        if (legacy == null) return EMPTY;
        State state = read(legacy);
        if (!state.active() || state.hiddenPath() == null) return EMPTY;
        try {
            Path hidden = Path.of(state.hiddenPath());
            if (hidden.isAbsolute() && hidden.getFileName() != null
                    && hidden.getFileName().toString().matches("\\{[0-9a-fA-F-]{36}\\}")
                    && Files.isDirectory(hidden) && !Files.isSymbolicLink(hidden)) return state;
        } catch (RuntimeException ignored) {}
        return EMPTY;
    }

    static State read(Path file) {
        try (DataInputStream in = new DataInputStream(Files.newInputStream(file))) {
            boolean active = in.readBoolean();
            in.readLong();
            String hidden = in.available() > 0 ? in.readUTF() : null;
            return new State(active, active ? hidden : null);
        } catch (IOException failure) {
            return EMPTY;
        }
    }

    static boolean write(Path file, State state) {
        if (!axelotol.util.config.storage.SourceGuard.writable(file)) return false;
        Path temp = null;
        try {
            Files.createDirectories(file.getParent());
            temp = Files.createTempFile(file.getParent(), "state-", ".tmp");
            try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(temp))) {
                out.writeBoolean(state.active());
                out.writeLong(System.currentTimeMillis());
                if (state.active() && state.hiddenPath() != null) out.writeUTF(state.hiddenPath());
            }
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException failure) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException failure) {
            return false;
        } finally {
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException ignored) {}
            }
        }
    }

    static boolean migrate(Path old, Path file) {
        if (Files.notExists(old)) return true;
        if (!axelotol.util.config.storage.SourceGuard.writable(old) || !axelotol.util.config.storage.SourceGuard.writable(file)
                || Files.isSymbolicLink(old)) return false;
        try {
            Files.createDirectories(file.getParent());
            Path target = Files.exists(file) ? file.resolveSibling("legacy-" + java.util.UUID.randomUUID() + ".dat") : file;
            Files.move(old, target);
            return true;
        } catch (IOException failure) {
            return false;
        }
    }

    private static Path getStoragePath() {
        return AxelotolPaths.external().resolve("state.dat");
    }

    private static Path legacyPath() {
        String file = System.getProperty("axelotol.panic.legacyState");
        return file == null || file.isBlank() ? null : Path.of(file);
    }
}
