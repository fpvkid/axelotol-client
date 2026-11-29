package axelotol.util.theme;

import java.awt.Color;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ThemePresets {
    public static final String CUSTOM = "Custom";
    public static final String OBSIDIAN = "Obsidian";
    public static final String MICA = "Mica";
    public static final String BASALT = "Basalt";
    public static final String FJORD = "Fjord";
    public static final String HEATHER = "Heather";
    public static final String CINDER = "Cinder";
    public static final String OLIVE = "Olive";
    public static final String CHALK = "Chalk";
    public static final String LINEN = "Linen";
    public static final String OPAL = "Opal";
    public static final String SAKURA = "Sakura";
    public static final String CYBERPUNK = "Cyberpunk";
    public static final String CRIMSON = "Crimson";
    public static final String EMERALD = "Emerald";
    public static final String AMBER = "Amber";
    public static final String NEBULA = "Nebula";
    public static final String PEARL = "Pearl";
    private static final Map<String, Preset> PRESETS = new LinkedHashMap<>();

    static {
        PRESETS.put(MICA, new Preset(
                0xFF91B9EC, 0xFFB7CDF0, 0xFF1C232D, 0xFF293440,
                0xFF6B7B90, 0xFFF2F5FA, 0xFFB2BECE));
        PRESETS.put(BASALT, new Preset(
                0xFFD7BA94, 0xFFE7D3B6, 0xFF25231F, 0xFF343029,
                0xFF817466, 0xFFF7F2E9, 0xFFC4B9A8));
        PRESETS.put(FJORD, new Preset(
                0xFF87CBCD, 0xFFB0E0DA, 0xFF18282C, 0xFF23383D,
                0xFF63858B, 0xFFECF6F5, 0xFFA9C2C5));
        PRESETS.put(HEATHER, new Preset(
                0xFFC6ADEC, 0xFFDDCAF5, 0xFF282231, 0xFF372E42,
                0xFF877599, 0xFFF5EFFB, 0xFFC4B6D2));
        PRESETS.put(CINDER, new Preset(
                0xFFE9AA9F, 0xFFF3C7B7, 0xFF2A2123, 0xFF3B2E30,
                0xFF977570, 0xFFFAF0ED, 0xFFD0B6B1));
        PRESETS.put(OLIVE, new Preset(
                0xFFBECD98, 0xFFD8E0B8, 0xFF25291F, 0xFF343A2B,
                0xFF7C8668, 0xFFF2F6E8, 0xFFBCC5AC));
        PRESETS.put(CHALK, new Preset(
                0xFF245EA8, 0xFF437CB9, 0xFFECF0F5, 0xFFFAFCFF,
                0xFFA4B1C2, 0xFF1D2A3A, 0xFF53647A));
        PRESETS.put(LINEN, new Preset(
                0xFF855932, 0xFFA67A4C, 0xFFF1ECE3, 0xFFFFFCF5,
                0xFFB8A993, 0xFF352A1F, 0xFF74624E));
        PRESETS.put(OPAL, new Preset(
                0xFF216F63, 0xFF388C7C, 0xFFE8F0EC, 0xFFF7FCF9,
                0xFF9FB9B1, 0xFF20352F, 0xFF4F6F65));
        PRESETS.put(OBSIDIAN, new Preset(
                new Color(236, 236, 242).getRGB(),
                new Color(150, 150, 162).getRGB(),
                new Color(4, 4, 5).getRGB(),
                new Color(11, 11, 13).getRGB(),
                new Color(64, 64, 72, 120).getRGB(),
                new Color(250, 250, 252).getRGB(),
                new Color(128, 128, 138).getRGB()
        ));
        PRESETS.put(SAKURA, new Preset(
                0xFFFF85B3, 0xFFFFB8D2, 0xFF1F1924, 0xFF2D2435,
                0xFF8A6880, 0xFFFDF0F6, 0xFFD4B5C6));
        PRESETS.put(CYBERPUNK, new Preset(
                0xFF00F0FF, 0xFF7AF8FF, 0xFF111622, 0xFF1B2336,
                0xFF496B8A, 0xFFECF9FF, 0xFF9AC0D8));
        PRESETS.put(CRIMSON, new Preset(
                0xFFFF4D6D, 0xFFFF8FA3, 0xFF1A1215, 0xFF291C21,
                0xFF85525E, 0xFFFFF0F3, 0xFFD1A7B0));
        PRESETS.put(EMERALD, new Preset(
                0xFF38E595, 0xFF88F4BF, 0xFF13211B, 0xFF1D3128,
                0xFF53826D, 0xFFEBFAF2, 0xFFA2C9B6));
        PRESETS.put(AMBER, new Preset(
                0xFFFFB74D, 0xFFFFD584, 0xFF211C15, 0xFF30291F,
                0xFF8A7557, 0xFFFFF7EB, 0xFFCFC0A8));
        PRESETS.put(NEBULA, new Preset(
                0xFF9D7BFF, 0xFFC8B6FF, 0xFF151426, 0xFF211F3A,
                0xFF66609B, 0xFFF2F0FF, 0xFFB3AEE0));
        PRESETS.put(PEARL, new Preset(
                0xFF5B46D9, 0xFF7E6BE6, 0xFFF2EFFA, 0xFFFCFAFF,
                0xFFB2A9CC, 0xFF221C38, 0xFF615882));
        PRESETS.put(CUSTOM, null);
    }

    private ThemePresets() {}

    public static String[] names() {
        return PRESETS.keySet().toArray(String[]::new);
    }

    public static Preset get(String name) {
        return PRESETS.get(name);
    }

    public static String resolve(String name) {
        return PRESETS.containsKey(name) ? name : MICA;
    }

    public static boolean isCustom(String name) {
        return name == null || CUSTOM.equals(name);
    }

    public record Preset(int accent, int accentSoft, int surface, int surfaceVariant,
                         int outline, int textPrimary, int textMuted) {
        public boolean isLight() {
            return (0.2126f * (surface >> 16 & 0xFF) + 0.7152f * (surface >> 8 & 0xFF) + 0.0722f * (surface & 0xFF)) / 255f > 0.5f;
        }
    }
}
