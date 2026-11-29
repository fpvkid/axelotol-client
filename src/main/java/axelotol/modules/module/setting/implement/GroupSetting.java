package axelotol.modules.module.setting.implement;

import axelotol.modules.module.setting.Setting;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

@Getter
@Setter
@Accessors(chain = true)
public class GroupSetting extends Setting {
    private boolean value;
    private List<Setting> subSettings = new ArrayList<>();

    public GroupSetting(String name, String description) {
        super(name, description);
    }

    public GroupSetting setValue(boolean value) {
        if (this.value != value) {
            this.value = value;
            markDirty();
        }
        return this;
    }

    private boolean defaultValue;
    private boolean defaultCaptured;

    public GroupSetting settings(Setting... setting) {
        for (Setting item : setting) item.captureDefault();
        subSettings.addAll(Arrays.asList(setting));
        return this;
    }

    @Override
    public void captureDefault() {
        this.defaultValue = value;
        this.defaultCaptured = true;
        for (Setting item : subSettings) item.captureDefault();
    }

    @Override
    public void reset() {
        if (defaultCaptured) setValue(defaultValue);
        for (Setting item : subSettings) item.reset();
    }

    @Override
    public boolean isModified() {
        if (defaultCaptured && value != defaultValue) return true;
        for (Setting item : subSettings) {
            if (item.isModified()) return true;
        }
        return false;
    }

    public GroupSetting visible(Supplier<Boolean> visible) {
        setVisible(visible);
        return this;
    }

    public Setting getSubSetting(String name) {
        return subSettings.stream()
                .filter(setting -> setting.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);
    }
}
