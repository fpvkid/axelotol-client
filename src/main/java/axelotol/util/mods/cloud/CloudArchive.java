package axelotol.util.mods.cloud;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.CRC32;
import java.util.zip.CheckedInputStream;

final class CloudArchive implements AutoCloseable {
    private static final long LIMIT = 512L * 1024 * 1024;
    private final Path stage;
    private final Map<Path, Path> writes = new LinkedHashMap<>();
    private final Set<Path> removals = new HashSet<>();
    private long bytes;
    private boolean keep;
    private boolean failed;

    CloudArchive() throws IOException { stage = Files.createTempDirectory("axelotol-cloud-"); }
    int files() { return writes.size(); }
    long bytes() { return bytes; }

    void unpack(Path root, byte[] archive, Predicate<Path> allowed, boolean replace) throws IOException {
        try {
            stage(root, archive, allowed, replace);
        } catch (IOException | RuntimeException error) {
            failed = true;
            throw error;
        }
    }

    private void stage(Path root, byte[] archive, Predicate<Path> allowed, boolean replace) throws IOException {
        root = root.toAbsolutePath().normalize();
        safe(root);
        if (archive.length < 4 || archive[0] != 'P' || archive[1] != 'K') throw new IOException("Повреждён архив копии");
        if (replace && Files.exists(root)) {
            try (var paths = Files.walk(root)) {
                for (Path path : paths.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)).toList()) {
                    if (allowed.test(root.relativize(path))) removals.add(path);
                }
            }
        }
        Set<Path> entries = new HashSet<>();
        Path input = Files.createTempFile(stage, "archive-", ".zip");
        try {
            Files.write(input, archive);
            try (ZipFile zip = new ZipFile(input.toFile(), java.nio.charset.StandardCharsets.UTF_8)) {
                var contents = zip.entries();
                while (contents.hasMoreElements()) {
                    ZipEntry entry = contents.nextElement();
                    String name = entry.getName().replace('\\', '/');
                    if (name.startsWith("/") || name.contains(":") || name.indexOf('\0') >= 0) throw new IOException("Недопустимый путь в копии");
                    Path target = root.resolve(name).normalize();
                    if (!target.startsWith(root) || target.equals(root)) throw new IOException("Недопустимый путь в копии");
                    safe(target);
                    if (entry.isDirectory()) continue;
                    if (!entries.add(target) || writes.containsKey(target)) throw new IOException("Повторяющийся файл в копии");
                    if (entries.size() > 20000) throw new IOException("В копии слишком много файлов");
                    if (!allowed.test(root.relativize(target))) throw new IOException("Файл не относится к выбранному разделу: " + name);
                    Path output = stage.resolve("new-" + writes.size());
                    CRC32 crc = new CRC32();
                    long before = bytes;
                    try (InputStream in = new CheckedInputStream(zip.getInputStream(entry), crc); OutputStream out = Files.newOutputStream(output)) {
                        copy(in, out);
                    }
                    if (crc.getValue() != entry.getCrc() || bytes - before != entry.getSize()) throw new IOException("Повреждён файл в копии: " + name);
                    writes.put(target, output);
                }
            }
        } finally {
            Files.deleteIfExists(input);
        }
    }

    void commit() throws IOException {
        if (failed) throw new IOException("Копия не была полностью прочитана");
        Set<Path> targets = new java.util.LinkedHashSet<>(removals);
        targets.addAll(writes.keySet());
        Map<Path, Path> originals = new LinkedHashMap<>();
        for (Path target : targets) {
            safe(target);
            if (Files.exists(target)) {
                if (!Files.isRegularFile(target)) throw new IOException("Путь занят папкой: " + target.getFileName());
                Path backup = stage.resolve("old-" + originals.size());
                Files.copy(target, backup, StandardCopyOption.COPY_ATTRIBUTES);
                originals.put(target, backup);
            } else originals.put(target, null);
        }
        List<Path> touched = new ArrayList<>();
        try {
            for (Path target : targets) {
                safe(target);
                touched.add(target);
                Path source = writes.get(target);
                if (source == null) Files.deleteIfExists(target);
                else replace(source, target);
            }
        } catch (IOException error) {
            for (Path target : touched.reversed()) {
                try {
                    Path original = originals.get(target);
                    if (original == null) Files.deleteIfExists(target);
                    else replace(original, target);
                } catch (IOException rollback) { error.addSuppressed(rollback); keep = true; }
            }
            if (keep) throw new IOException("Восстановление прервано. Исходные файлы сохранены в " + stage, error);
            throw error;
        }
    }

    private void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buffer = new byte[16384];
        int count;
        while ((count = in.read(buffer)) != -1) {
            bytes += count;
            if (bytes > LIMIT) throw new IOException("Распакованная копия больше 512 МБ");
            out.write(buffer, 0, count);
        }
    }
    static void safe(Path path) throws IOException {
        for (Path part = path.toAbsolutePath(); part != null; part = part.getParent()) {
            if (Files.isSymbolicLink(part) || Files.exists(part, LinkOption.NOFOLLOW_LINKS) && Files.readAttributes(part, java.nio.file.attribute.BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS).isOther()) {
                throw new IOException("Ссылки на другие папки не поддерживаются: " + part.getFileName());
            }
        }
    }
    private static void replace(Path source, Path target) throws IOException {
        Files.createDirectories(target.getParent());
        Path temp = Files.createTempFile(target.getParent(), ".cloud-", ".tmp");
        try {
            Files.copy(source, temp, StandardCopyOption.REPLACE_EXISTING);
            try { Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (java.nio.file.AtomicMoveNotSupportedException e) { Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temp); }
    }
    public void close() throws IOException {
        if (keep) return;
        try (var paths = Files.walk(stage)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
        }
    }
}
