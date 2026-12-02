package axelotol.util.panic;

import axelotol.util.config.storage.AxelotolPaths;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

public final class LogSanitizer {
    private static final long MAX_CHARS = 16 * 1024 * 1024;
    private LogSanitizer() {}

    public static void clean() {
        Path dir = AxelotolPaths.gameDirectory().resolve("logs");
        long deadline = System.nanoTime() + 2_500_000_000L;
        cleanPlainFile(dir.resolve("latest.log"), LogSanitizer::isClientLogLine, MAX_CHARS, deadline);
        int count = 0;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(dir, "*.log.gz")) {
            for (Path file : files) {
                if (++count > 8 || System.nanoTime() >= deadline) break;
                cleanFile(file, LogSanitizer::isClientLogLine, MAX_CHARS, deadline);
            }
        } catch (IOException ignored) {}
    }

    static boolean cleanPlainFile(Path file, Predicate<String> filter, long limit, long deadline) {
        if (!axelotol.util.config.storage.SourceGuard.writable(file)) return false;
        Path temp = null;
        try {
            if (Files.isSymbolicLink(file) || !Files.isRegularFile(file) || Files.size(file) > MAX_CHARS) return false;
            temp = Files.createTempFile(file.getParent(), ".log-clean-", ".tmp");
            boolean changed;
            try (Reader reader = new InputStreamReader(Files.newInputStream(file), StandardCharsets.UTF_8);
                 Writer writer = new BufferedWriter(new OutputStreamWriter(Files.newOutputStream(temp), StandardCharsets.UTF_8))) {
                changed = filter(reader, writer, filter, limit, deadline);
            }
            if (changed) {
                try {
                    Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException failure) {
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
                }
            }
            return changed;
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

    static boolean cleanFile(Path file, Predicate<String> filter, long limit, long deadline) {
        if (!axelotol.util.config.storage.SourceGuard.writable(file)) return false;
        Path temp = null;
        try {
            if (Files.isSymbolicLink(file) || !Files.isRegularFile(file) || Files.size(file) > MAX_CHARS) return false;
            temp = Files.createTempFile(file.getParent(), ".log-clean-", ".tmp");
            boolean changed;
            try (Reader reader = new InputStreamReader(new GZIPInputStream(Files.newInputStream(file)), StandardCharsets.UTF_8);
                 Writer writer = new BufferedWriter(new OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(temp)), StandardCharsets.UTF_8))) {
                changed = filter(reader, writer, filter, limit, deadline);
            }
            if (changed) {
                try {
                    Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException failure) {
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
                }
            }
            return changed;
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

    private static boolean filter(Reader reader, Writer writer, Predicate<String> filter, long limit, long deadline) throws IOException {
        char[] buffer = new char[8192];
        StringBuilder line = new StringBuilder();
        long chars = 0;
        boolean changed = false;
        int count;
        while ((count = reader.read(buffer)) != -1) {
            chars += count;
            if (chars > limit || System.nanoTime() >= deadline) throw new IOException("Log cleanup budget exceeded");
            for (int i = 0; i < count; i++) {
                char ch = buffer[i];
                if (ch == '\n') {
                    if (filter.test(line.toString())) changed = true;
                    else {
                        writer.write(line.toString());
                        writer.write('\n');
                    }
                    line.setLength(0);
                } else {
                    if (line.length() >= 65536) throw new IOException("Log line too long");
                    line.append(ch);
                }
            }
        }
        if (!line.isEmpty()) {
            if (filter.test(line.toString())) changed = true;
            else writer.write(line.toString());
        }
        return changed;
    }

    public static boolean isClientLogLine(String line) {
        if (line == null || line.isBlank()) return false;
        String lower = line.toLowerCase(Locale.ROOT);
        if (lower.contains("axelotol")) return true;
        if (lower.contains("deeprage")) return true;
        if (lower.contains("kkkshkea")) return true;
        if (lower.contains("nprotected")) return true;
        if (lower.contains("combatdiag")) return true;
        if (lower.contains("auradiag")) return true;
        if (lower.contains("autocrystal")) return true;
        if (lower.contains("triggerbot")) return true;
        if (lower.contains("baritone")) return true;
        if (lower.contains("replayclip")) return true;
        if (lower.contains("selfdestruct")) return true;
        if (lower.contains("chunkanimator")) return true;
        if (lower.contains("blockbreakfx")) return true;
        if (lower.contains("handsmoke")) return true;
        if (lower.contains("killaura")) return true;
        if (lower.contains("backtrack")) return true;
        if (lower.contains("macetarget")) return true;
        if (lower.contains("clickgui")) return true;
        if (lower.contains("selfdestruct")) return true;
        if (lower.contains("heartbeatmanager")) return true;
        if (lower.contains("cloudstoragemanager")) return true;
        if (lower.contains("rich/") || lower.contains("rich.")) return true;
        var cm = axelotol.cmd.CommandManager.getInstance();
        String prefix = cm != null ? cm.getPrefix() : ".";
        if (prefix != null && !prefix.isEmpty() && lower.contains("[chat] " + prefix)) return true;
        return false;
    }
}
