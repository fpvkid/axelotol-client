package axelotol.util.perf;

import com.google.gson.JsonObject;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;

final class PerfFile implements AutoCloseable {
    private final Path dir;
    private final long limit;
    private final int keep;
    private final String session = "axelotol-perf-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS")) + "-" + ProcessHandle.current().pid();
    private final JsonObject header;
    private BufferedWriter writer;
    private Path path;
    private long size;
    private int part;

    PerfFile(Path dir, long limit, int keep, JsonObject header) throws IOException {
        this.dir = dir;
        this.limit = limit;
        this.keep = keep;
        this.header = header;
        Files.createDirectories(dir);
        open();
    }

    private void open() throws IOException {
        path = dir.resolve(session + "-" + String.format(java.util.Locale.ROOT, "%03d", part++) + ".jsonl");
        writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
        size = 0;
        append(header.toString());
        writer.flush();
        try (var files = Files.list(dir)) {
            var old = files.filter(p -> p.getFileName().toString().matches("axelotol-perf-\\d{8}-\\d{6}-\\d{3}-\\d+-\\d{3,}\\.jsonl"))
                    .filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS))
                    .sorted(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed()).toList();
            for (int i = keep; i < old.size(); i++) {
                if (!old.get(i).equals(path)) Files.deleteIfExists(old.get(i));
            }
        }
    }

    void write(JsonObject row) throws IOException {
        String line = row.toString();
        if (size + line.getBytes(StandardCharsets.UTF_8).length + 1 > limit) {
            writer.close();
            open();
        }
        append(line);
        writer.flush();
    }

    private void append(String line) throws IOException {
        writer.write(line);
        writer.write('\n');
        size += line.getBytes(StandardCharsets.UTF_8).length + 1;
    }

    Path path() {
        return path;
    }

    @Override
    public void close() throws IOException {
        if (writer != null) writer.close();
    }
}
