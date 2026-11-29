package axelotol.modules.module.setting.implement;

import axelotol.modules.module.setting.Setting;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import org.lwjgl.glfw.GLFW;

import java.util.function.Supplier;

@Getter
@Setter
@Accessors(chain = true)
public class BooleanSetting extends Setting {
    private boolean value, defaultValue, defaultCaptured;
    private int key = GLFW.GLFW_KEY_UNKNOWN;
    private int type = 1;

    public BooleanSetting(String name, String description) {
        super(name, description);
    }

    public BooleanSetting setValue(boolean value) {
        if (!defaultCaptured) this.defaultValue = value;
        if (this.value != value) {
            this.value = value;
            markDirty();
            fireChange();
        }
        return this;
    }

    public BooleanSetting setKey(int key) {
        if (this.key != key) {
            this.key = key;
            markDirty();
        }
        return this;
    }

    public BooleanSetting setType(int type) {
        if (this.type != type) {
            this.type = type;
            markDirty();
        }
        return this;
    }

    @Override
    public void captureDefault() {
        this.defaultValue = value;
        this.defaultCaptured = true;
    }

    @Override
    public void reset() {
        if (defaultCaptured) setValue(defaultValue);
    }

    @Override
    public boolean isModified() {
        return defaultCaptured && value != defaultValue;
    }

    public BooleanSetting visible(Supplier<Boolean> visible) {
        setVisible(visible);
        return this;
    }
}
