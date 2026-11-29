package axelotol.screens.hud;

import axelotol.util.render.icon.Icon;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class HudSetting {
    public enum Type {
        BOOLEAN,
        SELECT,
        SLIDER,
        ACTION
    }

    private final String label;
    private final String category;
    private final Type type;
    private final BooleanSupplier getter;
    private final Consumer<Boolean> setter;
    private final Supplier<String> selectGetter;
    private final Consumer<String> selectSetter;
    private final Supplier<List<String>> optionsGetter;
    private final Supplier<Float> numGetter;
    private final Consumer<Float> numSetter;
    private final Runnable action;
    private final Icon icon;
    private float min, max, step;
    private boolean percent;

    public HudSetting(String label, BooleanSupplier getter, Consumer<Boolean> setter) {
        this(null, label, getter, setter);
    }

    public HudSetting(String category, String label, BooleanSupplier getter, Consumer<Boolean> setter) {
        this.label = label;
        this.category = category;
        this.type = Type.BOOLEAN;
        this.getter = getter;
        this.setter = setter;
        this.selectGetter = null;
        this.selectSetter = null;
        this.optionsGetter = null;
        this.numGetter = null;
        this.numSetter = null;
        this.action = null;
        this.icon = null;
    }

    public HudSetting(String label, Supplier<String> selectGetter, Consumer<String> selectSetter,
                      Supplier<List<String>> optionsGetter) {
        this(null, label, selectGetter, selectSetter, optionsGetter);
    }

    public HudSetting(String category, String label, Supplier<String> selectGetter,
                      Consumer<String> selectSetter, Supplier<List<String>> optionsGetter) {
        this.label = label;
        this.category = category;
        this.type = Type.SELECT;
        this.getter = null;
        this.setter = null;
        this.selectGetter = selectGetter;
        this.selectSetter = selectSetter;
        this.optionsGetter = optionsGetter;
        this.numGetter = null;
        this.numSetter = null;
        this.action = null;
        this.icon = null;
    }

    private HudSetting(String category, String label, Supplier<Float> numGetter, Consumer<Float> numSetter,
                       float min, float max, float step) {
        this.label = label;
        this.category = category;
        this.type = Type.SLIDER;
        this.getter = null;
        this.setter = null;
        this.selectGetter = null;
        this.selectSetter = null;
        this.optionsGetter = null;
        this.numGetter = numGetter;
        this.numSetter = numSetter;
        this.action = null;
        this.icon = null;
        this.min = min;
        this.max = max;
        this.step = step;
    }

    private HudSetting(String category, String label, Icon icon, Runnable action) {
        this.label = label;
        this.category = category;
        this.type = Type.ACTION;
        this.getter = null;
        this.setter = null;
        this.selectGetter = null;
        this.selectSetter = null;
        this.optionsGetter = null;
        this.numGetter = null;
        this.numSetter = null;
        this.action = action;
        this.icon = icon;
    }

    public static HudSetting slider(String category, String label, float min, float max, float step,
                                    Supplier<Float> getter, Consumer<Float> setter) {
        return new HudSetting(category, label, getter, setter, min, max, step);
    }

    public static HudSetting percent(String category, String label, float min, float step,
                                     Supplier<Float> getter, Consumer<Float> setter) {
        HudSetting setting = new HudSetting(category, label, getter, setter, min, 1f, step);
        setting.percent = true;
        return setting;
    }

    public static HudSetting action(String category, String label, Icon icon, Runnable action) {
        return new HudSetting(category, label, icon, action);
    }

    public String label() { return axelotol.util.lang.LangDict.tr(label); }

    public String category() { return axelotol.util.lang.LangDict.tr(category); }

    public Type type() { return type; }

    public Icon icon() { return icon; }

    public boolean value() {
        return type == Type.BOOLEAN && getter != null && getter.getAsBoolean();
    }

    public void toggle() {
        switch (type) {
            case BOOLEAN -> {
                if (setter != null) setter.accept(!value());
            }
            case SELECT -> cycle();
            case ACTION -> {
                if (action != null) action.run();
            }
            default -> {
            }
        }
    }

    public String selectValue() {
        return selectGetter != null ? selectGetter.get() : "";
    }

    public List<String> options() {
        return optionsGetter != null ? optionsGetter.get() : List.of();
    }

    public void cycle() {
        cycle(1);
    }

    public void cycle(int direction) {
        List<String> opts = options();
        if (opts.isEmpty() || selectSetter == null) return;
        int index = opts.indexOf(selectValue());
        int size = opts.size();
        selectSetter.accept(opts.get(((index + direction) % size + size) % size));
    }

    public float number() {
        return numGetter == null ? 0f : numGetter.get();
    }

    public void number(float value) {
        if (numSetter == null) return;
        float snapped = min + Math.round((Math.clamp(value, min, max) - min) / step) * step;
        numSetter.accept(Math.clamp(snapped, min, max));
    }

    public void nudge(int direction) {
        number(number() + step * direction);
    }

    public float progress() {
        return max - min <= 0f ? 0f : (number() - min) / (max - min);
    }

    public void progress(float t) {
        number(min + (max - min) * Math.clamp(t, 0f, 1f));
    }

    public String readout() {
        float value = number();
        if (percent) return Math.round(value * 100f) + "%";
        if (step >= 1f) return String.valueOf(Math.round(value));
        int scaled = Math.round(value * 100f);
        int frac = scaled % 100;
        return (scaled / 100) + "." + (frac < 10 ? "0" + frac : String.valueOf(frac));
    }
}
