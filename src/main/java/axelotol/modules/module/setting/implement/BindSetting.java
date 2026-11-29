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
public class BindSetting extends Setting {
    private int key = GLFW.GLFW_KEY_UNKNOWN;
    private int type = 1;

    public BindSetting(String name, String description) {
        super(name, description);
    }

    public BindSetting setKey(int key) {
        if (this.key != key) {
            this.key = key;
            markDirty();
        }
        return this;
    }

    public BindSetting setType(int type) {
        if (this.type != type) {
            this.type = type;
            markDirty();
        }
        return this;
    }

    @Override
    public void reset() {
        setKey(GLFW.GLFW_KEY_UNKNOWN);
        setType(1);
    }

    @Override
    public boolean isModified() {
        return key != GLFW.GLFW_KEY_UNKNOWN && key != -1;
    }

    public BindSetting visible(Supplier<Boolean> visible) {
        setVisible(visible);
        return this;
    }
}
