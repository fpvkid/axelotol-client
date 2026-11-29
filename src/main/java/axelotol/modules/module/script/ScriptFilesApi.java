package axelotol.modules.module.script;

import axelotol.modules.module.ScriptModule;
import axelotol.util.config.storage.AxelotolPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

public final class ScriptFilesApi {
    private final ScriptModule owner;

    public ScriptFilesApi(ScriptModule owner) {
        this.owner = owner;
    }

    public String dir() {
        return AxelotolPaths.describe(root());
    }

    public String axelotolDir() {
        return AxelotolPaths.describe(AxelotolPaths.scripts());
    }

    public String path(String name) {
        Path file = resolveIn(root(), name);
        return file == null ? "" : AxelotolPaths.describe(file);
    }

    public boolean exists(String name) {
        Path file = resolveIn(root(), name);
        return file != null && Files.exists(file);
    }

    public boolean mkdir(String name) {
        Path dir = resolveIn(root(), name);
        if (dir == null) return false;
        try {
            Files.createDirectories(dir);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public String read(String name) {
        Path file = resolveIn(root(), name);
        if (file == null || !Files.isRegularFile(file)) return "";
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            return "";
        }
    }

    public List<String> lines(String name) {
        Path file = resolveIn(root(), name);
        if (file == null || !Files.isRegularFile(file)) return new ArrayList<>();
        try {
            return new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8));
        } catch (IOException exception) {
            return new ArrayList<>();
        }
    }

    public boolean write(String name, String text) {
        Path file = resolveIn(root(), name);
        if (file == null) return false;
        try {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            Files.writeString(file, text == null ? "" : text, StandardCharsets.UTF_8);
            return true;
        } catch (IOException exception) {
            return false;
        }
    }

    public boolean append(String name, String text) {
        Path file = resolveIn(root(), name);
        if (file == null) return false;
        try {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            Files.write(file, List.of(text == null ? "" : text), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            return true;
        } catch (IOException exception) {
            return false;
        }
    }

    public boolean copy(String src, String dst) {
        Path from = resolveIn(root(), src);
        Path to = resolveIn(root(), dst);
        if (from == null || to == null || !Files.isRegularFile(from)) return false;
        try {
            if (to.getParent() != null) Files.createDirectories(to.getParent());
            Files.copy(from, to, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public boolean move(String src, String dst) {
        Path from = resolveIn(root(), src);
        Path to = resolveIn(root(), dst);
        if (from == null || to == null || !Files.exists(from)) return false;
        try {
            if (to.getParent() != null) Files.createDirectories(to.getParent());
            Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public boolean delete(String name) {
        Path file = resolveIn(root(), name);
        if (file == null) return false;
        try {
            return Files.deleteIfExists(file);
        } catch (IOException exception) {
            return false;
        }
    }

    public long size(String name) {
        Path file = resolveIn(root(), name);
        if (file == null || !Files.isRegularFile(file)) return -1;
        try {
            return Files.size(file);
        } catch (IOException exception) {
            return -1;
        }
    }

    public long modified(String name) {
        Path file = resolveIn(root(), name);
        if (file == null || !Files.isRegularFile(file)) return 0;
        try {
            return Files.getLastModifiedTime(file).toMillis();
        } catch (IOException exception) {
            return 0;
        }
    }

    public List<String> list() {
        return list("");
    }

    public List<String> list(String subDir) {
        Path dir = subDir == null || subDir.isBlank() ? root() : resolveIn(root(), subDir);
        if (dir == null || !Files.isDirectory(dir)) return new ArrayList<>();
        List<String> names = new ArrayList<>();
        try (var stream = Files.list(dir)) {
            stream.forEach(entry -> {
                String n = entry.getFileName().toString();
                names.add(Files.isDirectory(entry) ? n + "/" : n);
            });
        } catch (IOException ignored) {
        }
        Collections.sort(names);
        return names;
    }

    public String readBase64(String name) {
        Path file = resolveIn(root(), name);
        if (file == null || !Files.isRegularFile(file)) return "";
        try {
            return Base64.getEncoder().encodeToString(Files.readAllBytes(file));
        } catch (IOException e) {
            return "";
        }
    }

    public boolean writeBase64(String name, String base64) {
        Path file = resolveIn(root(), name);
        if (file == null || base64 == null) return false;
        try {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            Files.write(file, Base64.getDecoder().decode(base64));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public String readScript(String relPath) {
        Path file = resolveIn(AxelotolPaths.scripts(), relPath);
        if (file == null || !Files.isRegularFile(file)) return "";
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    public boolean writeScript(String relPath, String text) {
        Path file = resolveIn(AxelotolPaths.scripts(), relPath);
        if (file == null) return false;
        try {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            Files.writeString(file, text == null ? "" : text, StandardCharsets.UTF_8);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public Object json(String name) {
        String raw = read(name);
        return raw.isBlank() ? null : owner.parseJson(raw);
    }

    public boolean saveJson(String name, Object value) {
        return write(name, owner.stringifyJson(value));
    }

    private static Path root() {
        return AxelotolPaths.scripts().resolve("data");
    }

    private static Path resolveIn(Path base, String raw) {
        if (raw == null || raw.isBlank()) return null;
        String clean = raw.trim().replace('\\', '/');
        while (clean.startsWith("/")) clean = clean.substring(1);
        if (clean.isEmpty()) return null;
        Path normBase = base.toAbsolutePath().normalize();
        Path target = normBase.resolve(clean).normalize();
        return target.startsWith(normBase) && !target.equals(normBase) ? target : null;
    }
}
