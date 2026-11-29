package axelotol.util.auth;

import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Crypt32Util;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.IDN;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.function.LongSupplier;

public final class PasswordStore {
    private static final int MAGIC = 0x4E584131;
    private static final long TTL = 300000L;
    public interface Protector {
        byte[] seal(byte[] value) throws Exception;
        byte[] open(byte[] value) throws Exception;
    }
    private record Entry(char[] value, long expires) {}
    private final Path root;
    private final Protector protector;
    private final LongSupplier clock;
    private final LinkedHashMap<String, Entry> cache = new LinkedHashMap<>(16, 0.75f, true);
    private final LinkedHashMap<String, char[]> temporary = new LinkedHashMap<>();
    private long revision;

    public PasswordStore(Path root, Protector protector, LongSupplier clock) {
        this.root = root;
        this.protector = protector;
        this.clock = clock;
    }

    public static Protector windows() {
        if (!Platform.isWindows()) return null;
        return new Protector() {
            public byte[] seal(byte[] value) { return Crypt32Util.cryptProtectData(value); }
            public byte[] open(byte[] value) { return Crypt32Util.cryptUnprotectData(value); }
        };
    }

    public boolean persistent() { return protector != null; }
    public synchronized long revision() { return revision; }

    public synchronized String get(String scope) {
        expire();
        if (protector == null) return new String(temporary.getOrDefault(scope, new char[0]));
        Entry hit = cache.get(scope);
        if (hit != null) return new String(hit.value);
        Path file = file(scope);
        if (!Files.exists(file)) return "";
        byte[] plain = null;
        try {
            if (Files.size(file) > 16384L) throw new IOException("Invalid size");
            plain = protector.open(Files.readAllBytes(file));
            try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(plain))) {
                if (in.readInt() != MAGIC || !scope.equals(in.readUTF())) throw new IOException("Invalid scope");
                String password = in.readUTF();
                if (!AuthFlow.validPassword(password) || in.read() != -1) throw new IOException("Invalid value");
                cache(scope, password);
                return password;
            }
        } catch (Exception e) {
            throw new IllegalStateException("Не удалось открыть защищённый пароль", e);
        } finally {
            if (plain != null) Arrays.fill(plain, (byte) 0);
        }
    }

    public synchronized void put(String scope, String password) {
        if (!password.isEmpty() && !AuthFlow.validPassword(password)) throw new IllegalArgumentException("Пароль: до 128 символов без пробелов");
        if (protector == null) {
            char[] old = password.isEmpty() ? temporary.remove(scope) : temporary.put(scope, password.toCharArray());
            if (old != null) Arrays.fill(old, '\0');
            revision++;
            return;
        }
        Path file = file(scope), temp = null;
        byte[] plain = null;
        try {
            if (password.isEmpty()) {
                Files.deleteIfExists(file);
            } else {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                try (DataOutputStream out = new DataOutputStream(bytes)) {
                    out.writeInt(MAGIC);
                    out.writeUTF(scope);
                    out.writeUTF(password);
                }
                plain = bytes.toByteArray();
                byte[] sealed = protector.seal(plain);
                Files.createDirectories(root);
                temp = Files.createTempFile(root, ".auth-", ".tmp");
                Files.write(temp, sealed);
                try { Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
                catch (java.nio.file.AtomicMoveNotSupportedException e) { Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING); }
            }
            cache(scope, password);
            revision++;
        } catch (Exception e) {
            throw new IllegalStateException("Не удалось сохранить защищённый пароль", e);
        } finally {
            if (plain != null) Arrays.fill(plain, (byte) 0);
            if (temp != null) try { Files.deleteIfExists(temp); } catch (IOException ignored) {}
        }
    }

    public synchronized void clearCache() {
        cache.values().forEach(entry -> Arrays.fill(entry.value, '\0'));
        cache.clear();
    }

    private void cache(String scope, String password) {
        Entry old = cache.put(scope, new Entry(password.toCharArray(), clock.getAsLong() + TTL));
        if (old != null) Arrays.fill(old.value, '\0');
        while (cache.size() > 32) Arrays.fill(cache.pollFirstEntry().getValue().value, '\0');
    }

    private void expire() {
        long now = clock.getAsLong();
        cache.values().removeIf(entry -> {
            if (entry.expires > now) return false;
            Arrays.fill(entry.value, '\0');
            return true;
        });
    }

    Path file(String scope) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(scope.getBytes(StandardCharsets.UTF_8));
            return root.resolve(HexFormat.of().formatHex(hash) + ".dat");
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String scope(String address, String player) {
        String host = address.strip().toLowerCase(Locale.ROOT), port = "25565";
        if (host.startsWith("[")) {
            int close = host.indexOf(']');
            if (close < 0) throw new IllegalArgumentException("Некорректный адрес сервера");
            if (host.length() > close + 1) {
                if (host.charAt(close + 1) != ':') throw new IllegalArgumentException("Некорректный адрес сервера");
                port = host.substring(close + 2);
            }
            host = host.substring(0, close + 1);
        } else if (host.indexOf(':') == host.lastIndexOf(':')) {
            int colon = host.indexOf(':');
            if (colon >= 0) { port = host.substring(colon + 1); host = host.substring(0, colon); }
            if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
            host = IDN.toASCII(host);
        } else host = "[" + host + "]";
        int number;
        try { number = Integer.parseInt(port); }
        catch (NumberFormatException e) { throw new IllegalArgumentException("Некорректный порт сервера"); }
        if (host.isBlank() || number < 1 || number > 65535) throw new IllegalArgumentException("Некорректный адрес сервера");
        return host + ":" + number + "\n" + player.toLowerCase(Locale.ROOT);
    }
}
