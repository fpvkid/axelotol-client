package axelotol.modules.module.setting;

import lombok.Getter;
import lombok.Setter;

import java.util.function.Supplier;

@Getter
public class Setting {
    private final String name;
    private String displayName;
    private String description;

    @Setter
    private Supplier<Boolean> visible;
    protected Runnable onChange;

    public Setting(String name) {
        this.name = name;
    }

    public Setting(String name, String description) {
        this.name = name;
        this.description = description;
    }

    public String getDisplayName() {
        String value = displayName == null || displayName.isEmpty() ? name : displayName;
        return axelotol.util.lang.LangDict.tr(value);
    }

    public String getDescription() {
        return axelotol.util.lang.LangDict.tr(description);
    }

    @SuppressWarnings("unchecked")
    public <T extends Setting> T displayName(String displayName) {
        this.displayName = displayName;
        return (T) this;
    }

    @SuppressWarnings("unchecked")
    public <T extends Setting> T onChange(Runnable onChange) {
        this.onChange = onChange;
        return (T) this;
    }

    public void fireChange() {
        if (onChange != null) onChange.run();
    }

    public boolean isVisible() {
        return visible == null || visible.get();
    }

    public void captureDefault() {
    }

    public void reset() {
    }

    public boolean isModified() {
        return false;
    }

    protected void markDirty() {
        axelotol.util.config.module.ModulesConfig.getInstance().markDirty();
    }
}
