package axelotol.util.config.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class SourceGuard {
    private static final long TRUST_NANOS = 30_000_000_000L;
    private static final Map<Path, Long> TRUSTED = new ConcurrentHashMap<>();

    private SourceGuard() {}

    public static boolean writable(Path path) {
        if (path == null) return false;
        Path absolute = path.toAbsolutePath().normalize();
        long now = System.nanoTime();
        Long trusted = TRUSTED.get(absolute);
        if (trusted != null && now - trusted < TRUST_NANOS) return true;
        if (!allowed(absolute)) return false;
        try {
            if (!allowed(realPath(absolute))) return false;
        } catch (IOException failure) {
            return false;
        }
        if (TRUSTED.size() > 512) TRUSTED.clear();
        TRUSTED.put(absolute, now);
        return true;
    }

    public static void check(Path... paths) throws IOException {
        for (Path path : paths) {
            if (!writable(path)) throw new IOException("Source directory is protected: " + path);
        }
    }

    private static boolean allowed(Path path) {
        for (Path parent = path; parent != null; parent = parent.getParent()) {
            if (Files.exists(parent.resolve(".git"))
                    || (Files.isDirectory(parent.resolve("src")) && Files.isRegularFile(parent.resolve("build.gradle")))) {
                if (!path.startsWith(parent.resolve("run"))) return false;
            }
        }
        return true;
    }

    private static Path realPath(Path path) throws IOException {
        ArrayDeque<Path> tail = new ArrayDeque<>();
        Path current = path;
        while (current != null && !Files.exists(current, LinkOption.NOFOLLOW_LINKS)) {
            tail.addFirst(current.getFileName());
            current = current.getParent();
        }
        if (current == null) throw new IOException("Missing filesystem root");
        Path real = current.toRealPath();
        for (Path name : tail) real = real.resolve(name);
        return real.normalize();
    }
}
