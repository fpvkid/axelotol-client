package axelotol.modules.module.setting.implement;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import axelotol.modules.module.setting.Setting;

import java.util.Objects;
import java.util.function.Supplier;

@Getter
@Setter
@Accessors(chain = true)
public class TextSetting extends Setting {
    private String text, defaultText = "";
    private boolean defaultCaptured;
    private boolean applyOnType;
    private int min, max;

    public TextSetting(String name, String description) {
        super(name, description);
    }

    public TextSetting setText(String text) {
        if (!defaultCaptured) this.defaultText = text == null ? "" : text;
        if (!Objects.equals(this.text, text)) {
            this.text = text;
            markDirty();
        }
        return this;
    }

    @Override
    public void captureDefault() {
        this.defaultText = text == null ? "" : text;
        this.defaultCaptured = true;
    }

    @Override
    public void reset() {
        if (defaultCaptured) setText(defaultText);
    }

    @Override
    public boolean isModified() {
        return defaultCaptured && !Objects.equals(text == null ? "" : text, defaultText);
    }

    public TextSetting visible(Supplier<Boolean> visible) {
        setVisible(visible);
        return this;
    }
}
