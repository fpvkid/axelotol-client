package axelotol.modules.module.script;

import axelotol.util.config.storage.AxelotolPaths;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class ScriptDocs {

    private static final String DOC_VERSION = "11";
    private static final String RESOURCE_BASE = "assets/axelotol/script_docs/";
    private static final String[] WEB_FILES = {
            "index.html",
            "style.css",
            "docs-data.js",
            "app.js",
            "assets/axelotol-icon-mark.png"
    };
    private static final String[] LEGACY_DOCS = {
            "README.md",
            "01-quick-start.md",
            "02-manifest-and-settings.md",
            "03-events.md",
            "04-api.md",
            "05-rendering-and-hud.md",
            "06-recipes.md",
            "07-advanced.md",
            "assets/logo.png",
            "assets/hero-bg.jpg",
            "assets/showcase-hud.jpg",
            "assets/showcase-render3d.jpg",
            "assets/hero-world.webp",
            "assets/hero-world-mobile.webp",
            "assets/footer-landscape.webp",
            "assets/scripts.webp",
            "assets/modules.webp",
            "assets/hud.webp",
            "assets/visuals.webp"
    };

    private ScriptDocs() {
    }

    public static Path entryFile() {
        return AxelotolPaths.scriptDocs().resolve("index.html");
    }

    public static void ensure() {
        Path docs = AxelotolPaths.scriptDocs();
        Path examples = AxelotolPaths.scriptExamples();
        if (!AxelotolPaths.ensureDirectory(docs) || !AxelotolPaths.ensureDirectory(examples)) {
            return;
        }
        Path marker = docs.resolve(".version");
        if (isCurrent(marker) && Files.isRegularFile(entryFile())) {
            return;
        }
        try {
            cleanupLegacy(docs);
            for (String rel : WEB_FILES) {
                copyResource(RESOURCE_BASE + rel, docs.resolve(rel));
            }
            write(examples.resolve("01-hello.js"), exampleHello());
            write(examples.resolve("02-telemetry-hud.js"), exampleTelemetryHud());
            write(examples.resolve("03-combat-card.js"), exampleCombatCard());
            write(examples.resolve("04-stealth-esp.js"), exampleStealthEsp());
            write(examples.resolve("05-waypoints-cmd.js"), exampleWaypoints());
            write(examples.resolve("06-totem-guard.js"), exampleTotemGuard());
            write(examples.resolve("07-chat-guard.js"), exampleChatGuard());
            write(examples.resolve("08-auto-profile.js"), exampleAutoProfile());
            write(examples.resolve("09-glsl-banner.js"), exampleShaderBanner());
            write(examples.resolve("10-full-template.js"), exampleFullTemplate());
            write(marker, DOC_VERSION);
        } catch (IOException exception) {
            ScriptLog.warn("Не удалось обновить документацию скриптов: " + exception.getMessage());
        }
    }

    private static boolean isCurrent(Path marker) {
        try {
            return Files.isRegularFile(marker)
                    && DOC_VERSION.equals(Files.readString(marker, StandardCharsets.UTF_8).trim());
        } catch (IOException ignored) {
            return false;
        }
    }

    private static void cleanupLegacy(Path docs) {
        for (String name : LEGACY_DOCS) {
            try {
                Files.deleteIfExists(docs.resolve(name));
            } catch (IOException ignored) {
            }
        }
    }

    private static void copyResource(String resourcePath, Path target) throws IOException {
        Path parent = target.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        try (InputStream stream = ScriptDocs.class.getClassLoader().getResourceAsStream(resourcePath)) {
            if (stream == null) {
                throw new IOException("Missing resource: " + resourcePath);
            }
            Files.copy(stream, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void write(Path path, String content) throws IOException {
        Files.writeString(path, content, StandardCharsets.UTF_8);
    }

    private static String exampleHello() {
        return """
var script = {
    name: "Hello",
    description: "Стартовый пример скрипта v2 с настройками и командой",
    author: "Axelotol",
    version: "2.0",
    category: "Misc",

    settings: {
        greeting: { type: "text", name: "Приветствие", value: "Axelotol Script v2 готов" }
    },

    commands: {
        hello: {
            description: "Вывести приветствие в чат",
            run: function (args, raw) {
                chat(raw ? "Привет, " + raw + "!" : cfg.greeting);
            }
        }
    },

    onEnable: function () {
        chat(cfg.greeting);
        notify("Hello включён");
    },

    onDisable: function () {
        chat("Hello выключен");
    }
};
""";
    }

    private static String exampleTelemetryHud() {
        return """
var script = {
    name: "TelemetryHUD",
    description: "Компактная стеклянная панель FPS, TPS и скорости",
    author: "Axelotol",
    version: "2.0",
    category: "Render",

    settings: {
        showGraph: { type: "boolean", name: "График скорости", value: true },
        opacity: { type: "int", name: "Прозрачность", value: 225, min: 80, max: 255 }
    },

    onEnable: function () {
        hud.widget("Telemetry", 16, 16, 176, 62, function (w, ctx, alpha) {
            var x = w.getX(), y = w.getY(), bw = w.getWidth(), bh = w.getHeight();
            var a = Math.min(alpha, cfg.opacity);
            gfx.glass(x, y, bw, bh, 9, a);
            gfx.hairline(x, y, bw, bh, 9, theme.line(a));
            gfx.bold("AXELOTOL", x + 10, y + 8, 5.5, theme.text(a));
            gfx.textRight(client.fps() + " FPS  ·  " + env.tps().toFixed(1) + " TPS", x + bw - 10, y + 8, 5.2, theme.textDim(a));
            gfx.text("Speed " + me.speed().toFixed(1) + " b/s", x + 10, y + 22, 5.4, theme.textDim(a));
            if (cfg.showGraph) {
                gfx.series("spd", me.speed());
                gfx.graph("spd", x + 10, y + 36, bw - 20, 18, color.themeAccent(a));
            }
        });
    }
};
""";
    }

    private static String exampleCombatCard() {
        return """
var script = {
    name: "CombatCard",
    description: "Карточка активной цели с индикатором крита",
    author: "Axelotol",
    version: "2.0",
    category: "Combat",

    settings: {
        offsetY: { type: "int", name: "Смещение Y", value: 52, min: 10, max: 180 }
    },

    onRender2d: function () {
        var target = combat.target();
        var fade = anim.fade("card", target !== null, 12);
        if (fade < 0.02) return;

        var a = Math.round(fade * 240);
        var w = 186, h = 50;
        var x = screen.centerX() - w / 2;
        var y = screen.centerY() + cfg.offsetY;

        gfx.card(x, y, w, h, 9, a);
        gfx.hairline(x, y, w, h, 9, color.opacity(color.hex("#C7C7CF"), fade * 0.45));

        var name = target ? combat.targetName() : "";
        var hp = anim.to("targetHp", target ? combat.targetHealth() : 0, 14);
        var dist = target ? combat.targetDistance().toFixed(1) + "m" : "";
        var crit = combat.canCrit() ? "CRIT" : "WAIT";

        gfx.bold(name, x + 10, y + 9, 6.0, theme.text(a));
        gfx.textRight(dist + "  " + crit, x + w - 10, y + 9.5, 5.2, combat.canCrit() ? theme.good(a) : theme.textDim(a));
        gfx.meter(x + 10, y + 30, w - 20, 6, math.clamp(hp / 20, 0, 1), color.hex("#C7C7CF"), a);
        gfx.text(hp.toFixed(1) + " HP", x + 10, y + 39, 4.8, theme.textDim(a));
    }
};
""";
    }

    private static String exampleStealthEsp() {
        return """
var script = {
    name: "StealthESP",
    description: "Монохромная 3D-подсветка врагов в радиусе",
    author: "Axelotol",
    version: "2.0",
    category: "Render",

    settings: {
        range: { type: "slider", name: "Радиус", value: 32.0, min: 8.0, max: 96.0 },
        ring: { type: "boolean", name: "Кольцо удара", value: true },
        tracers: { type: "boolean", name: "Линии к целям", value: false },
        boxColor: { type: "color", name: "Цвет линий", value: "#D4D4DC" }
    },

    onRender3d: function () {
        if (!me.present()) return;
        var list = combat.enemies(cfg.range);
        for (var i = 0; i < list.length; i++) {
            var e = list[i];
            var c = e === combat.target() ? color.hex("#FFFFFF") : cfg.boxColor;
            gfx.esp(e, c, 1.4, true, false);
            if (cfg.tracers) gfx.tracer(e, color.opacity(c, 0.55), 1.0);
        }
        if (cfg.ring) {
            var p = me.pos();
            gfx.circle3(p.x, p.y + 0.04, p.z, combat.reach(), 48, color.opacity(cfg.boxColor, 0.5));
        }
    }
};
""";
    }

    private static String exampleWaypoints() {
        return """
var points = [];

var script = {
    name: "Waypoints",
    description: "Личные 3D-метки через команды .wpadd и .wplist",
    author: "Axelotol",
    version: "2.0",
    category: "Misc",

    commands: {
        wpadd: {
            description: "Добавить точку на текущей позиции",
            run: function (args) {
                var label = args.length > 0 ? args[0] : "Point-" + (points.length + 1);
                points.push({ name: label, x: Math.floor(me.x()), y: Math.floor(me.y()), z: Math.floor(me.z()) });
                files.saveJson("points.json", points);
                chat("Точка сохранена: " + label);
            }
        },
        wplist: function () {
            chat("Всего точек: " + points.length);
            for (var i = 0; i < points.length; i++) {
                var p = points[i];
                chat(" - " + p.name + " (" + p.x + ", " + p.y + ", " + p.z + ")");
            }
        }
    },

    onEnable: function () {
        var saved = files.json("points.json");
        if (saved && saved.length) points = saved;
    },

    onRender3d: function () {
        for (var i = 0; i < points.length; i++) {
            var p = points[i];
            gfx.text3(p.name, p.x + 0.5, p.y + 1.8, p.z + 0.5, 1.0, color.hex("#E8E8ED"));
            gfx.circle3(p.x + 0.5, p.y + 0.05, p.z + 0.5, 0.8, 24, color.hex("#9999A3"));
        }
    }
};
""";
    }

    private static String exampleTotemGuard() {
        return """
var lastAlert = 0;

var script = {
    name: "TotemGuard",
    description: "Сигнализирует, когда заканчиваются тотемы",
    author: "Axelotol",
    version: "2.0",
    category: "Player",

    settings: {
        minTotems: { type: "int", name: "Минимум тотемов", value: 2, min: 1, max: 8 },
        cooldownSec: { type: "int", name: "Пауза (сек)", value: 6, min: 2, max: 30 }
    },

    onTick: function () {
        if (!me.present()) return;
        var count = me.totems();
        var now = util.now();
        if (count <= cfg.minTotems && now - lastAlert > cfg.cooldownSec * 1000) {
            lastAlert = now;
            sound.ping();
            notify("Осталось тотемов: " + count);
        }
    }
};
""";
    }

    private static String exampleChatGuard() {
        return """
var hidden = 0;

var script = {
    name: "ChatGuard",
    description: "Фильтрация спама по ключевым словам",
    author: "Axelotol",
    version: "2.0",
    category: "Misc",

    settings: {
        words: { type: "text", name: "Слова (через ,)", value: "продам,куплю,казино,реклама" },
        showCount: { type: "boolean", name: "Показывать счётчик", value: false }
    },

    onEnable: function () {
        hidden = storage.getInt("hidden", 0);
    },

    onChatReceive: function (event) {
        var msg = util.strip(String(event.getMessage())).toLowerCase();
        var list = cfg.words.split(",");
        for (var i = 0; i < list.length; i++) {
            var w = list[i].trim().toLowerCase();
            if (w.length > 0 && msg.indexOf(w) >= 0) {
                event.cancel();
                hidden = storage.inc("hidden", 1);
                return;
            }
        }
    },

    onRender2d: function () {
        if (!cfg.showCount) return;
        gfx.text("Скрыто спама: " + hidden, 12, screen.height() - 28, 5.2, theme.textDim(200));
    }
};
""";
    }

    private static String exampleAutoProfile() {
        return """
var applied = "";

var script = {
    name: "AutoServerProfile",
    description: "Автоматически загружает конфиг под сервер",
    author: "Axelotol",
    version: "2.0",
    category: "Misc",

    settings: {
        serverMask: { type: "text", name: "Часть адреса", value: "funtime" },
        profile: { type: "text", name: "Имя профиля", value: "pvp" }
    },

    onWorldLoad: function () {
        var addr = env.server().toLowerCase();
        var mask = cfg.serverMask.toLowerCase();
        if (!mask || addr.indexOf(mask) < 0 || applied === cfg.profile) return;
        applied = cfg.profile;
        seq.create().delay(1200).then(function () {
            if (config.loadProfile(cfg.profile)) {
                notify("Профиль " + cfg.profile + " загружен");
            }
        }).run();
    },

    onGameLeft: function () {
        applied = "";
    }
};
""";
    }

    private static String exampleShaderBanner() {
        return """
var FRAG = [
    "#version 330 core",
    "in vec2 vUv;",
    "out vec4 fragColor;",
    "uniform float uTime;",
    "uniform float uSpeed;",
    "void main() {",
    "    float wave = 0.5 + 0.5 * sin(vUv.x * 5.0 - uTime * uSpeed + vUv.y * 2.0);",
    "    vec3 dark = vec3(0.075, 0.075, 0.086);",
    "    vec3 silver = vec3(0.24, 0.24, 0.27);",
    "    vec3 col = mix(dark, silver, pow(wave, 3.0) * 0.65);",
    "    fragColor = vec4(col, 0.88);",
    "}"
].join("\\n");

var prog = null;

var script = {
    name: "SilverShaderBanner",
    description: "Анимированный монохромный GLSL-баннер",
    author: "Axelotol",
    version: "2.0",
    category: "Render",

    settings: {
        speed: { type: "slider", name: "Скорость", value: 1.8, min: 0.2, max: 6.0 }
    },

    onEnable: function () {
        prog = shader.compile(FRAG, "");
    },

    onRender2d: function () {
        if (!prog || !prog.ok()) return;
        shader.uniform(prog, "uSpeed", cfg.speed);
        shader.draw(prog, 16, 92, 180, 34, 8);
        gfx.bold("axelotol", 28, 104, 6.0, color.hex("#E8E8ED"));
    }
};
""";
    }

    private static String exampleFullTemplate() {
        return """
var script = {
    name: "Template",
    description: "Шаблон скрипта Axelotol v2",
    author: "User",
    version: "1.0",
    category: "Misc",

    settings: {
        enabledLog: { type: "boolean", name: "Писать в чат", value: true },
        range: { type: "slider", name: "Радиус", value: 16.0, min: 2.0, max: 64.0 },
        accent: { type: "color", name: "Цвет", value: "#C7C7CF" }
    },

    onEnable: function () {
        if (cfg.enabledLog) chat(module.getName() + " включён");
    },

    onDisable: function () {
        storage.save();
    },

    onTick: function () {
        if (!me.present()) return;
    },

    onRender2d: function () {
        if (!me.present()) return;
    }
};
""";
    }
}
