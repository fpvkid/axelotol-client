package axelotol.modules.module.setting.implement;

import axelotol.modules.module.setting.Setting;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

import java.awt.*;
import java.util.Arrays;
import java.util.Objects;
import java.util.function.Supplier;

@Getter
@Setter
public class ColorSetting extends Setting {
    public static final String CLIENT_MODE = "\u041a\u043b\u0438\u0435\u043d\u0442";
    public static final String CUSTOM_MODE = "\u043a\u0430\u0441\u0442\u043e\u043c";

    private static final int INVALID = -1;

    private float hue = 0,
            saturation = 1,
            brightness = 1,
            alpha = 1;

    private String colorMode = CUSTOM_MODE;
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private boolean clientMode;
    private int[] presets = new int[0];

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private int cachedRgb = INVALID;

    public ColorSetting(String name, String description) {
        super(name, description);
    }

    public ColorSetting value(int value) {
        setColor(value);
        return this;
    }

    public ColorSetting presets(int... presets) {
        this.presets = presets;
        return this;
    }

    public ColorSetting visible(Supplier<Boolean> visible) {
        setVisible(visible);
        return this;
    }

    private int rgb() {
        if (cachedRgb == INVALID) {
            cachedRgb = Color.HSBtoRGB(hue, saturation, brightness) & 0x00FFFFFF;
        }
        return cachedRgb;
    }

    public int getColor() {
        int alphaInt = Math.round(alpha * 255);
        if (isClientMode()) {
            return (alphaInt << 24) | (axelotol.util.theme.Palette.accent() & 0x00FFFFFF);
        }
        return (alphaInt << 24) | rgb();
    }

    public int getColorNoAlpha() {
        if (isClientMode()) {
            return axelotol.util.theme.Palette.accent() | 0xFF000000;
        }
        return rgb() | 0xFF000000;
    }

    public boolean isClientMode() {
        return clientMode;
    }

    public ColorSetting setColor(int color) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        int a = (color >> 24) & 0xFF;
        if ((color & 0xFF000000) == 0) {
            a = 255;
        }

        float[] hsb = Color.RGBtoHSB(r, g, b, null);

        boolean changed = Float.compare(hue, hsb[0]) != 0
                || Float.compare(saturation, hsb[1]) != 0
                || Float.compare(brightness, hsb[2]) != 0
                || Float.compare(alpha, a / 255f) != 0;

        hue = hsb[0];
        saturation = hsb[1];
        brightness = hsb[2];
        alpha = a / 255f;
        cachedRgb = INVALID;
        if (!defaultCaptured) defaultColor = packedCustom();
        if (changed) markDirty();
        return this;
    }

    public Color getAwtColor() {
        int color = getColor();
        return new Color(color, true);
    }

    public ColorSetting setHue(float hue) {
        float newHue = Math.max(0f, Math.min(1f, hue));
        if (Float.compare(this.hue, newHue) != 0) {
            this.hue = newHue;
            cachedRgb = INVALID;
            markDirty();
        }
        return this;
    }

    public ColorSetting setSaturation(float saturation) {
        float newSaturation = Math.max(0f, Math.min(1f, saturation));
        if (Float.compare(this.saturation, newSaturation) != 0) {
            this.saturation = newSaturation;
            cachedRgb = INVALID;
            markDirty();
        }
        return this;
    }

    public ColorSetting setBrightness(float brightness) {
        float newBrightness = Math.max(0f, Math.min(1f, brightness));
        if (Float.compare(this.brightness, newBrightness) != 0) {
            this.brightness = newBrightness;
            cachedRgb = INVALID;
            markDirty();
        }
        return this;
    }

    public ColorSetting setAlpha(float alpha) {
        float newAlpha = Math.max(0f, Math.min(1f, alpha));
        if (Float.compare(this.alpha, newAlpha) != 0) {
            this.alpha = newAlpha;
            markDirty();
        }
        return this;
    }

    public ColorSetting setColorMode(String colorMode) {
        String newColorMode = colorMode == null ? CUSTOM_MODE : colorMode;
        if (!defaultCaptured) this.defaultMode = newColorMode;
        if (!Objects.equals(this.colorMode, newColorMode)) {
            this.colorMode = newColorMode;
            clientMode = CLIENT_MODE.equalsIgnoreCase(newColorMode);
            markDirty();
        }
        return this;
    }

    public ColorSetting setPresets(int[] presets) {
        int[] newPresets = presets == null ? new int[0] : presets;
        if (!Arrays.equals(this.presets, newPresets)) {
            this.presets = newPresets;
            markDirty();
        }
        return this;
    }

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private int defaultColor = 0xFFFFFFFF;
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private String defaultMode = CUSTOM_MODE;
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private boolean defaultCaptured;

    private int packedCustom() {
        return (Math.round(alpha * 255) << 24) | rgb();
    }

    @Override
    public void captureDefault() {
        defaultColor = packedCustom();
        defaultMode = colorMode;
        defaultCaptured = true;
    }

    @Override
    public void reset() {
        if (!defaultCaptured) return;
        setColor(defaultColor);
        setColorMode(defaultMode);
    }

    @Override
    public boolean isModified() {
        if (!defaultCaptured) return false;
        if (!Objects.equals(colorMode, defaultMode)) return true;
        return !isClientMode() && packedCustom() != defaultColor;
    }
}
