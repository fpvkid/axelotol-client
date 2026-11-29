package axelotol.live;

import com.google.gson.JsonParser;
import axelotol.util.config.storage.AxelotolPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

final class ChatStore {
    private static final java.util.concurrent.ScheduledExecutorService IO = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "axelotol-chat-cache");
        thread.setDaemon(true);
        return thread;
    });
    private static ScheduledFuture<?> pending;

    private ChatStore() {}

    private static Path path(String base) {
        return AxelotolPaths.data("live_chat_" + UUID.nameUUIDFromBytes(base.getBytes(StandardCharsets.UTF_8)) + ".json");
    }

    static CompletableFuture<List<ChatLine>> load(String base) {
        return CompletableFuture.supplyAsync(() -> {
            Path file = path(base);
            if (!Files.exists(file)) file = AxelotolPaths.data("live_chat.json");
            try {
                if (!Files.exists(file) || Files.size(file) > 2097152L) return List.of();
                var value = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
                return value.isJsonArray() ? ChatHistory.parse(value.getAsJsonArray()) : List.<ChatLine>of();
            } catch (Exception failure) { return List.of(); }
        }, IO);
    }

    static synchronized void save(String base, List<ChatLine> lines) {
        List<ChatLine> copy = List.copyOf(lines);
        if (pending != null) pending.cancel(false);
        pending = IO.schedule(() -> {
            Path file = path(base), temp = file.resolveSibling(file.getFileName() + ".tmp");
            try {
                AxelotolPaths.ensureDirectory(file.getParent());
                Files.writeString(temp, ChatHistory.json(copy).toString(), StandardCharsets.UTF_8);
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
                try { Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING); } catch (Exception ignored) {}
            } catch (Exception ignored) {
            } finally {
                try { Files.deleteIfExists(temp); } catch (Exception ignored) {}
            }
        }, 400, TimeUnit.MILLISECONDS);
    }
}
