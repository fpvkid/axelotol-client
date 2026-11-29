package axelotol.modules.module;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import org.lwjgl.glfw.GLFW;
import axelotol.util.IMinecraft;
import axelotol.AxelotolClient;
import axelotol.events.api.EventManager;
import axelotol.events.impl.ModuleToggleEvent;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.SettingRepository;
import axelotol.modules.impl.render.Hud;
import axelotol.screens.hud.NotificationCenter;
import axelotol.screens.hud.Notifications;
import axelotol.util.animations.Animation;
import axelotol.util.animations.Decelerate;
import axelotol.util.animations.Direction;

@Getter
@Setter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ModuleStructure extends SettingRepository implements IMinecraft {
    String name;
    String description;
    ModuleCategory category;
    boolean enabledByDefault;
    boolean extendedAccess;
    final Animation animation = new Decelerate().setMs(175).setValue(1);
    final int nameKey;
    final String rawName;
    final String rawDescription;
    final int nameHash;
    volatile String resolvedName;
    volatile String resolvedDescription;

    public ModuleStructure() {
        FunctionRegister functionRegister = getClass().getAnnotation(FunctionRegister.class);
        if (functionRegister == null) {
            throw new IllegalStateException("FunctionRegister is missing: " + getClass().getName());
        }
        if (functionRegister.name().isBlank() || functionRegister.description().isBlank()) {
            throw new IllegalStateException("Invalid FunctionRegister: " + getClass().getName());
        }
        this.nameKey = functionRegister.key();
        this.rawName = functionRegister.name();
        this.rawDescription = functionRegister.description();
        this.nameHash = queryHash(this.rawName);
        this.category = functionRegister.category();
        this.enabledByDefault = functionRegister.enabledByDefault();
        this.extendedAccess = functionRegister.extendedAccess();
    }

    public ModuleStructure(String name, String description, ModuleCategory category) {
        this.nameKey = 0;
        this.rawName = name;
        this.rawDescription = description;
        this.nameHash = queryHash(name);
        this.resolvedName = name;
        this.resolvedDescription = description;
        this.category = category;
        this.enabledByDefault = false;
        this.extendedAccess = false;
    }

    public static int queryHash(String query) {
        if (query == null || query.isEmpty()) return 0;
        int h = 0x811C9DC5;
        for (int i = 0; i < query.length(); i++) {
            h = (h ^ Character.toLowerCase(query.charAt(i))) * 0x01000193;
        }
        return h;
    }

    public String getName() {
        String n = this.resolvedName;
        if (n == null) {
            if (rawName == null) return this.name != null ? this.name : "";
            this.resolvedName = n = this.rawName;
            this.name = n;
        }
        return n;
    }

    public int getNameHash() {
        return this.nameHash;
    }

    public String getDescription() {
        String d = this.resolvedDescription;
        if (d == null) {
            if (rawDescription == null) return this.description != null ? this.description : "";
            this.resolvedDescription = d = this.rawDescription;
        }
        return axelotol.util.lang.LangDict.tr(d);
    }

    @NonFinal
    int key = GLFW.GLFW_KEY_UNKNOWN, type = 1;

    @NonFinal
    int bindModifiers = 0;

    @NonFinal
    public boolean state;

    @NonFinal
    public boolean favorite;

    public boolean isState() {
        return state && !axelotol.util.media.CaptureContext.isCleanPass();
    }

    public void switchState() {
        setState(!state);
    }

    public void setState(boolean state) {
        if (state && (axelotol.util.panic.SelfDestructGuard.isActive() && !(this instanceof axelotol.modules.impl.misc.SelfDestruct))) {
            return;
        }
        if (state && extendedAccess && !axelotol.core.AccessLevel.isExtended()) {
            return;
        }
        animation.setDirection(state ? Direction.FORWARDS : Direction.BACKWARDS);
        if (state != this.state) {
            this.state = state;
            markConfigDirty();
            handleStateChange();
        }
    }

    public void setFavorite(boolean favorite) {
        if (this.favorite != favorite) {
            this.favorite = favorite;
            markConfigDirty();
        }
    }

    public void setKey(int key) {
        if (this.key != key) {
            this.key = key;
            markConfigDirty();
        }
    }

    public void setType(int type) {
        if (this.type != type) {
            this.type = type;
            markConfigDirty();
        }
    }

    public void setBindModifiers(int bindModifiers) {
        if (this.bindModifiers != bindModifiers) {
            this.bindModifiers = bindModifiers;
            markConfigDirty();
        }
    }

    private void markConfigDirty() {
        axelotol.util.config.module.ModulesConfig.getInstance().markDirty();
    }

    private void handleStateChange() {
        if (mc.player != null && mc.world != null) {
            Hud hud = Hud.getInstance();
            Notifications notifications = Notifications.getInstance();

            if (hud != null && hud.isState()) {
                String displayName = getName();
                if (state) {
                    NotificationCenter.get().moduleEnabled(displayName);
                } else {
                    NotificationCenter.get().moduleDisabled(displayName);
                }
            }

            if (state) {
                activate();
            } else {
                deactivate();
            }
        }
        toggleSilent(state);

        ModuleToggleEvent event = new ModuleToggleEvent(this, state);
        EventManager.callEvent(event);
    }

    private void toggleSilent(boolean activate) {
        var eventManager = AxelotolClient.getInstance().getCore().getEventManager();
        if (activate) {
            eventManager.register(this);
        } else {
            eventManager.unregister(this);
        }
    }

    public void activate() {
    }

    public void deactivate() {
    }

    public void setStateSilent(boolean state) {
        if (state && (axelotol.util.panic.SelfDestructGuard.isActive() && !(this instanceof axelotol.modules.impl.misc.SelfDestruct))) {
            return;
        }
        if (state && extendedAccess && !axelotol.core.AccessLevel.isExtended()) {
            return;
        }
        animation.setDirection(state ? Direction.FORWARDS : Direction.BACKWARDS);
        if (state != this.state) {
            this.state = state;
            markConfigDirty();
            if (mc.player != null && mc.world != null) {
                if (state) activate();
                else deactivate();
            }
            toggleSilent(state);
            EventManager.callEvent(new ModuleToggleEvent(this, state));
        }
    }

    public void resetDefaults() {
        if (state) {
            setStateSilent(false);
        }
        setKey(GLFW.GLFW_KEY_UNKNOWN);
        setType(1);
        setBindModifiers(0);
        setFavorite(false);
        for (axelotol.modules.module.setting.Setting setting : settings()) {
            setting.reset();
        }
        if (enabledByDefault) {
            setStateSilent(true);
        }
    }

    public boolean isTransientState() {
        return false;
    }
}
