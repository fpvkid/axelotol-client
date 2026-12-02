package axelotol.screens.clickgui.impl.preview;

import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import net.minecraft.client.gui.DrawContext;

public final class AmbiencePreview implements SettingPreview {
    private final PreviewTabs tabs = new PreviewTabs("Небо", "WetWorld", "Атмосфера");

    @Override
    public String title() {
        return "Превью атмосферы и WetWorld";
    }

    @Override
    public float height(GuiLayout g) {
        return g.scaled(124f);
    }

    @Override
    public boolean click(float mouseX, float mouseY, int button, float w, float h, GuiLayout g) {
        return tabs.click(mouseX, mouseY, button, w, h, g);
    }

    @Override
    public void render(DrawContext context, ModuleStructure module, float x, float y, float w, float h,
                       float mouseX, float mouseY, int alpha, GuiLayout g) {
        PreviewStage.scene(x, y, w, h, alpha, g);
        float sceneH = h - tabs.height(g);
        float sx = x + g.scaled(2f);
        float sy = y + g.scaled(2f);
        float sw = w - g.scaled(4f);
        float sh = sceneH - g.scaled(2f);

        SelectSetting time = SettingPreviews.select(module, "Время");
        SelectSetting weather = SettingPreviews.select(module, "Погода");
        SelectSetting sky = SettingPreviews.select(module, "Небо");
        ColorSetting skyColor = SettingPreviews.color(module, "Цвет");
        SliderSettings skyStrength = SettingPreviews.slider(module, "Сила");
        SliderSettings skySpeed = SettingPreviews.slider(module, "Скорость неба");

        BooleanSetting wetWorld = SettingPreviews.bool(module, "WetWorld");
        SliderSettings wetIntensity = SettingPreviews.slider(module, "Влажность");
        SliderSettings wetPuddles = SettingPreviews.slider(module, "Лужи");
        BooleanSetting wetRipples = SettingPreviews.bool(module, "Капли на воде");
        ColorSetting wetTint = SettingPreviews.color(module, "Оттенок бликов");

        BooleanSetting fog = SettingPreviews.bool(module, "Туман");
        ColorSetting fogColor = SettingPreviews.color(module, "Цвет тумана");
        SliderSettings fogRange = SettingPreviews.slider(module, "Дальность");
        SliderSettings atmoGlow = SettingPreviews.slider(module, "Атмосферный свет");

        String timeSel = time == null ? "Выкл" : time.getSelected();
        String weatherSel = weather == null ? "Выкл" : weather.getSelected();
        String skySel = sky == null ? "Выкл" : sky.getSelected();
        int skyCol = SettingPreviews.opaqueOf(skyColor, 0xFF5AA9FF);
        float skyStr = SettingPreviews.value(skyStrength, 0.85f);
        float speed = Math.max(0.2f, SettingPreviews.value(skySpeed, 1.0f));
        boolean wetOn = wetWorld != null && wetWorld.isValue();
        float wetInt = SettingPreviews.value(wetIntensity, 0.65f);
        float puddles = SettingPreviews.value(wetPuddles, 0.55f);
        boolean ripples = wetRipples == null || wetRipples.isValue();
        int wetCol = SettingPreviews.opaqueOf(wetTint, 0xFF88CCFF);
        boolean fogOn = fog != null && fog.isValue();
        int fogCol = SettingPreviews.opaqueOf(fogColor, 0xFF9AC4FF);
        float fogRng = SettingPreviews.value(fogRange, 160f);
        float glow = SettingPreviews.value(atmoGlow, 0.30f);

        float t = ((System.currentTimeMillis() % 600_000L) / 1000f) * speed;
        int tab = tabs.selected();

        Ui.clipStart(sx, sy, sw, sh);

        // Sky backdrop based on time + custom sky shader
        int topCol = skyTopForTime(timeSel);
        int horizonCol = skyHorizonForTime(timeSel);
        if (!"Выкл".equals(skySel)) {
            topCol = UiTheme.mix(topCol, UiTheme.mix(0xFF0A1024, skyCol, 0.45f), skyStr * 0.85f);
            horizonCol = UiTheme.mix(horizonCol, skyCol, skyStr * 0.72f);
        }

        int bands = 8;
        float bandH = (sh * 0.68f) / bands;
        for (int i = 0; i < bands; i++) {
            float k = i / (float) (bands - 1);
            int c = UiTheme.alpha(UiTheme.mix(topCol, horizonCol, k), alpha);
            Ui.fill(sx, sy + i * bandH, sw, bandH + 1f, 0f, c);
        }

        // Animated sky style details
        if ("Аврора".equals(skySel)) {
            for (int i = 0; i < 3; i++) {
                float waveY = sy + sh * (0.14f + i * 0.11f) + (float) Math.sin(t * 1.4f + i * 1.7f) * g.scaled(3.5f);
                int c = UiTheme.alpha(UiTheme.mix(0xFF22E588, skyCol, i * 0.3f), (int) (alpha * 0.42f * skyStr));
                Ui.fill(sx + sw * 0.08f, waveY, sw * 0.84f, g.scaled(4.5f), g.scaled(2f), c);
            }
        } else if ("Галактика".equals(skySel) || "Полночь".equals(timeSel)) {
            for (int i = 0; i < 14; i++) {
                float px = sx + ((i * 37 + 13) % 97) / 97f * sw;
                float py = sy + ((i * 23 + 7) % 53) / 53f * (sh * 0.56f);
                float tw = 0.45f + 0.55f * (float) Math.sin(t * 2.2f + i);
                Ui.fill(px, py, g.scaled(1.4f), g.scaled(1.4f), g.scaled(0.7f),
                        UiTheme.alpha(0xFFEAF4FF, (int) (alpha * tw * 0.85f)));
            }
        } else if ("Синтвейв".equals(skySel)) {
            float sunR = g.scaled(12f);
            float sunX = sx + sw * 0.5f - sunR;
            float sunY = sy + sh * 0.34f;
            Ui.fill(sunX, sunY, sunR * 2f, sunR * 2f, sunR, UiTheme.alpha(0xFFFF6E4A, (int) (alpha * 0.85f)));
        } else if ("Затмение".equals(skySel)) {
            float sunR = g.scaled(11f);
            float sunX = sx + sw * 0.5f - sunR;
            float sunY = sy + sh * 0.22f;
            Ui.fill(sunX - g.scaled(2f), sunY - g.scaled(2f), (sunR + g.scaled(2f)) * 2f, (sunR + g.scaled(2f)) * 2f,
                    sunR + g.scaled(2f), UiTheme.alpha(skyCol, (int) (alpha * 0.6f)));
            Ui.fill(sunX, sunY, sunR * 2f, sunR * 2f, sunR, UiTheme.alpha(0xFF06070D, alpha));
        } else if ("Облака".equals(skySel)) {
            for (int i = 0; i < 4; i++) {
                float cx = sx + (((t * 14f + i * 52f) % (sw + 40f)) - 20f);
                float cy = sy + g.scaled(8f + i * 7f);
                Ui.fill(cx, cy, g.scaled(26f), g.scaled(6f), g.scaled(3f),
                        UiTheme.alpha(0xFFF2F6FF, (int) (alpha * 0.48f * skyStr)));
            }
        }

        // Ground plane (shows WetWorld puddles + ripples!)
        float groundY = sy + sh * 0.64f;
        float groundH = sh - (groundY - sy);
        int baseGround = wetOn ? UiTheme.mix(0xFF1F2733, 0xFF0E141D, wetInt * 0.65f) : 0xFF28323D;
        Ui.fill(sx, groundY, sw, groundH, 0f, UiTheme.alpha(baseGround, alpha));

        if (wetOn || tab == 1) {
            float effWet = wetOn ? wetInt : 0.45f;
            float effPuddle = wetOn ? puddles : 0.45f;
            int puddleCount = 3;
            for (int i = 0; i < puddleCount; i++) {
                float pw = sw * (0.20f + effPuddle * 0.14f);
                float ph = g.scaled(5.5f + effPuddle * 3.5f);
                float px = sx + sw * (0.12f + i * 0.28f);
                float py = groundY + g.scaled(5f + (i % 2) * 8f);
                int pCol = UiTheme.mix(horizonCol, wetCol, 0.55f);
                Ui.fill(px, py, pw, ph, ph * 0.5f, UiTheme.alpha(pCol, (int) (alpha * 0.65f * effWet)));
                if (ripples) {
                    float phase = (t * 0.9f + i * 0.37f) % 1.0f;
                    float rw = pw * (0.25f + phase * 0.65f);
                    float rh = ph * (0.30f + phase * 0.60f);
                    Ui.fill(px + (pw - rw) * 0.5f, py + (ph - rh) * 0.5f, rw, rh, rh * 0.5f,
                            UiTheme.alpha(0xFFFFFFFF, (int) (alpha * (1f - phase) * 0.45f * effWet)));
                }
            }
        }

        // Horizon atmospheric glow & Fog band
        if (glow > 0.01f) {
            Ui.fill(sx, groundY - g.scaled(8f), sw, g.scaled(16f), 0f,
                    UiTheme.alpha(UiTheme.mix(skyCol, wetCol, 0.3f), (int) (alpha * glow * 0.36f)));
        }
        if (fogOn || tab == 2) {
            float fogAlpha = fogOn ? Math.max(0.18f, Math.min(0.75f, 120f / Math.max(32f, fogRng))) : 0.22f;
            Ui.fill(sx, groundY - g.scaled(10f), sw, g.scaled(18f), 0f,
                    UiTheme.alpha(fogCol, (int) (alpha * fogAlpha)));
        }

        // Rain / Thunder streaks
        if ("Дождь".equals(weatherSel) || "Гроза".equals(weatherSel)) {
            int drops = "Гроза".equals(weatherSel) ? 16 : 10;
            for (int i = 0; i < drops; i++) {
                float dx = sx + ((i * 29 + (int) (t * 25f)) % (int) Math.max(1f, sw));
                float dy = sy + (((t * 110f + i * 19f)) % Math.max(1f, sh - g.scaled(6f)));
                Ui.fill(dx, dy, g.scaled(0.9f), g.scaled(5.5f), 0f, UiTheme.alpha(0xFF9AC8FF, (int) (alpha * 0.55f)));
            }
        }

        // Top-left live badge
        String badge = switch (tab) {
            case 1 -> wetOn ? String.format("WetWorld %.0f%%", wetInt * 100f) : "WetWorld выкл";
            case 2 -> (fogOn ? "Туман " + Math.round(fogRng) + "м" : "Без тумана")
                    + " • Свет " + Math.round(glow * 100f) + "%";
            default -> "Время: " + timeSel + " • Небо: " + skySel;
        };
        Ui.textClipRow(badge, sx + g.scaled(5f), sy + g.scaled(3f), g.scaled(10f), sw - g.scaled(10f),
                g.scaled(4.8f), UiTheme.alpha(0xFFFFFFFF, (int) (alpha * 0.92f)));

        Ui.clipEnd();
        tabs.render(x, y, w, h, mouseX, mouseY, alpha, g);
    }

    private static int skyTopForTime(String time) {
        return switch (time) {
            case "Рассвет" -> 0xFF3E4E7A;
            case "Полдень" -> 0xFF3A7BD5;
            case "Закат" -> 0xFF3D2856;
            case "Полночь" -> 0xFF090E1C;
            default -> 0xFF2B4C7E;
        };
    }

    private static int skyHorizonForTime(String time) {
        return switch (time) {
            case "Рассвет" -> 0xFFF29F67;
            case "Полдень" -> 0xFF8CC5FF;
            case "Закат" -> 0xFFE86A58;
            case "Полночь" -> 0xFF1A2540;
            default -> 0xFF6B93C4;
        };
    }
}
