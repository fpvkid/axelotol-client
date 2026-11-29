package axelotol.screens.menu.account;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import axelotol.util.config.storage.AxelotolPaths;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class Meta {
    private static final Gson GSON = new Gson();
    private static Meta loaded;
    private transient Path file;
    private Last last;

    private Set<String> pinned = new HashSet<>();
    private Map<String, Long> used = new HashMap<>();
    private Map<String, Integer> logins = new HashMap<>();
    private Map<String, Long> added = new HashMap<>();

    static Meta get() {
        if (loaded == null) loaded = read(AxelotolPaths.accounts().resolve("accounts.json"));
        return loaded;
    }

    static Meta read(Path file) {
        Meta value = null;
        try (Reader reader = Files.newBufferedReader(file)) {
            value = GSON.fromJson(reader, Meta.class);
        } catch (IOException | JsonParseException ignored) {
        }
        if (value == null) value = new Meta();
        value.file = file;
        if (value.pinned == null) value.pinned = new HashSet<>();
        if (value.used == null) value.used = new HashMap<>();
        if (value.logins == null) value.logins = new HashMap<>();
        if (value.added == null) value.added = new HashMap<>();
        value.used.values().removeIf(java.util.Objects::isNull);
        value.logins.values().removeIf(java.util.Objects::isNull);
        value.added.values().removeIf(java.util.Objects::isNull);
        if (value.last != null && !value.last.valid()) value.last = null;
        return value;
    }

    Last last() { return last; }

    void remember(UUID id, String name, boolean online) {
        Last next = new Last(id, name, online);
        if (!next.valid() || next.equals(last)) return;
        last = next;
        save();
    }

    int logins(UUID id) {
        return logins.getOrDefault(id.toString(), 0);
    }

    long added(UUID id) {
        return added.getOrDefault(id.toString(), 0L);
    }

    void add(UUID id) {
        if (added.putIfAbsent(id.toString(), System.currentTimeMillis()) == null) save();
    }

    boolean pinned(UUID id) {
        return pinned.contains(id.toString());
    }

    long used(UUID id) {
        return used.getOrDefault(id.toString(), 0L);
    }

    void pin(UUID id) {
        if (!pinned.remove(id.toString())) pinned.add(id.toString());
        save();
    }

    void touch(UUID id) {
        used.put(id.toString(), System.currentTimeMillis());
        logins.merge(id.toString(), 1, Integer::sum);
        save();
    }

    void forget(UUID id) {
        if (last != null && id.equals(last.id())) last = null;
        pinned.remove(id.toString());
        used.remove(id.toString());
        logins.remove(id.toString());
        added.remove(id.toString());
        save();
    }

    private void save() {
        synchronized (AxelotolPaths.class) {
            write();
        }
    }

    private void write() {
        if (axelotol.util.panic.SelfDestructGuard.isActive() || !axelotol.util.config.storage.SourceGuard.writable(file)) return;
        Path temp = null;
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            temp = Files.createTempFile(file.toAbsolutePath().getParent(), "accounts-", ".tmp");
            Files.writeString(temp, GSON.toJson(this));
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException error) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException error) {
            org.slf4j.LoggerFactory.getLogger(Meta.class).warn("Could not save account preferences ({})", error.getClass().getSimpleName());
        } finally {
            if (temp != null) try { Files.deleteIfExists(temp); } catch (IOException ignored) {}
        }
    }

    record Last(UUID id, String name, boolean online) {
        boolean valid() {
            return id != null && name != null && name.matches("[A-Za-z0-9_]{1,16}")
                    && (online || id.equals(UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(java.nio.charset.StandardCharsets.UTF_8))));
        }
    }
}
