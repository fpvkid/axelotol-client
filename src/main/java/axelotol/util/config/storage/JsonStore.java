package axelotol.util.config.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public final class JsonStore {

    public static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .serializeSpecialFloatingPointValues()
            .create();

    private static final String TEMP_SUFFIX = ".tmp";
    private static final String BROKEN_SUFFIX = ".broken";

    private final Path file;
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    public JsonStore(Path file) {
        this.file = file;
    }

    public Path file() {
        return file;
    }

    public boolean exists() {
        return Files.isRegularFile(file);
    }

    public long lastModified() {
        try {
            return Files.getLastModifiedTime(file).toMillis();
        } catch (IOException ignored) {
            return 0L;
        }
    }

    public long size() {
        try {
            return Files.size(file);
        } catch (IOException ignored) {
            return 0L;
        }
    }

    public boolean writeText(String content) {
        if (content == null || axelotol.util.panic.SelfDestructGuard.isActive()) return false;
        if (!SourceGuard.writable(file)) return false;
        lock.writeLock().lock();
        Path temp = null;
        try {
            Path parent = file.getParent();
            if (parent != null) Files.createDirectories(parent);
            temp = Files.createTempFile(file.toAbsolutePath().getParent(), file.getFileName() + ".", TEMP_SUFFIX);
            Files.writeString(temp, content, StandardCharsets.UTF_8);
            moveWithRetry(temp, file);
            StorageLog.debug("Записан " + AxelotolPaths.describe(file) + " (" + content.length() + " симв.)");
            return true;
        } catch (IOException exception) {
            StorageLog.error("Запись " + AxelotolPaths.describe(file) + " не удалась: " + exception.getMessage());
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException ignored) {}
            }
            return false;
        } finally {
            lock.writeLock().unlock();
        }
    }

    private static void moveWithRetry(Path source, Path target) throws IOException {
        IOException lastError = null;
        for (int i = 0; i < 3; i++) {
            try {
                try {
                    Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException ignored) {
                    Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
                }
                return;
            } catch (IOException e) {
                lastError = e;
                if (i < 2) {
                    try {
                        Thread.sleep(25L);
                    } catch (InterruptedException interruptedException) {
                        Thread.currentThread().interrupt();
                        throw lastError;
                    }
                }
            }
        }
        throw lastError;
    }

    public String readText() {
        lock.readLock().lock();
        try {
            if (!Files.isRegularFile(file)) {
                return null;
            }
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            StorageLog.error("Чтение " + AxelotolPaths.describe(file) + " не удалось: " + exception.getMessage());
            return null;
        } finally {
            lock.readLock().unlock();
        }
    }

    public boolean write(JsonElement element) {
        if (element == null) {
            return false;
        }
        return writeText(GSON.toJson(element));
    }

    public JsonElement read() {
        String content = readText();
        if (content == null || content.isBlank()) {
            return null;
        }
        try {
            return JsonParser.parseString(content);
        } catch (Exception exception) {
            quarantine(exception);
            return null;
        }
    }

    public JsonObject readObject() {
        JsonElement element = read();
        if (element == null || !element.isJsonObject()) {
            return null;
        }
        return element.getAsJsonObject();
    }

    public JsonArray readArray() {
        JsonElement element = read();
        if (element == null) {
            return null;
        }
        if (element.isJsonArray()) {
            return element.getAsJsonArray();
        }
        return null;
    }

    private void quarantine(Exception cause) {
        if (!SourceGuard.writable(file)) return;
        StorageLog.error("Файл " + AxelotolPaths.describe(file) + " повреждён: " + cause.getMessage());
        try {
            Path broken = file.resolveSibling(file.getFileName() + BROKEN_SUFFIX);
            Files.move(file, broken, StandardCopyOption.REPLACE_EXISTING);
            StorageLog.warn("Повреждённый файл перемещён в " + AxelotolPaths.describe(broken));
        } catch (IOException exception) {
            StorageLog.error("Не удалось изолировать повреждённый файл: " + exception.getMessage());
        }
    }

    public boolean backupTo(Path target) {
        if (axelotol.util.panic.SelfDestructGuard.isActive()) return false;
        if (!SourceGuard.writable(target)) return false;
        lock.readLock().lock();
        try {
            if (!Files.isRegularFile(file)) {
                return false;
            }
            Path parent = target.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException exception) {
            StorageLog.error("Резервная копия " + AxelotolPaths.describe(file) + " не создана: " + exception.getMessage());
            return false;
        } finally {
            lock.readLock().unlock();
        }
    }

    public boolean delete() {
        if (axelotol.util.panic.SelfDestructGuard.isActive() || !SourceGuard.writable(file)) return false;
        lock.writeLock().lock();
        try {
            return Files.deleteIfExists(file);
        } catch (IOException exception) {
            StorageLog.error("Удаление " + AxelotolPaths.describe(file) + " не удалось: " + exception.getMessage());
            return false;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public static String optString(JsonObject object, String key, String fallback) {
        try {
            if (object != null && object.has(key) && object.get(key).isJsonPrimitive()) {
                return object.get(key).getAsString();
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    public static int optInt(JsonObject object, String key, int fallback) {
        try {
            if (object != null && object.has(key) && object.get(key).isJsonPrimitive()) {
                return object.get(key).getAsInt();
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    public static long optLong(JsonObject object, String key, long fallback) {
        try {
            if (object != null && object.has(key) && object.get(key).isJsonPrimitive()) {
                return object.get(key).getAsLong();
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    public static float optFloat(JsonObject object, String key, float fallback) {
        try {
            if (object != null && object.has(key) && object.get(key).isJsonPrimitive()) {
                return object.get(key).getAsFloat();
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    public static boolean optBoolean(JsonObject object, String key, boolean fallback) {
        try {
            if (object != null && object.has(key) && object.get(key).isJsonPrimitive()) {
                return object.get(key).getAsBoolean();
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    public static JsonObject optObject(JsonObject object, String key) {
        try {
            if (object != null && object.has(key) && object.get(key).isJsonObject()) {
                return object.getAsJsonObject(key);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public static JsonArray optArray(JsonObject object, String key) {
        try {
            if (object != null && object.has(key) && object.get(key).isJsonArray()) {
                return object.getAsJsonArray(key);
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
