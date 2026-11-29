package axelotol.modules.module.setting.implement;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import axelotol.modules.module.setting.Setting;

import java.util.function.Supplier;

@Getter
@Setter
@Accessors(chain = true)
public class SliderSettings extends Setting {
    private float value, min, max, defaultValue;
    private boolean integer, defaultCaptured;
    private Supplier<Float> minSupplier;

    public SliderSettings(String name, String description) {
        super(name, description);
    }

    public SliderSettings range(float min, float max) {
        this.min = min;
        this.max = max;
        if (max > min) this.value = Math.max(min, Math.min(max, this.value));
        if (!defaultCaptured) this.defaultValue = this.value;
        return this;
    }

    public SliderSettings range(int min, int max) {
        this.min = min;
        this.max = max;
        this.integer = true;
        if (max > min) this.value = Math.round(Math.max(min, Math.min(max, this.value)));
        if (!defaultCaptured) this.defaultValue = this.value;
        return this;
    }

    public SliderSettings minSupplier(Supplier<Float> minSupplier) {
        this.minSupplier = minSupplier;
        return this;
    }

    public float getMin() {
        if (minSupplier != null) {
            Float dynamicMin = minSupplier.get();
            if (dynamicMin != null) return Math.max(min, dynamicMin);
        }
        return min;
    }

    public float getValue() {
        float currentMin = getMin();
        if (value < currentMin && max >= currentMin) value = currentMin;
        return value;
    }

    public int getInt() {
        return (int) getValue();
    }

    public SliderSettings setValue(float value) {
        float currentMin = getMin();
        if (max > currentMin) {
            value = Math.max(currentMin, Math.min(max, value));
        } else if (max > min) {
            value = Math.max(min, Math.min(max, value));
        }
        float newValue = integer ? Math.round(value) : value;
        if (!defaultCaptured) this.defaultValue = newValue;
        if (Float.compare(this.value, newValue) != 0) {
            this.value = newValue;
            markDirty();
            fireChange();
        }
        return this;
    }

    @Override
    public void captureDefault() {
        this.defaultValue = getValue();
        this.defaultCaptured = true;
    }

    @Override
    public void reset() {
        if (defaultCaptured) setValue(defaultValue);
    }

    @Override
    public boolean isModified() {
        return defaultCaptured && Math.abs(getValue() - defaultValue) > (integer ? 0.5f : 0.005f);
    }

    public SliderSettings visible(Supplier<Boolean> visible) {
        setVisible(visible);
        return this;
    }
}
