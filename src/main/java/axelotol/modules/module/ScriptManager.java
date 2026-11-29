package axelotol.modules.module;

import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.script.ScriptDocs;
import axelotol.modules.module.script.ScriptDts;
import axelotol.modules.module.script.ScriptEngine;
import axelotol.modules.module.script.ScriptLog;
import axelotol.modules.module.script.ScriptReload;
import axelotol.util.config.storage.AxelotolPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

public final class ScriptManager {

    private static final ScriptManager INSTANCE = new ScriptManager();

    private final List<ScriptModule> scripts = new ArrayList<>();

    private ScriptManager() {
    }

    public static ScriptManager getInstance() {
        return INSTANCE;
    }

    public List<ScriptModule> getScripts() {
        return scripts;
    }

    public ScriptModule find(String name) {
        if (name == null) {
            return null;
        }
        for (ScriptModule script : scripts) {
            if (script.getName().equalsIgnoreCase(name)
                    || script.getFileName().equalsIgnoreCase(name)
                    || stripExtension(script.getFileName()).equalsIgnoreCase(stripExtension(name))) {
                return script;
            }
        }
        return null;
    }

    public void loadScripts(ModuleRepository repository) {
        loadScripts(repository, null);
    }

    private void loadScripts(ModuleRepository repository, Map<String, Boolean> restoreStates) {
        if (repository == null) {
            ScriptLog.warn("Загрузка скриптов отложена: реестр модулей ещё не готов");
            return;
        }
        unloadAll(repository);
        prepareDirectories();

        List<Path> files = listScriptFiles(AxelotolPaths.scripts());
        for (Path file : files) {
            ScriptModule mod = registerScript(repository, file, true);
            boolean shouldEnable = mod != null && mod.isHealthy() && (
                    restoreStates != null
                            ? Boolean.TRUE.equals(restoreStates.get(mod.getFileName().toLowerCase(Locale.ROOT)))
                            : mod.isAutoEnable()
            );
            if (shouldEnable) {
                try {
                    mod.setState(true);
                } catch (Exception ignored) {
                }
            }
        }
        for (Path file : listScriptFiles(AxelotolPaths.scriptDisabled())) {
            registerScript(repository, file, false);
        }

        scripts.sort(Comparator.comparing(ScriptModule::getName, String.CASE_INSENSITIVE_ORDER));
        ScriptLog.info("Скрипты загружены: " + scripts.size() + " (активных "
                + scripts.stream().filter(ScriptModule::isScriptEnabled).count() + ")");
    }

    public void reloadScripts(ModuleRepository repository) {
        Map<String, Boolean> activeStates = new HashMap<>();
        for (ScriptModule script : scripts) {
            if (script.isScriptEnabled() && script.isState()) {
                activeStates.put(script.getFileName().toLowerCase(Locale.ROOT), true);
            }
        }
        loadScripts(repository, activeStates);
    }

    public boolean reloadScript(ModuleRepository repository, String nameOrFile) {
        if (repository == null || nameOrFile == null || nameOrFile.isBlank()) {
            return false;
        }
        ScriptModule existing = find(nameOrFile);
        if (existing == null) {
            Path candidate = AxelotolPaths.scripts().resolve(normalizeFileName(nameOrFile));
            if (Files.isRegularFile(candidate)) {
                registerScript(repository, candidate, true);
                scripts.sort(Comparator.comparing(ScriptModule::getName, String.CASE_INSENSITIVE_ORDER));
                return true;
            }
            return false;
        }
        boolean wasActive = existing.isState();
        Path file = existing.getFilePath();
        if (file == null || !Files.isRegularFile(file)) {
            reloadScripts(repository);
            return true;
        }
        try {
            String source = Files.readString(file, StandardCharsets.UTF_8);
            existing.unload();
            existing.compile(source);
            if (wasActive && existing.isScriptEnabled() && existing.isHealthy()) {
                existing.setState(true);
            }
            return true;
        } catch (Exception exception) {
            ScriptLog.error("Перезагрузка скрипта " + existing.getFileName() + " не удалась", exception);
            return false;
        }
    }

    public String evalExpression(String code) {
        return ScriptEngine.evalStandalone(code);
    }

    private void unloadAll(ModuleRepository repository) {
        for (ScriptModule script : new ArrayList<>(scripts)) {
            try {
                script.unload();
            } catch (Exception ignored) {
            }
            repository.unregisterModule(script);
        }
        scripts.clear();
    }

    private ScriptModule registerScript(ModuleRepository repository, Path file, boolean enabled) {
        try {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            String fileName = file.getFileName().toString();
            String baseName = stripExtension(fileName);
            ScriptModule module = new ScriptModule(baseName, fileName, file, "Скрипт " + baseName,
                    ModuleCategory.MISC, content);

            String unique = uniqueName(repository, module.getName(), baseName);
            if (!unique.equals(module.getName())) {
                ScriptLog.warn("Имя скрипта " + module.getName() + " уже занято, использую " + unique);
                module.setName(unique);
            }

            module.setScriptEnabled(enabled);
            scripts.add(module);
            if (enabled) {
                repository.registerModule(module, false);
            }
            if (module.getCompileError() != null) {
                ScriptLog.warn("Скрипт " + fileName + ": " + module.getCompileError());
            }
            return module;
        } catch (Exception exception) {
            ScriptLog.error("Скрипт " + file.getFileName() + " не загружен", exception);
            return null;
        }
    }

    private String uniqueName(ModuleRepository repository, String desired, String fallback) {
        String candidate = desired == null || desired.isBlank() ? fallback : desired;
        if (!isTaken(repository, candidate)) {
            return candidate;
        }
        if (!candidate.equalsIgnoreCase(fallback) && !isTaken(repository, fallback)) {
            return fallback;
        }
        for (int index = 2; index < 100; index++) {
            String numbered = candidate + " " + index;
            if (!isTaken(repository, numbered)) {
                return numbered;
            }
        }
        return candidate + " " + System.nanoTime();
    }

    private boolean isTaken(ModuleRepository repository, String name) {
        if (repository != null && repository.findByName(name) != null) {
            return true;
        }
        for (ScriptModule script : scripts) {
            if (script.getName().equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    private void prepareDirectories() {
        AxelotolPaths.ensureDirectory(AxelotolPaths.scripts());
        AxelotolPaths.ensureDirectory(AxelotolPaths.scriptDisabled());
        AxelotolPaths.ensureDirectory(AxelotolPaths.scriptStorage());
        ScriptDocs.ensure();
        ScriptReload.start();
        ScriptDts.write();
        migrateLegacyDisabled();
        seedStarterScript();
    }

    private void migrateLegacyDisabled() {
        try (Stream<Path> stream = Files.list(AxelotolPaths.scripts())) {
            List<Path> legacy = stream
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".js.disabled"))
                    .toList();
            for (Path path : legacy) {
                String name = path.getFileName().toString();
                String target = name.substring(0, name.length() - ".disabled".length());
                Path destination = AxelotolPaths.scriptDisabled().resolve(target);
                Files.move(path, destination, StandardCopyOption.REPLACE_EXISTING);
                ScriptLog.info("Скрипт перенесён в disabled/: " + target);
            }
        } catch (IOException ignored) {
        }
    }

    private void seedStarterScript() {
        try (Stream<Path> stream = Files.list(AxelotolPaths.scripts())) {
            boolean hasScripts = stream.anyMatch(path -> Files.isRegularFile(path)
                    && path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".js"));
            if (hasScripts) {
                return;
            }
        } catch (IOException ignored) {
            return;
        }
        Path source = AxelotolPaths.scriptExamples().resolve("01-hello.js");
        Path target = AxelotolPaths.scripts().resolve("hello.js");
        try {
            if (Files.isRegularFile(source) && !Files.exists(target)) {
                Files.copy(source, target);
                ScriptLog.info("Создан стартовый скрипт scripts/hello.js");
            }
        } catch (IOException exception) {
            ScriptLog.warn("Не удалось создать стартовый скрипт: " + exception.getMessage());
        }
    }

    public boolean enableFile(String name) {
        String fileName = normalizeFileName(name);
        Path source = AxelotolPaths.scriptDisabled().resolve(fileName);
        Path target = AxelotolPaths.scripts().resolve(fileName);
        return move(source, target);
    }

    public boolean disableFile(String name) {
        String fileName = normalizeFileName(name);
        Path source = AxelotolPaths.scripts().resolve(fileName);
        Path target = AxelotolPaths.scriptDisabled().resolve(fileName);
        return move(source, target);
    }

    public boolean deleteDisabledFile(String name) {
        String fileName = normalizeFileName(name);
        Path target = AxelotolPaths.scriptDisabled().resolve(fileName);
        try {
            return Files.deleteIfExists(target);
        } catch (IOException exception) {
            ScriptLog.error("Удаление скрипта не удалось", exception);
            return false;
        }
    }

    private boolean move(Path source, Path target) {
        if (!Files.isRegularFile(source)) {
            return false;
        }
        try {
            AxelotolPaths.ensureDirectory(target.getParent());
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException exception) {
            ScriptLog.error("Перемещение скрипта не удалось", exception);
            return false;
        }
    }

    public Path resolvePath(ScriptModule script) {
        if (script == null) return null;
        if (script.getFilePath() != null && Files.isRegularFile(script.getFilePath())) {
            return script.getFilePath();
        }
        String fileName = script.getFileName();
        if (fileName == null || fileName.isBlank()) fileName = normalizeFileName(script.getName());
        Path primary = (script.isScriptEnabled() ? AxelotolPaths.scripts() : AxelotolPaths.scriptDisabled()).resolve(fileName);
        if (Files.isRegularFile(primary)) return primary;
        Path fallback = (script.isScriptEnabled() ? AxelotolPaths.scriptDisabled() : AxelotolPaths.scripts()).resolve(fileName);
        return Files.isRegularFile(fallback) ? fallback : primary;
    }

    public boolean deleteScriptFile(ScriptModule script) {
        if (script == null) return false;
        Path target = resolvePath(script);
        if (target == null) return false;
        try {
            return Files.deleteIfExists(target);
        } catch (IOException exception) {
            ScriptLog.error("Удаление скрипта не удалось", exception);
            return false;
        }
    }

    public Path duplicateScript(ScriptModule script) {
        if (script == null) return null;
        Path source = resolvePath(script);
        if (source == null || !Files.isRegularFile(source)) return null;
        String base = stripExtension(source.getFileName().toString());
        Path dir = source.getParent();
        Path target = null;
        for (int i = 1; i < 100; i++) {
            String suffix = i == 1 ? "_copy.js" : "_copy" + i + ".js";
            Path candidate = dir.resolve(base + suffix);
            if (!Files.exists(candidate)) {
                target = candidate;
                break;
            }
        }
        if (target == null) return null;
        try {
            String text = Files.readString(source, StandardCharsets.UTF_8);
            String newBase = stripExtension(target.getFileName().toString());
            text = text.replaceFirst("name:\\s*\"[^\"]+\"", "name: \"" + newBase + "\"");
            Files.writeString(target, text, StandardCharsets.UTF_8);
            return target;
        } catch (IOException exception) {
            ScriptLog.error("Клонирование скрипта не удалось", exception);
            return null;
        }
    }

    public Path createFromTemplate(String name) {
        return createFromTemplate(name, "basic");
    }

    public Path createFromTemplate(String name, String preset) {
        String fileName = normalizeFileName(name);
        Path target = AxelotolPaths.scripts().resolve(fileName);
        if (Files.exists(target)) {
            return null;
        }
        String base = stripExtension(fileName);
        try {
            AxelotolPaths.ensureDirectory(AxelotolPaths.scripts());
            Files.writeString(target, templateFor(base, preset), StandardCharsets.UTF_8);
            return target;
        } catch (IOException exception) {
            ScriptLog.error("Не удалось создать скрипт", exception);
            return null;
        }
    }

    private static String templateFor(String name, String preset) {
        String mode = preset == null ? "basic" : preset.trim().toLowerCase(Locale.ROOT);
        return switch (mode) {
            case "hud" -> "var script = {\n"
                    + "    name: \"" + name + "\",\n"
                    + "    description: \"HUD-виджет\",\n"
                    + "    author: \"User\",\n"
                    + "    version: \"1.0\",\n"
                    + "    category: \"Render\",\n\n"
                    + "    settings: {\n"
                    + "        opacity: { type: \"int\", name: \"Прозрачность\", value: 225, min: 80, max: 255 }\n"
                    + "    },\n\n"
                    + "    onEnable: function () {\n"
                    + "        hud.widget(\"" + name + "\", 16, 16, 164, 42, function (w, ctx, alpha) {\n"
                    + "            var x = w.getX(), y = w.getY(), a = Math.min(alpha, cfg.opacity);\n"
                    + "            gfx.glass(x, y, w.getWidth(), w.getHeight(), 8, a);\n"
                    + "            gfx.bold(\"" + name + "\", x + 10, y + 8, 5.6, theme.text(a));\n"
                    + "            gfx.text(client.fps() + \" FPS · \" + me.speed().toFixed(1) + \" b/s\", x + 10, y + 23, 5.2, theme.textDim(a));\n"
                    + "        });\n"
                    + "    }\n"
                    + "};\n";
            case "esp3d", "3d" -> "var script = {\n"
                    + "    name: \"" + name + "\",\n"
                    + "    description: \"3D-подсветка целей\",\n"
                    + "    author: \"User\",\n"
                    + "    version: \"1.0\",\n"
                    + "    category: \"Render\",\n\n"
                    + "    settings: {\n"
                    + "        range: { type: \"slider\", name: \"Радиус\", value: 32.0, min: 8.0, max: 96.0 },\n"
                    + "        tint: { type: \"color\", name: \"Цвет\", value: \"#D4D4DC\" }\n"
                    + "    },\n\n"
                    + "    onRender3d: function () {\n"
                    + "        if (!me.present()) return;\n"
                    + "        var list = combat.enemies(cfg.range);\n"
                    + "        for (var i = 0; i < list.length; i++) {\n"
                    + "            r3d.entity(list[i], cfg.tint, 1.4, false);\n"
                    + "        }\n"
                    + "    }\n"
                    + "};\n";
            case "pvp", "combat" -> "var script = {\n"
                    + "    name: \"" + name + "\",\n"
                    + "    description: \"Боевой помощник\",\n"
                    + "    author: \"User\",\n"
                    + "    version: \"1.0\",\n"
                    + "    category: \"Combat\",\n\n"
                    + "    settings: {\n"
                    + "        minTotems: { type: \"int\", name: \"Порог тотемов\", value: 2, min: 1, max: 8 }\n"
                    + "    },\n\n"
                    + "    onTick: function () {\n"
                    + "        if (!me.present()) return;\n"
                    + "        if (me.totems() <= cfg.minTotems && tasks.cooldown(\"totem\", 5000)) {\n"
                    + "            sound.ping();\n"
                    + "            notify(\"Осталось тотемов: \" + me.totems());\n"
                    + "        }\n"
                    + "    }\n"
                    + "};\n";
            case "command", "cmd" -> "var script = {\n"
                    + "    name: \"" + name + "\",\n"
                    + "    description: \"Собственные чат-команды\",\n"
                    + "    author: \"User\",\n"
                    + "    version: \"1.0\",\n"
                    + "    category: \"Misc\",\n\n"
                    + "    commands: {\n"
                    + "        " + name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "") + ": {\n"
                    + "            description: \"Команда скрипта " + name + "\",\n"
                    + "            run: function (args, raw) {\n"
                    + "                chats.ok(\"" + name + ": \" + (raw || \"готово\"));\n"
                    + "            }\n"
                    + "        }\n"
                    + "    }\n"
                    + "};\n";
            case "shader" -> "var FRAG = [\n"
                    + "    \"#version 330 core\",\n"
                    + "    \"in vec2 vUv;\",\n"
                    + "    \"out vec4 fragColor;\",\n"
                    + "    \"uniform float uTime;\",\n"
                    + "    \"void main() {\",\n"
                    + "    \"    float w = 0.5 + 0.5 * sin(vUv.x * 5.0 - uTime * 2.0);\",\n"
                    + "    \"    fragColor = vec4(vec3(0.08 + w * 0.14), 0.85);\",\n"
                    + "    \"}\"\n"
                    + "].join(\"\\n\");\n\n"
                    + "var fx = null;\n\n"
                    + "var script = {\n"
                    + "    name: \"" + name + "\",\n"
                    + "    description: \"GLSL-шейдер\",\n"
                    + "    author: \"User\",\n"
                    + "    version: \"1.0\",\n"
                    + "    category: \"Render\",\n\n"
                    + "    onEnable: function () {\n"
                    + "        fx = shader.compile(FRAG, \"\");\n"
                    + "    },\n\n"
                    + "    onRender2d: function () {\n"
                    + "        if (fx && fx.ok()) shader.draw(fx, 16, 16, 160, 36, 8);\n"
                    + "    }\n"
                    + "};\n";
            default -> minimalTemplate(name);
        };
    }

    public List<String> disabledFiles() {
        return listScriptFiles(AxelotolPaths.scriptDisabled()).stream()
                .map(path -> path.getFileName().toString())
                .toList();
    }

    public List<String> enabledFiles() {
        return listScriptFiles(AxelotolPaths.scripts()).stream()
                .map(path -> path.getFileName().toString())
                .toList();
    }

    private static List<Path> listScriptFiles(Path directory) {
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.list(directory)) {
            return stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".js"))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString(), String.CASE_INSENSITIVE_ORDER))
                    .toList();
        } catch (IOException exception) {
            ScriptLog.error("Чтение каталога скриптов не удалось", exception);
            return List.of();
        }
    }

    private static String normalizeFileName(String name) {
        String value = AxelotolPaths.sanitizeFileName(name);
        return value.toLowerCase(Locale.ROOT).endsWith(".js") ? value : value + ".js";
    }

    private static String stripExtension(String fileName) {
        if (fileName == null) {
            return "";
        }
        String value = fileName;
        if (value.toLowerCase(Locale.ROOT).endsWith(".js.disabled")) {
            value = value.substring(0, value.length() - ".js.disabled".length());
        } else if (value.toLowerCase(Locale.ROOT).endsWith(".js")) {
            value = value.substring(0, value.length() - 3);
        }
        return value;
    }

    private static String minimalTemplate(String name) {
        return "var script = {\n"
                + "    name: \"" + name + "\",\n"
                + "    description: \"Новый скрипт\",\n"
                + "    author: \"User\",\n"
                + "    version: \"1.0\",\n"
                + "    category: \"Misc\",\n"
                + "    settings: {\n"
                + "        announce: { type: \"boolean\", name: \"Уведомлять\", value: true }\n"
                + "    },\n"
                + "    onEnable: function () {\n"
                + "        if (cfg.announce) chat(\"" + name + " включён\");\n"
                + "    },\n"
                + "    onDisable: function () {\n"
                + "    },\n"
                + "    onTick: function () {\n"
                + "    }\n"
                + "};\n";
    }
}
