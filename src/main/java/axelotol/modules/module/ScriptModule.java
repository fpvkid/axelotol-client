package axelotol.modules.module;

import lombok.Getter;
import lombok.Setter;
import axelotol.events.api.EventHandler;
import axelotol.events.api.events.render.TextFactoryEvent;
import axelotol.events.impl.AttackEvent;
import axelotol.events.impl.BlockBreakingEvent;
import axelotol.events.impl.BoundingBoxControlEvent;
import axelotol.events.impl.CameraEvent;
import axelotol.events.impl.CameraPositionEvent;
import axelotol.events.impl.ChatEvent;
import axelotol.events.impl.ChatReceivedEvent;
import axelotol.events.impl.ClickSlotEvent;
import axelotol.events.impl.CloseScreenEvent;
import axelotol.events.impl.DeathScreenEvent;
import axelotol.events.impl.DrawEvent;
import axelotol.events.impl.EntityColorEvent;
import axelotol.events.impl.EntitySpawnEvent;
import axelotol.events.impl.FireworkEvent;
import axelotol.events.impl.FovEvent;
import axelotol.events.impl.GameLeftEvent;
import axelotol.events.impl.HandAnimationEvent;
import axelotol.events.impl.HandOffsetEvent;
import axelotol.events.impl.HandledScreenEvent;
import axelotol.events.impl.HotBarScrollEvent;
import axelotol.events.impl.HotBarUpdateEvent;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.InteractEntityEvent;
import axelotol.events.impl.JumpEvent;
import axelotol.events.impl.KeyEvent;
import axelotol.events.impl.ModuleToggleEvent;
import axelotol.events.impl.MouseRotationEvent;
import axelotol.events.impl.MoveEvent;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.PlayerCollisionEvent;
import axelotol.events.impl.PlayerTravelEvent;
import axelotol.events.impl.PlayerVelocityStrafeEvent;
import axelotol.events.impl.PushEvent;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.events.impl.SetScreenEvent;
import axelotol.events.impl.SoundPlayEvent;
import axelotol.events.impl.SwimmingEvent;
import axelotol.events.impl.SwingDurationEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.UsingItemEvent;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.script.ScriptConsole;
import axelotol.modules.module.script.ScriptEngine;
import axelotol.modules.module.script.ScriptEvent;
import axelotol.modules.module.script.ScriptStorage;
import axelotol.modules.module.script.ScriptTimers;
import axelotol.modules.module.setting.implement.BindSetting;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ButtonSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.GroupSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.modules.module.setting.implement.TextSetting;
import axelotol.screens.hud.ScriptWidget;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.NativeArray;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class ScriptModule extends ModuleStructure {

    private static final int DEFAULT_MAX_RUNTIME_ERRORS = 25;

    private final String fileName;
    private final Path filePath;
    private String scriptContent;

    private final ScriptStorage storage;
    private final ScriptTimers timers = new ScriptTimers();
    private final ScriptEngine engine;
    private final List<String> errors = new ArrayList<>();

    private String compileError;
    private int runtimeErrorCount;
    private int maxRuntimeErrors = DEFAULT_MAX_RUNTIME_ERRORS;
    private boolean autoEnable;
    private String author = "";
    private String version = "";
    private double loadTimeMs;

    @Getter
    @Setter
    private boolean scriptEnabled = true;

    public ScriptModule(String name, String description, ModuleCategory category, String scriptContent) {
        this(name, name + ".js", null, description, category, scriptContent);
    }

    public ScriptModule(String name, String fileName, String description, ModuleCategory category, String scriptContent) {
        this(name, fileName, null, description, category, scriptContent);
    }

    public ScriptModule(String name, String fileName, Path filePath, String description, ModuleCategory category, String scriptContent) {
        super(name, description, category);
        this.fileName = fileName;
        this.filePath = filePath;
        this.scriptContent = scriptContent;
        this.storage = new ScriptStorage(name);
        this.engine = new ScriptEngine(this, this::onEngineError);
        compile();
    }

    @Override
    public void setName(String name) {
        super.setName(name);
        setResolvedName(name);
    }

    @Override
    public void setDescription(String description) {
        super.setDescription(description);
        setResolvedDescription(description);
    }

    public String getFileName() {
        return fileName;
    }

    public Path getFilePath() {
        return filePath;
    }

    public String getAuthor() {
        return author;
    }

    public String getVersion() {
        return version;
    }

    public double getLoadTimeMs() {
        return loadTimeMs;
    }

    public int getErrorLine() {
        return engine.lastErrorLine();
    }

    public double getCpuMs() {
        return axelotol.modules.module.script.ScriptProfiler.lastMs(getName());
    }

    public boolean evalBool(Function fn) {
        return engine.evalBool(fn);
    }

    public String evalInScope(String code) {
        return engine.evalInScope(code);
    }

    public String getCompileError() {
        return compileError;
    }

    public List<String> getErrors() {
        return new ArrayList<>(errors);
    }

    public boolean isHealthy() {
        return compileError == null && (maxRuntimeErrors <= 0 || runtimeErrorCount < maxRuntimeErrors);
    }

    public boolean isAutoEnable() {
        return autoEnable;
    }

    public Object javaType(String className) {
        return engine.javaType(className);
    }

    public void resetErrors() {
        runtimeErrorCount = 0;
        errors.clear();
        if (compileError != null && compileError.startsWith("Отключён после ")) {
            compileError = null;
        }
    }

    public int handlerCount() {
        return engine.handlerCount();
    }

    public List<String> boundEvents() {
        return engine.boundEvents();
    }

    public void compile() {
        compile(scriptContent);
    }

    public void compile(String newSource) {
        if (newSource != null) {
            this.scriptContent = newSource;
        }
        compileError = null;
        runtimeErrorCount = 0;
        maxRuntimeErrors = DEFAULT_MAX_RUNTIME_ERRORS;
        autoEnable = false;
        author = "";
        version = "";
        errors.clear();
        timers.clearAll();
        settings().clear();
        long start = System.nanoTime();
        ScriptEngine.Manifest manifest = new ScriptEngine.Manifest();
        compileError = engine.compile(scriptContent, fileName, filePath, manifest);
        loadTimeMs = (System.nanoTime() - start) / 1_000_000.0;
        if (compileError != null) {
            errors.add("compile: " + compileError);
            ScriptConsole.error(fileName + ": " + compileError);
            return;
        }
        if (manifest.name != null) setName(manifest.name);
        if (manifest.description != null) setDescription(manifest.description);
        if (manifest.author != null) author = manifest.author;
        if (manifest.version != null) version = manifest.version;
        if (manifest.category != null) setCategory(manifest.category);
        if (manifest.maxErrors != null) maxRuntimeErrors = manifest.maxErrors;
        if (manifest.autoEnable != null) autoEnable = manifest.autoEnable;
        if (manifest.defaultKey != null && getKey() <= 0) setKey(manifest.defaultKey);
        if (manifest.unknownCategory != null) {
            errors.add("manifest: неизвестная категория " + manifest.unknownCategory);
        }
    }

    public void unload() {
        if (isState()) {
            if (net.minecraft.client.MinecraftClient.getInstance() != null) {
                try {
                    setState(false);
                } catch (Throwable ignored) {
                }
            } else {
                state = false;
                deactivate();
            }
        }
        timers.clearAll();
        storage.save();
        engine.unload();
    }

    private void onEngineError(String stage, Exception exception) {
        if ("compile".equals(stage)) return;
        registerRuntimeError(exception);
    }

    public boolean on(String eventName, Function function) {
        ScriptEvent event = ScriptEvent.byKey(eventName);
        if (event == null || function == null) {
            errors.add("events: неизвестное событие " + eventName);
            return false;
        }
        engine.bind(event, function);
        return true;
    }

    public boolean once(String eventName, Function function) {
        ScriptEvent event = ScriptEvent.byKey(eventName);
        if (event == null || function == null) {
            errors.add("events: неизвестное событие " + eventName);
            return false;
        }
        engine.bindOnce(event, function);
        return true;
    }

    public boolean off(String eventName) {
        ScriptEvent event = ScriptEvent.byKey(eventName);
        return event != null && engine.off(event);
    }

    public boolean off(String eventName, Function function) {
        ScriptEvent event = ScriptEvent.byKey(eventName);
        return event != null && engine.off(event, function);
    }

    public int after(double delayMillis, Function function) {
        return timers.after((long) delayMillis, () -> engine.invoke(function, new Object[0]));
    }

    public int every(double intervalMillis, Function function) {
        return timers.every((long) intervalMillis, () -> engine.invoke(function, new Object[0]));
    }

    public boolean clearTimer(int id) {
        return timers.clear(id);
    }

    public void clearAllTimers() {
        timers.clearAll();
    }

    public void consoleLog(String level, Object text) {
        String msg = "[" + getName() + "] " + (text == null ? "null" : text);
        if ("error".equals(level)) {
            ScriptConsole.error(msg);
            axelotol.util.config.storage.StorageLog.warn(msg);
        } else if ("warn".equals(level)) {
            ScriptConsole.warn(msg);
            axelotol.util.config.storage.StorageLog.warn(msg);
        } else {
            ScriptConsole.info(msg);
            axelotol.util.config.storage.StorageLog.info(msg);
        }
    }

    private void dispatch(ScriptEvent event, Object payload) {
        engine.dispatch(event, payload, state && isHealthy());
    }

    private void registerRuntimeError(Exception exception) {
        runtimeErrorCount++;
        String message = ScriptEngine.describe(exception);
        errors.add("runtime: " + message);
        while (errors.size() > 32) {
            errors.remove(0);
        }
        axelotol.util.config.storage.StorageLog.warn("Скрипт " + getName() + ": " + message);
        if (maxRuntimeErrors > 0 && runtimeErrorCount >= maxRuntimeErrors) {
            compileError = "Отключён после " + runtimeErrorCount + " ошибок: " + message;
            ScriptConsole.error(getName() + ": " + compileError);
            axelotol.cmd.Chat.err("Скрипт " + axelotol.cmd.Chat.V + getName() + axelotol.cmd.Chat.E
                    + " отключён из-за ошибок. Подробнее: " + axelotol.cmd.Chat.prefixString() + "script errors " + getName());
            setState(false);
        }
    }

    @Override
    public void activate() {
        if (compileError != null) {
            axelotol.cmd.Chat.err("Скрипт " + axelotol.cmd.Chat.V + getName() + axelotol.cmd.Chat.E + ": " + compileError);
            return;
        }
        storage.reload();
        engine.invoke(engine.onEnable(), new Object[0]);
    }

    @Override
    public void deactivate() {
        engine.invoke(engine.onDisable(), new Object[0]);
        timers.clearAll();
        engine.onDeactivate();
        storage.save();
    }

    @EventHandler
    public void onTickEvent(TickEvent event) {
        timers.pump((source, throwable) -> {
            if (throwable instanceof Exception exception) {
                registerRuntimeError(exception);
            }
        });
        engine.onTick(state && isHealthy());
        dispatch(ScriptEvent.TICK, event);
    }

    @EventHandler
    public void onDrawEvent(DrawEvent event) {
        dispatch(ScriptEvent.RENDER2D, event);
    }

    @EventHandler
    public void onWorldRenderEvent(WorldRenderEvent event) {
        dispatch(ScriptEvent.RENDER3D, event);
    }

    @EventHandler
    public void onAttackEvent(AttackEvent event) {
        dispatch(ScriptEvent.ATTACK, event);
    }

    @EventHandler
    public void onKeyEvent(KeyEvent event) {
        engine.onKey(event, state && isHealthy());
        dispatch(ScriptEvent.KEY, event);
    }

    @EventHandler
    public void onMoveEvent(MoveEvent event) {
        dispatch(ScriptEvent.MOVE, event);
    }

    @EventHandler
    public void onJumpEvent(JumpEvent event) {
        dispatch(ScriptEvent.JUMP, event);
    }

    @EventHandler
    public void onRotationEvent(RotationUpdateEvent event) {
        dispatch(ScriptEvent.ROTATION, event);
    }

    @EventHandler
    public void onPacketEvent(PacketEvent event) {
        dispatch(ScriptEvent.PACKET, event);
    }

    @EventHandler
    public void onChatSendEvent(ChatEvent event) {
        dispatch(ScriptEvent.CHAT_SEND, event);
    }

    @EventHandler
    public void onChatReceiveEvent(ChatReceivedEvent event) {
        dispatch(ScriptEvent.CHAT_RECEIVE, event);
    }

    @EventHandler
    public void onInteractEvent(InteractEntityEvent event) {
        dispatch(ScriptEvent.INTERACT, event);
    }

    @EventHandler
    public void onEntitySpawnEvent(EntitySpawnEvent event) {
        dispatch(ScriptEvent.ENTITY_SPAWN, event);
    }

    @EventHandler
    public void onSlotClickEvent(ClickSlotEvent event) {
        dispatch(ScriptEvent.SLOT_CLICK, event);
    }

    @EventHandler
    public void onUseItemEvent(UsingItemEvent event) {
        dispatch(ScriptEvent.USE_ITEM, event);
    }

    @EventHandler
    public void onSoundEvent(SoundPlayEvent event) {
        dispatch(ScriptEvent.SOUND, event);
    }

    @EventHandler
    public void onScreenEvent(SetScreenEvent event) {
        dispatch(ScriptEvent.SCREEN, event);
    }

    @EventHandler
    public void onScreenCloseEvent(CloseScreenEvent event) {
        dispatch(ScriptEvent.SCREEN_CLOSE, event);
    }

    @EventHandler
    public void onDeathEvent(DeathScreenEvent event) {
        dispatch(ScriptEvent.DEATH, event);
    }

    @EventHandler
    public void onWorldLoadEvent(WorldLoadEvent event) {
        dispatch(ScriptEvent.WORLD_LOAD, event);
    }

    @EventHandler
    public void onWorldChangeEvent(WorldChangeEvent event) {
        dispatch(ScriptEvent.WORLD_CHANGE, event);
    }

    @EventHandler
    public void onGameLeftEvent(GameLeftEvent event) {
        dispatch(ScriptEvent.GAME_LEFT, event);
    }

    @EventHandler
    public void onModuleToggleEvent(ModuleToggleEvent event) {
        dispatch(ScriptEvent.MODULE_TOGGLE, event);
    }

    @EventHandler
    public void onHotBarUpdateEvent(HotBarUpdateEvent event) {
        dispatch(ScriptEvent.HOTBAR_UPDATE, event);
    }

    @EventHandler
    public void onBlockBreakingEvent(BlockBreakingEvent event) {
        dispatch(ScriptEvent.BLOCK_BREAK, event);
    }

    @EventHandler
    public void onInputEvent(InputEvent event) {
        dispatch(ScriptEvent.INPUT, event);
    }

    @EventHandler
    public void onCameraEvent(CameraEvent event) {
        dispatch(ScriptEvent.CAMERA, event);
    }

    @EventHandler
    public void onFovEvent(FovEvent event) {
        dispatch(ScriptEvent.FOV, event);
    }

    @EventHandler
    public void onPlayerTravelEvent(PlayerTravelEvent event) {
        dispatch(ScriptEvent.TRAVEL, event);
    }

    @EventHandler
    public void onPlayerStrafeEvent(PlayerVelocityStrafeEvent event) {
        dispatch(ScriptEvent.STRAFE, event);
    }

    @EventHandler
    public void onPushEvent(PushEvent event) {
        dispatch(ScriptEvent.PUSH, event);
    }

    @EventHandler
    public void onPlayerCollisionEvent(PlayerCollisionEvent event) {
        dispatch(ScriptEvent.COLLISION, event);
    }

    @EventHandler
    public void onSwimmingEvent(SwimmingEvent event) {
        dispatch(ScriptEvent.SWIMMING, event);
    }

    @EventHandler
    public void onFireworkEvent(FireworkEvent event) {
        dispatch(ScriptEvent.FIREWORK, event);
    }

    @EventHandler
    public void onMouseRotationEvent(MouseRotationEvent event) {
        dispatch(ScriptEvent.MOUSE_ROTATION, event);
    }

    @EventHandler
    public void onCameraPositionEvent(CameraPositionEvent event) {
        dispatch(ScriptEvent.CAMERA_POSITION, event);
    }

    @EventHandler
    public void onEntityColorEvent(EntityColorEvent event) {
        dispatch(ScriptEvent.ENTITY_COLOR, event);
    }

    @EventHandler
    public void onBoundingBoxControlEvent(BoundingBoxControlEvent event) {
        dispatch(ScriptEvent.BOUNDING_BOX, event);
    }

    @EventHandler
    public void onHandAnimationEvent(HandAnimationEvent event) {
        dispatch(ScriptEvent.HAND_ANIMATION, event);
    }

    @EventHandler
    public void onHandOffsetEvent(HandOffsetEvent event) {
        dispatch(ScriptEvent.HAND_OFFSET, event);
    }

    @EventHandler
    public void onSwingDurationEvent(SwingDurationEvent event) {
        dispatch(ScriptEvent.SWING_DURATION, event);
    }

    @EventHandler
    public void onHotBarScrollEvent(HotBarScrollEvent event) {
        dispatch(ScriptEvent.HOTBAR_SCROLL, event);
    }

    @EventHandler
    public void onHandledScreenEvent(HandledScreenEvent event) {
        dispatch(ScriptEvent.HANDLED_SCREEN, event);
    }

    @EventHandler
    public void onTextFactoryEvent(TextFactoryEvent event) {
        dispatch(ScriptEvent.TEXT, event);
    }

    public BooleanSetting addBoolean(String name, boolean defaultValue) {
        BooleanSetting setting = new BooleanSetting(name, "").setValue(defaultValue);
        settings(setting);
        return setting;
    }

    public SliderSettings addSlider(String name, double defaultValue, double min, double max) {
        SliderSettings setting = new SliderSettings(name, "")
                .range((float) min, (float) max)
                .setValue((float) defaultValue);
        settings(setting);
        return setting;
    }

    public SliderSettings addSlider(String name, double defaultValue, double min, double max, double step) {
        return addSlider(name, defaultValue, min, max);
    }

    public SliderSettings addIntSlider(String name, double defaultValue, double min, double max) {
        SliderSettings setting = new SliderSettings(name, "")
                .range(toInt(min), toInt(max))
                .setValue(toInt(defaultValue));
        settings(setting);
        return setting;
    }

    public SelectSetting addSelect(String name, String defaultValue, NativeArray modes) {
        SelectSetting setting = new SelectSetting(name, "")
                .value(toStringArray(modes))
                .setSelected(defaultValue);
        settings(setting);
        return setting;
    }

    public MultiSelectSetting addMultiSelect(String name, NativeArray options) {
        MultiSelectSetting setting = new MultiSelectSetting(name, "").value(toStringArray(options));
        settings(setting);
        return setting;
    }

    public TextSetting addText(String name, String defaultValue) {
        TextSetting setting = new TextSetting(name, "").setText(defaultValue);
        settings(setting);
        return setting;
    }

    public ColorSetting addColor(String name, double defaultColor) {
        ColorSetting setting = new ColorSetting(name, "").value(toColor(defaultColor));
        settings(setting);
        return setting;
    }

    public BindSetting addBind(String name, double defaultKey) {
        BindSetting setting = new BindSetting(name, "");
        setting.setKey(toInt(defaultKey));
        settings(setting);
        return setting;
    }

    private static int toInt(double value) {
        if (Double.isNaN(value)) {
            return 0;
        }
        return (int) Math.round(value);
    }

    private static int toColor(double value) {
        if (Double.isNaN(value)) {
            return 0xFFFFFFFF;
        }
        return (int) (((long) value) & 0xFFFFFFFFL);
    }

    public ButtonSetting addButton(String name, String label, Function action) {
        ButtonSetting setting = new ButtonSetting(name, "")
                .setButtonName(label == null ? name : label)
                .setRunnable(() -> engine.invoke(action, new Object[0]));
        settings(setting);
        return setting;
    }

    public GroupSetting addGroup(String name, boolean defaultValue) {
        GroupSetting setting = new GroupSetting(name, "").setValue(defaultValue);
        settings(setting);
        return setting;
    }

    private static String[] toStringArray(NativeArray array) {
        if (array == null) {
            return new String[0];
        }
        String[] values = new String[(int) array.getLength()];
        for (int i = 0; i < values.length; i++) {
            Object value = array.get(i);
            values[i] = value == null ? "" : value.toString();
        }
        return values;
    }

    public void printLog(Object text) {
        consoleLog("info", text);
    }

    public void chatMessage(Object text) {
        if (text != null) {
            axelotol.cmd.Chat.info(text.toString());
        }
    }

    public void cmd(Object text) {
        if (text == null) {
            return;
        }
        new axelotol.modules.module.script.ScriptClientApi().command(text.toString());
    }

    public ScriptStorage storage() {
        return storage;
    }

    public Object require(String spec) {
        Object result = engine.require(spec);
        if (result == null && spec != null && !spec.isBlank()) {
            errors.add("require: не найден " + spec);
        }
        return result;
    }

    public void drawWidget(Function function, ScriptWidget widget, net.minecraft.client.gui.DrawContext context, int alpha) {
        engine.invoke(function, new Object[]{widget, context, alpha});
    }

    public void httpResult(Function callback, int status, String body) {
        if (callback == null) return;
        net.minecraft.client.MinecraftClient.getInstance().execute(() -> engine.invoke(callback, new Object[]{status, body}));
    }

    public void fire(Function function, Object... args) {
        engine.invoke(function, args == null ? new Object[0] : args);
    }

    public int getRuntimeErrors() {
        return runtimeErrorCount;
    }

    public Object parseJson(String json) {
        return engine.parseJson(json);
    }

    public String stringifyJson(Object value) {
        return engine.stringifyJson(value);
    }
}
