package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import axelotol.modules.module.ScriptModule;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.Setting;
import axelotol.modules.module.setting.implement.BindSetting;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ButtonSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.GroupSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.modules.module.setting.implement.TextSetting;
import axelotol.util.config.storage.AxelotolPaths;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.NativeArray;
import org.mozilla.javascript.NativeJavaClass;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.Undefined;
import org.mozilla.javascript.WrapFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class ScriptEngine {
    public interface ErrorSink {
        void onError(String stage, Exception exception);
    }

    private static final Function[] EMPTY_HANDLERS = new Function[0];
    private static final WrapFactory WRAP_FACTORY = new ScriptWrapFactory();

    private static final class ScriptWrapFactory extends WrapFactory {
        ScriptWrapFactory() {
            setJavaPrimitiveWrap(false);
        }

        @Override
        public Object wrap(Context cx, Scriptable scope, Object obj, Class<?> staticType) {
            return wrapValue(cx, scope, obj, staticType, 0);
        }

        private Object wrapValue(Context cx, Scriptable scope, Object obj, Class<?> staticType, int depth) {
            if (obj == null || obj == Undefined.instance || obj instanceof Scriptable) {
                return obj;
            }
            if (depth < 8 && isJdkCollection(obj)) {
                if (obj instanceof List<?> list) {
                    Object[] arr = new Object[list.size()];
                    for (int i = 0; i < arr.length; i++) {
                        arr[i] = wrapValue(cx, scope, list.get(i), null, depth + 1);
                    }
                    return cx.newArray(scope, arr);
                }
                if (obj instanceof Map<?, ?> map) {
                    Scriptable jsObj = cx.newObject(scope);
                    for (Map.Entry<?, ?> entry : map.entrySet()) {
                        if (entry.getKey() == null) continue;
                        Object val = wrapValue(cx, scope, entry.getValue(), null, depth + 1);
                        ScriptableObject.putProperty(jsObj, String.valueOf(entry.getKey()), val);
                    }
                    return jsObj;
                }
            }
            return super.wrap(cx, scope, obj, staticType);
        }

        private static boolean isJdkCollection(Object obj) {
            String name = obj.getClass().getName();
            return name.startsWith("java.util.");
        }
    }

    private static Context enterContext() {
        Context ctx = Context.enter();
        ctx.setOptimizationLevel(-1);
        ctx.setLanguageVersion(Context.VERSION_ES6);
        ctx.setWrapFactory(WRAP_FACTORY);
        return ctx;
    }

    private static final ScriptClientApi CLIENT_API = new ScriptClientApi();
    private static final ScriptUtilApi UTIL_API = new ScriptUtilApi();
    private static final ScriptKeysApi KEYS_API = new ScriptKeysApi();
    private static final ScriptPacketApi PACKET_API = new ScriptPacketApi();
    private static final ScriptInventoryApi INVENTORY_API = new ScriptInventoryApi();
    private static final ScriptRotationApi ROTATION_API = new ScriptRotationApi();
    private static final ScriptMoveApi MOVE_API = new ScriptMoveApi();
    private static final ScriptMathApi MATH_API = new ScriptMathApi();
    private static final ScriptBlockApi BLOCK_API = new ScriptBlockApi();
    private static final ScriptEntityApi ENTITY_API = new ScriptEntityApi();
    private static final ScriptEnvApi ENV_API = new ScriptEnvApi();
    private static final ScriptScreenApi SCREEN_API = new ScriptScreenApi();
    private static final ScriptSoundApi SOUND_API = new ScriptSoundApi();
    private static final ScriptInteractApi INTERACT_API = new ScriptInteractApi();
    private static final ScriptConfigApi CONFIG_API = new ScriptConfigApi();
    private static final ScriptThemeApi THEME_API = new ScriptThemeApi();
    private static final ScriptPlayerApi PLAYER_API = new ScriptPlayerApi();
    private static final ScriptCombatApi COMBAT_API = new ScriptCombatApi();
    private static final ScriptColorApi COLOR_API = new ScriptColorApi();
    private static final ScriptWorldApi WORLD_API = new ScriptWorldApi();
    private static final ScriptChatApi CHAT_API = new ScriptChatApi();
    private static final ScriptRender3dApi RENDER3D_API = new ScriptRender3dApi();
    private static final ScriptWayApi WAY_API = new ScriptWayApi();
    private static final ScriptContainerApi CONTAINER_API = new ScriptContainerApi();
    private static final ScriptPredictApi PREDICT_API = new ScriptPredictApi();
    private static final ScriptScoreboardApi SCOREBOARD_API = new ScriptScoreboardApi();
    private static final ScriptAlertsApi ALERTS_API = new ScriptAlertsApi();
    private static final ScriptEngineApi ENGINE_API = new ScriptEngineApi();

    private static final String PRELUDE = """
            function print(text) { module.printLog(text); }
            function chat(text) { module.chatMessage(text); }
            function cmd(text) { module.cmd(text); }
            function say(text) { client.say(text); }
            function notify(text) { client.notify(text); }
            function on(name, fn) { return module.on(name, fn); }
            function once(name, fn) { return module.once(name, fn); }
            function off(name, fn) { return fn ? module.off(name, fn) : module.off(name); }
            function setTimeout(fn, ms) { return module.after(ms, fn); }
            function setInterval(fn, ms) { return module.every(ms, fn); }
            function setImmediate(fn) { return module.after(0, fn); }
            function clearTimeout(id) { return module.clearTimer(id); }
            function clearInterval(id) { return module.clearTimer(id); }
            function clearAllTimers() { module.clearAllTimers(); }
            function require(path) { return module.require(path); }
            var Java = {
                type: function(name) { return module.javaType(String(name)); },
                from: function(col) {
                    if (!col) return [];
                    if (Array.isArray(col)) return col.slice();
                    var out = [];
                    if (typeof col.size === 'function' && typeof col.get === 'function') {
                        for (var i = 0; i < col.size(); i++) out.push(col.get(i));
                        return out;
                    }
                    if (typeof col.iterator === 'function') {
                        var it = col.iterator();
                        while (it.hasNext()) out.push(it.next());
                        return out;
                    }
                    return out;
                }
            };
            var console = (function() {
                var marks = {};
                function fmt(args) {
                    var out = [];
                    for (var i = 0; i < args.length; i++) {
                        var v = args[i];
                        if (v === null) out.push('null');
                        else if (v === undefined) out.push('undefined');
                        else if (typeof v === 'object') {
                            try { out.push(JSON.stringify(v)); } catch (e) { out.push(String(v)); }
                        } else out.push(String(v));
                    }
                    return out.join(' ');
                }
                return {
                    log: function() { module.consoleLog('info', fmt(arguments)); },
                    info: function() { module.consoleLog('info', fmt(arguments)); },
                    warn: function() { module.consoleLog('warn', fmt(arguments)); },
                    error: function() { module.consoleLog('error', fmt(arguments)); },
                    table: function(obj) {
                        if (!obj || typeof obj !== 'object') { module.consoleLog('info', String(obj)); return; }
                        var keys = Object.keys(obj);
                        for (var i = 0; i < keys.length; i++) {
                            var k = keys[i];
                            module.consoleLog('info', k + ' = ' + fmt([obj[k]]));
                        }
                    },
                    time: function(label) { marks[String(label || 'default')] = Date.now(); },
                    timeEnd: function(label) {
                        var k = String(label || 'default');
                        var dt = marks[k] ? (Date.now() - marks[k]) : 0;
                        delete marks[k];
                        module.consoleLog('info', k + ': ' + dt + 'ms');
                        return dt;
                    },
                    clear: function() { debug.clear(); }
                };
            })();
            Object.defineProperty(this, 'player', { get: function() { return mc ? mc.player : null; } });
            Object.defineProperty(this, 'world', { get: function() { return mc ? mc.world : null; } });
            """;

    private static final String EVAL_PRELUDE = """
            function chat(text) { axelotol.cmd.Chat.info(String(text)); }
            function print(text) { axelotol.modules.module.script.ScriptConsole.info(String(text)); }
            function cmd(text) { client.command(String(text)); }
            function say(text) { client.say(String(text)); }
            function notify(text) { client.notify(String(text)); }
            var _root = this;
            var Java = {
                type: function(name) { return axelotol.modules.module.script.ScriptEngine.javaTypeStatic(_root, String(name)); }
            };
            var console = {
                log: function(v) { print(v); },
                info: function(v) { print(v); },
                warn: function(v) { print('[WARN] ' + v); },
                error: function(v) { axelotol.modules.module.script.ScriptConsole.error(String(v)); }
            };
            Object.defineProperty(this, 'player', { get: function() { return mc ? mc.player : null; } });
            Object.defineProperty(this, 'world', { get: function() { return mc ? mc.world : null; } });
            """;

    private final ScriptModule owner;
    private final ErrorSink errors;
    private final Map<ScriptEvent, List<Function>> handlers = new EnumMap<>(ScriptEvent.class);
    private final Map<ScriptEvent, Function[]> snapshots = new EnumMap<>(ScriptEvent.class);
    private final Set<Function> oneShot = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Map<Path, Object> requireCache = new HashMap<>();

    private Scriptable scope;
    private ScriptHudApi hudApi;
    private ScriptShaderApi shaderApi;
    private ScriptAnimApi animApi;
    private ScriptCommandsApi commandsApi;
    private ScriptTaskApi taskApi;
    private ScriptMacroApi macroApi;
    private int lastErrorLine = -1;
    private Function onLoad;
    private Function onUnload;
    private Function onEnable;
    private Function onDisable;
    private Path basePath;

    public ScriptEngine(ScriptModule owner, ErrorSink errors) {
        this.owner = owner;
        this.errors = errors;
    }

    public Scriptable scope() {
        return scope;
    }

    public Function onLoad() {
        return onLoad;
    }

    public Function onUnload() {
        return onUnload;
    }

    public Function onEnable() {
        return onEnable;
    }

    public Function onDisable() {
        return onDisable;
    }

    public int handlerCount() {
        int total = 0;
        for (List<Function> list : handlers.values()) total += list.size();
        return total;
    }

    public List<String> boundEvents() {
        List<String> names = new ArrayList<>();
        for (Map.Entry<ScriptEvent, List<Function>> entry : handlers.entrySet()) {
            if (!entry.getValue().isEmpty()) names.add(entry.getKey().key());
        }
        return names;
    }

    public int lastErrorLine() {
        return lastErrorLine;
    }

    public String compile(String source, String fileName, Path filePath, Manifest manifest) {
        releaseRuntimeResources(false);
        handlers.clear();
        snapshots.clear();
        oneShot.clear();
        requireCache.clear();
        lastErrorLine = -1;
        onLoad = null;
        onUnload = null;
        onEnable = null;
        onDisable = null;
        basePath = filePath != null ? filePath.getParent() : AxelotolPaths.scripts();
        Context ctx = enterContext();
        try {
            scope = ctx.initStandardObjects();
            installBindings(ctx);
            ctx.evaluateString(scope, source, fileName, 1, null);
            String manifestError = readManifest(ctx, manifest);
            if (manifestError != null) return manifestError;
            if (onLoad != null) {
                onLoad.call(ctx, scope, scope, new Object[0]);
            }
            return null;
        } catch (Exception exception) {
            if (exception instanceof org.mozilla.javascript.RhinoException re && re.lineNumber() > 0) {
                lastErrorLine = re.lineNumber();
            }
            errors.onError("compile", exception);
            return describe(exception);
        } finally {
            Context.exit();
        }
    }

    private String readManifest(Context ctx, Manifest manifest) {
        Object raw = scope.get("script", scope);
        if (!(raw instanceof Scriptable script)) {
            return "Не найден глобальный объект script";
        }
        manifest.name = string(script, "name");
        manifest.description = string(script, "description");
        manifest.author = string(script, "author");
        manifest.version = string(script, "version");
        Object rawMaxErr = script.get("maxErrors", script);
        if (rawMaxErr instanceof Number n) manifest.maxErrors = Math.max(0, n.intValue());
        Object rawAuto = script.get("autoEnable", script);
        if (rawAuto instanceof Boolean b) manifest.autoEnable = b;
        Object rawBind = script.get("bind", script);
        if (rawBind == Scriptable.NOT_FOUND) rawBind = script.get("key", script);
        if (rawBind instanceof Number n) manifest.defaultKey = n.intValue();
        else if (rawBind instanceof String s && !s.isBlank()) {
            int code = KEYS_API.code(s);
            if (code >= 0) manifest.defaultKey = code;
        }
        String category = string(script, "category");
        if (category != null) {
            try {
                manifest.category = ModuleCategory.valueOf(category.toUpperCase(Locale.ROOT));
            } catch (Exception ignored) {
                manifest.unknownCategory = category;
            }
        }
        if (script.get("onLoad", script) instanceof Function fn) onLoad = fn;
        if (script.get("onUnload", script) instanceof Function fn) onUnload = fn;
        if (script.get("onEnable", script) instanceof Function fn) onEnable = fn;
        if (script.get("onDisable", script) instanceof Function fn) onDisable = fn;
        for (ScriptEvent event : ScriptEvent.values()) {
            if (script.get(event.callbackName(), script) instanceof Function fn) bind(event, fn);
        }
        Object rawSettings = script.get("settings", script);
        if (rawSettings instanceof Scriptable settingsObj) {
            installDeclarativeSettings(ctx, script, settingsObj);
        }
        Object rawCommands = script.get("commands", script);
        if (rawCommands instanceof Scriptable commandsObj) {
            installDeclarativeCommands(commandsObj);
        }
        return null;
    }

    private void installDeclarativeSettings(Context ctx, Scriptable script, Scriptable settingsObj) {
        Scriptable cfgObj = ctx.newObject(scope);
        Object[] keys = ScriptableObject.getPropertyIds(settingsObj);
        for (Object rawKey : keys) {
            if (rawKey == null) continue;
            String key = rawKey.toString();
            Object entry = settingsObj.get(key, settingsObj);
            Setting created = buildSetting(key, entry);
            if (created == null) continue;
            bindSettingGetter(ctx, cfgObj, key, created);
        }
        ScriptableObject.putProperty(scope, "cfg", cfgObj);
        ScriptableObject.putProperty(script, "cfg", cfgObj);
    }

    private Setting buildSetting(String key, Object raw) {
        if (raw instanceof Boolean b) return owner.addBoolean(key, b);
        if (raw instanceof Number n) return owner.addSlider(key, n.doubleValue(), 0.0, Math.max(10.0, n.doubleValue() * 2.0));
        if (raw instanceof String s) return owner.addText(key, s);
        if (!(raw instanceof Scriptable spec)) return null;
        String type = string(spec, "type");
        if (type == null) type = inferType(spec);
        String label = string(spec, "name");
        if (label == null) label = key;
        return switch (type.toLowerCase(Locale.ROOT)) {
            case "bool", "boolean", "toggle" -> owner.addBoolean(label, boolVal(spec, "value", false));
            case "int", "integer", "intslider" -> owner.addIntSlider(label,
                    numVal(spec, "value", 0), numVal(spec, "min", 0), numVal(spec, "max", 100));
            case "slider", "number", "float", "double" -> owner.addSlider(label,
                    numVal(spec, "value", 0), numVal(spec, "min", 0), numVal(spec, "max", 10));
            case "select", "mode", "enum" -> {
                NativeArray opts = arrayVal(spec, "options");
                String def = string(spec, "value");
                if (def == null && opts != null && opts.getLength() > 0) def = String.valueOf(opts.get(0));
                yield owner.addSelect(label, def == null ? "" : def, opts);
            }
            case "multi", "multiselect" -> {
                MultiSelectSetting ms = owner.addMultiSelect(label, arrayVal(spec, "options"));
                NativeArray sel = arrayVal(spec, "selected");
                if (sel != null) {
                    String[] picked = new String[(int) sel.getLength()];
                    for (int i = 0; i < picked.length; i++) picked[i] = String.valueOf(sel.get(i));
                    ms.selected(picked);
                }
                yield ms;
            }
            case "text", "string" -> owner.addText(label, nonNullString(spec, "value", ""));
            case "color" -> owner.addColor(label, colorVal(spec, "value", 0xFFFFFFFF));
            case "bind", "key" -> owner.addBind(label, numVal(spec, "value", -1));
            case "button", "action" -> {
                String btn = string(spec, "label");
                Function action = spec.get("onClick", spec) instanceof Function f ? f
                        : (spec.get("action", spec) instanceof Function f2 ? f2 : null);
                yield owner.addButton(label, btn == null ? label : btn, action);
            }
            case "group" -> owner.addGroup(label, boolVal(spec, "value", true));
            default -> null;
        };
    }

    private void bindSettingGetter(Context ctx, Scriptable cfgObj, String key, Setting setting) {
        String prop = "_s_" + key;
        ScriptableObject.putProperty(cfgObj, prop, Context.javaToJS(setting, scope));
        String expr;
        if (setting instanceof BooleanSetting) {
            expr = "Object.defineProperty(cfgObj, " + jsQuote(key) + ", { enumerable: true, get: function(){ return cfgObj[" + jsQuote(prop) + "].isValue(); }, set: function(v){ cfgObj[" + jsQuote(prop) + "].setValue(Boolean(v)); } });";
        } else if (setting instanceof SliderSettings) {
            expr = "Object.defineProperty(cfgObj, " + jsQuote(key) + ", { enumerable: true, get: function(){ return cfgObj[" + jsQuote(prop) + "].getValue(); }, set: function(v){ cfgObj[" + jsQuote(prop) + "].setValue(Number(v)); } });";
        } else if (setting instanceof SelectSetting) {
            expr = "Object.defineProperty(cfgObj, " + jsQuote(key) + ", { enumerable: true, get: function(){ return cfgObj[" + jsQuote(prop) + "].getSelected(); }, set: function(v){ cfgObj[" + jsQuote(prop) + "].setSelected(String(v)); } });";
        } else if (setting instanceof TextSetting) {
            expr = "Object.defineProperty(cfgObj, " + jsQuote(key) + ", { enumerable: true, get: function(){ return cfgObj[" + jsQuote(prop) + "].getText(); }, set: function(v){ cfgObj[" + jsQuote(prop) + "].setText(String(v)); } });";
        } else if (setting instanceof ColorSetting) {
            expr = "Object.defineProperty(cfgObj, " + jsQuote(key) + ", { enumerable: true, get: function(){ return cfgObj[" + jsQuote(prop) + "].getColor(); }, set: function(v){ cfgObj[" + jsQuote(prop) + "].value(typeof v === 'string' ? color.hex(v) : Number(v)); } });";
        } else if (setting instanceof BindSetting) {
            expr = "Object.defineProperty(cfgObj, " + jsQuote(key) + ", { enumerable: true, get: function(){ return cfgObj[" + jsQuote(prop) + "].getKey(); }, set: function(v){ cfgObj[" + jsQuote(prop) + "].setKey(Number(v)); } });";
        } else if (setting instanceof GroupSetting) {
            expr = "Object.defineProperty(cfgObj, " + jsQuote(key) + ", { enumerable: true, get: function(){ return cfgObj[" + jsQuote(prop) + "].isValue(); }, set: function(v){ cfgObj[" + jsQuote(prop) + "].setValue(Boolean(v)); } });";
        } else if (setting instanceof MultiSelectSetting) {
            expr = "Object.defineProperty(cfgObj, " + jsQuote(key) + ", { enumerable: true, get: function(){ return cfgObj[" + jsQuote(prop) + "]; } });";
        } else if (setting instanceof ButtonSetting) {
            expr = "Object.defineProperty(cfgObj, " + jsQuote(key) + ", { enumerable: true, get: function(){ return cfgObj[" + jsQuote(prop) + "]; } });";
        } else {
            return;
        }
        Scriptable tmp = ctx.newObject(scope);
        tmp.setParentScope(scope);
        ScriptableObject.putProperty(tmp, "cfgObj", cfgObj);
        ctx.evaluateString(tmp, expr, "axelotol-cfg", 1, null);
    }

    private void installDeclarativeCommands(Scriptable commandsObj) {
        for (Object rawKey : ScriptableObject.getPropertyIds(commandsObj)) {
            if (rawKey == null) continue;
            String name = rawKey.toString();
            Object entry = commandsObj.get(name, commandsObj);
            if (entry instanceof Function fn) {
                ScriptCommandRegistry.register(owner, name, "", fn);
            } else if (entry instanceof Scriptable spec) {
                Function fn = spec.get("run", spec) instanceof Function f ? f
                        : (spec.get("execute", spec) instanceof Function f2 ? f2 : null);
                if (fn != null) {
                    ScriptCommandRegistry.register(owner, name, nonNullString(spec, "description", ""), fn);
                }
            }
        }
    }

    private static String inferType(Scriptable spec) {
        if (spec.get("options", spec) instanceof NativeArray) {
            return spec.get("selected", spec) instanceof NativeArray ? "multi" : "select";
        }
        if (spec.get("onClick", spec) instanceof Function || spec.get("action", spec) instanceof Function) return "button";
        if (spec.get("min", spec) instanceof Number || spec.get("max", spec) instanceof Number) return "slider";
        Object v = spec.get("value", spec);
        if (v instanceof Boolean) return "boolean";
        if (v instanceof Number) return "slider";
        if (v instanceof String) return "text";
        return "boolean";
    }

    private static boolean boolVal(Scriptable obj, String key, boolean def) {
        Object v = obj.get(key, obj);
        return v instanceof Boolean b ? b : def;
    }

    private static double numVal(Scriptable obj, String key, double def) {
        Object v = obj.get(key, obj);
        return v instanceof Number n ? n.doubleValue() : def;
    }

    private static double colorVal(Scriptable obj, String key, int def) {
        Object v = obj.get(key, obj);
        if (v instanceof Number n) return n.doubleValue();
        if (v instanceof String s) return COLOR_API.hex(s);
        return def;
    }

    private static NativeArray arrayVal(Scriptable obj, String key) {
        Object v = obj.get(key, obj);
        return v instanceof NativeArray arr ? arr : null;
    }

    private static String nonNullString(Scriptable obj, String key, String def) {
        String s = string(obj, key);
        return s == null ? def : s;
    }

    private static String jsQuote(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    public static final class Manifest {
        public String name;
        public String description;
        public String author;
        public String version;
        public ModuleCategory category;
        public String unknownCategory;
        public Integer maxErrors;
        public Boolean autoEnable;
        public Integer defaultKey;
    }

    public Object javaType(String className) {
        return javaTypeStatic(scope, className);
    }

    public static Object javaTypeStatic(Scriptable scope, String className) {
        if (scope == null || className == null || className.isBlank()) return null;
        try {
            return new NativeJavaClass(scope, Class.forName(className.trim()));
        } catch (ClassNotFoundException e) {
            return null;
        }
    }

    private static String string(Scriptable object, String key) {
        Object value = object.get(key, object);
        if (value == null || value == Scriptable.NOT_FOUND || value == Undefined.instance) {
            return null;
        }
        String text = value.toString().trim();
        return text.isEmpty() ? null : text;
    }

    private void installBindings(Context ctx) {
        hudApi = new ScriptHudApi(owner);
        shaderApi = new ScriptShaderApi();
        animApi = new ScriptAnimApi();
        commandsApi = new ScriptCommandsApi(owner);
        taskApi = new ScriptTaskApi(owner);
        macroApi = new ScriptMacroApi(owner);

        put("mc", Context.javaToJS(MinecraftClient.getInstance(), scope));
        put("module", Context.javaToJS(owner, scope));
        put("client", Context.javaToJS(CLIENT_API, scope));
        put("util", Context.javaToJS(UTIL_API, scope));
        put("keys", Context.javaToJS(KEYS_API, scope));
        put("storage", Context.javaToJS(owner.storage(), scope));
        put("events", Context.javaToJS(owner, scope));
        put("shader", Context.javaToJS(shaderApi, scope));
        put("packets", Context.javaToJS(PACKET_API, scope));
        put("inv", Context.javaToJS(INVENTORY_API, scope));
        put("rotation", Context.javaToJS(ROTATION_API, scope));
        put("hud", Context.javaToJS(hudApi, scope));
        put("http", Context.javaToJS(new ScriptHttpApi(owner), scope));
        put("move", Context.javaToJS(MOVE_API, scope));
        put("math", Context.javaToJS(MATH_API, scope));
        put("gfx", Context.javaToJS(new ScriptGfxApi(), scope));
        put("block", Context.javaToJS(BLOCK_API, scope));
        put("entity", Context.javaToJS(ENTITY_API, scope));
        put("env", Context.javaToJS(ENV_API, scope));
        put("screen", Context.javaToJS(SCREEN_API, scope));
        put("sound", Context.javaToJS(SOUND_API, scope));
        put("interact", Context.javaToJS(INTERACT_API, scope));
        put("files", Context.javaToJS(new ScriptFilesApi(owner), scope));
        put("config", Context.javaToJS(CONFIG_API, scope));
        put("anim", Context.javaToJS(animApi, scope));
        put("theme", Context.javaToJS(THEME_API, scope));
        put("bus", Context.javaToJS(new ScriptBusApi(owner), scope));
        put("debug", Context.javaToJS(new ScriptDebugApi(owner), scope));
        put("seq", Context.javaToJS(new ScriptSeqApi(owner), scope));
        put("me", Context.javaToJS(PLAYER_API, scope));
        put("combat", Context.javaToJS(COMBAT_API, scope));
        put("color", Context.javaToJS(COLOR_API, scope));
        put("commands", Context.javaToJS(commandsApi, scope));
        put("worlds", Context.javaToJS(WORLD_API, scope));
        put("chats", Context.javaToJS(CHAT_API, scope));
        put("r3d", Context.javaToJS(RENDER3D_API, scope));
        put("tasks", Context.javaToJS(taskApi, scope));
        put("net", Context.javaToJS(new ScriptNetApi(owner), scope));
        put("macros", Context.javaToJS(macroApi, scope));
        put("ways", Context.javaToJS(WAY_API, scope));
        put("container", Context.javaToJS(CONTAINER_API, scope));
        put("predict", Context.javaToJS(PREDICT_API, scope));
        put("scoreboard", Context.javaToJS(SCOREBOARD_API, scope));
        put("alerts", Context.javaToJS(ALERTS_API, scope));
        put("engine", Context.javaToJS(ENGINE_API, scope));

        putClass("Fonts", axelotol.util.render.font.Fonts.class);
        putClass("Palette", axelotol.util.theme.Palette.class);
        putClass("Render2D", axelotol.util.render.Render2D.class);
        putClass("Render3D", axelotol.util.render.Render3D.class);
        putClass("Chat", axelotol.cmd.Chat.class);
        putClass("Ui", axelotol.util.ui.Ui.class);
        putClass("UiTheme", axelotol.util.ui.UiTheme.class);
        putClass("HudKit", axelotol.screens.hud.HudKit.class);
        putClass("Icon", axelotol.util.render.icon.Icon.class);

        ctx.evaluateString(scope, PRELUDE, "axelotol-api", 1, null);
    }

    private void put(String name, Object value) {
        ScriptableObject.putProperty(scope, name, value);
    }

    private void putClass(String name, Class<?> type) {
        ScriptableObject.putProperty(scope, name, new NativeJavaClass(scope, type));
    }

    public void bind(ScriptEvent event, Function function) {
        if (event == null || function == null) return;
        List<Function> list = handlers.computeIfAbsent(event, key -> new ArrayList<>());
        list.add(function);
        snapshots.put(event, list.toArray(EMPTY_HANDLERS));
    }

    public void bindOnce(ScriptEvent event, Function function) {
        if (event == null || function == null) return;
        oneShot.add(function);
        bind(event, function);
    }

    public boolean off(ScriptEvent event) {
        List<Function> list = handlers.remove(event);
        snapshots.remove(event);
        if (list != null) {
            for (Function f : list) oneShot.remove(f);
            return !list.isEmpty();
        }
        return false;
    }

    public boolean off(ScriptEvent event, Function function) {
        if (event == null) return false;
        if (function == null) return off(event);
        List<Function> list = handlers.get(event);
        if (list == null) return false;
        boolean removed = list.removeIf(fn -> fn == function);
        oneShot.remove(function);
        if (list.isEmpty()) {
            handlers.remove(event);
            snapshots.remove(event);
        } else if (removed) {
            snapshots.put(event, list.toArray(EMPTY_HANDLERS));
        }
        return removed;
    }

    public void dispatch(ScriptEvent event, Object payload, boolean active) {
        if (!active) return;
        Function[] snapshot = snapshots.get(event);
        if (snapshot == null || snapshot.length == 0) return;
        Object[] arguments = payload == null ? new Object[0] : new Object[]{payload};
        for (Function function : snapshot) {
            if (oneShot.remove(function)) {
                off(event, function);
            }
            invoke(function, arguments);
        }
    }

    public void invoke(Function function, Object[] arguments) {
        if (function == null || scope == null) return;
        Context ctx = enterContext();
        long start = System.nanoTime();
        try {
            function.call(ctx, scope, scope, arguments);
        } catch (Exception exception) {
            if (exception instanceof org.mozilla.javascript.RhinoException re && re.lineNumber() > 0) {
                lastErrorLine = re.lineNumber();
            }
            errors.onError("runtime", exception);
        } finally {
            ScriptProfiler.record(owner.getName(), System.nanoTime() - start);
            Context.exit();
        }
    }

    public boolean evalBool(Function function) {
        if (function == null || scope == null) return false;
        Context ctx = enterContext();
        try {
            Object res = function.call(ctx, scope, scope, new Object[0]);
            return Context.toBoolean(res);
        } catch (Exception exception) {
            errors.onError("runtime", exception);
            return false;
        } finally {
            Context.exit();
        }
    }

    public String evalInScope(String code) {
        if (code == null || code.isBlank() || scope == null) return "undefined";
        Context ctx = enterContext();
        try {
            Object res = ctx.evaluateString(scope, code, "repl", 1, null);
            if (res == null) return "null";
            if (res == Undefined.instance) return "undefined";
            return Context.toString(res);
        } finally {
            Context.exit();
        }
    }

    public void onTick(boolean active) {
        if (active && taskApi != null) taskApi.tick();
    }

    public void onKey(axelotol.events.impl.KeyEvent event, boolean active) {
        if (active && macroApi != null) macroApi.onKey(event);
    }

    public void onDeactivate() {
        if (hudApi != null) hudApi.removeAll();
        if (animApi != null) animApi.clear();
        if (taskApi != null) taskApi.clear();
        if (macroApi != null) macroApi.clear();
    }

    public void unload() {
        if (onUnload != null) {
            invoke(onUnload, new Object[0]);
        }
        releaseRuntimeResources(true);
        ScriptProfiler.remove(owner.getName());
        handlers.clear();
        snapshots.clear();
        oneShot.clear();
        requireCache.clear();
        onLoad = null;
        onUnload = null;
        onEnable = null;
        onDisable = null;
    }

    private void releaseRuntimeResources(boolean closeShaders) {
        if (hudApi != null) hudApi.removeAll();
        if (animApi != null) animApi.clear();
        if (taskApi != null) taskApi.clear();
        if (macroApi != null) macroApi.clear();
        ScriptBus.off(owner);
        ScriptCommandRegistry.unregisterOwner(owner);
        if (closeShaders && shaderApi != null) shaderApi.closeAll();
    }

    public Object require(String spec) {
        if (spec == null || spec.isBlank() || scope == null) return null;
        Path target = resolveRequire(spec);
        if (target == null || !Files.isRegularFile(target)) {
            ScriptConsole.error("require: " + spec);
            return null;
        }
        Path key = target.toAbsolutePath().normalize();
        Object cached = requireCache.get(key);
        if (cached != null) return cached;
        Context ctx = Context.getCurrentContext();
        boolean owned = ctx == null;
        if (owned) ctx = enterContext();
        try {
            String source = Files.readString(target, StandardCharsets.UTF_8);
            Scriptable moduleScope = ctx.newObject(scope);
            moduleScope.setParentScope(scope);
            Scriptable exportsObj = ctx.newObject(moduleScope);
            Scriptable modObj = ctx.newObject(moduleScope);
            ScriptableObject.putProperty(modObj, "exports", exportsObj);
            ScriptableObject.putProperty(moduleScope, "exports", exportsObj);
            ScriptableObject.putProperty(moduleScope, "module", modObj);
            ctx.evaluateString(moduleScope, source, target.getFileName().toString(), 1, null);
            Object resolved = ScriptableObject.getProperty(modObj, "exports");
            if (resolved == Scriptable.NOT_FOUND) {
                resolved = ScriptableObject.getProperty(moduleScope, "exports");
            }
            Object result = resolved == Scriptable.NOT_FOUND ? null : resolved;
            if (result != null) requireCache.put(key, result);
            return result;
        } catch (IOException | RuntimeException exception) {
            errors.onError("require", exception instanceof Exception e ? e : new RuntimeException(exception));
            return null;
        } finally {
            if (owned) Context.exit();
        }
    }

    private Path resolveRequire(String spec) {
        String name = spec.endsWith(".js") ? spec : spec + ".js";
        Path direct = basePath.resolve(name).normalize();
        if (Files.isRegularFile(direct)) return direct;
        Path lib = AxelotolPaths.scripts().resolve("lib").resolve(name).normalize();
        if (Files.isRegularFile(lib)) return lib;
        Path root = AxelotolPaths.scripts().resolve(name).normalize();
        return Files.isRegularFile(root) ? root : null;
    }

    public Object parseJson(String json) {
        if (json == null || json.isBlank() || scope == null) return null;
        Context ctx = Context.getCurrentContext();
        boolean owned = ctx == null;
        if (owned) ctx = enterContext();
        try {
            Object jsonObj = scope.get("JSON", scope);
            if (jsonObj instanceof Scriptable scriptable
                    && scriptable.get("parse", scriptable) instanceof Function parseFn) {
                return parseFn.call(ctx, scope, scriptable, new Object[]{json});
            }
            return null;
        } catch (Exception exception) {
            return null;
        } finally {
            if (owned) Context.exit();
        }
    }

    public String stringifyJson(Object value) {
        if (value == null) return "null";
        Context ctx = Context.getCurrentContext();
        boolean owned = ctx == null;
        if (owned) ctx = enterContext();
        try {
            Object json = scope.get("JSON", scope);
            if (json instanceof Scriptable scriptable
                    && scriptable.get("stringify", scriptable) instanceof Function fn) {
                Object res = fn.call(ctx, scope, scriptable, new Object[]{value});
                return res == null ? "null" : res.toString();
            }
        } catch (Exception ignored) {
        } finally {
            if (owned) Context.exit();
        }
        return String.valueOf(value);
    }

    public static String evalStandalone(String code) {
        if (code == null || code.isBlank()) return "undefined";
        Context ctx = enterContext();
        try {
            Scriptable s = ctx.initStandardObjects();
            MinecraftClient client = MinecraftClient.getInstance();
            ScriptableObject.putProperty(s, "mc", Context.javaToJS(client, s));
            ScriptableObject.putProperty(s, "me", Context.javaToJS(PLAYER_API, s));
            ScriptableObject.putProperty(s, "combat", Context.javaToJS(COMBAT_API, s));
            ScriptableObject.putProperty(s, "color", Context.javaToJS(COLOR_API, s));
            ScriptableObject.putProperty(s, "worlds", Context.javaToJS(WORLD_API, s));
            ScriptableObject.putProperty(s, "chats", Context.javaToJS(CHAT_API, s));
            ScriptableObject.putProperty(s, "r3d", Context.javaToJS(RENDER3D_API, s));
            ScriptableObject.putProperty(s, "client", Context.javaToJS(CLIENT_API, s));
            ScriptableObject.putProperty(s, "util", Context.javaToJS(UTIL_API, s));
            ScriptableObject.putProperty(s, "keys", Context.javaToJS(KEYS_API, s));
            ScriptableObject.putProperty(s, "inv", Context.javaToJS(INVENTORY_API, s));
            ScriptableObject.putProperty(s, "rotation", Context.javaToJS(ROTATION_API, s));
            ScriptableObject.putProperty(s, "move", Context.javaToJS(MOVE_API, s));
            ScriptableObject.putProperty(s, "math", Context.javaToJS(MATH_API, s));
            ScriptableObject.putProperty(s, "block", Context.javaToJS(BLOCK_API, s));
            ScriptableObject.putProperty(s, "entity", Context.javaToJS(ENTITY_API, s));
            ScriptableObject.putProperty(s, "env", Context.javaToJS(ENV_API, s));
            ScriptableObject.putProperty(s, "screen", Context.javaToJS(SCREEN_API, s));
            ScriptableObject.putProperty(s, "sound", Context.javaToJS(SOUND_API, s));
            ScriptableObject.putProperty(s, "interact", Context.javaToJS(INTERACT_API, s));
            ScriptableObject.putProperty(s, "config", Context.javaToJS(CONFIG_API, s));
            ScriptableObject.putProperty(s, "theme", Context.javaToJS(THEME_API, s));
            ScriptableObject.putProperty(s, "ways", Context.javaToJS(WAY_API, s));
            ScriptableObject.putProperty(s, "container", Context.javaToJS(CONTAINER_API, s));
            ScriptableObject.putProperty(s, "predict", Context.javaToJS(PREDICT_API, s));
            ScriptableObject.putProperty(s, "scoreboard", Context.javaToJS(SCOREBOARD_API, s));
            ScriptableObject.putProperty(s, "alerts", Context.javaToJS(ALERTS_API, s));
            ScriptableObject.putProperty(s, "engine", Context.javaToJS(ENGINE_API, s));
            ctx.evaluateString(s, EVAL_PRELUDE, "axelotol-eval-prelude", 1, null);
            Object res = ctx.evaluateString(s, code, "axelotol-eval", 1, null);
            if (res == null) return "null";
            if (res == Undefined.instance) return "undefined";
            return Context.toString(res);
        } finally {
            Context.exit();
        }
    }

    public static String describe(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message;
    }
}
