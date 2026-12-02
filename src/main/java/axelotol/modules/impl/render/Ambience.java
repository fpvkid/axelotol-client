package axelotol.modules.impl.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.render.shader.AtmosphereRenderer;

import java.time.LocalTime;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "Ambience", category = ModuleCategory.RENDER, description = "Время, погода, небо и туман мира")
public class Ambience extends ModuleStructure {
    private static final String OFF = "Выкл";
    private static final double DAY = 24000.0;
    private static final double SMOOTHING = 0.16;

    SelectSetting time = new SelectSetting("Время", "Подмена времени суток на клиенте")
            .value(OFF, "Рассвет", "Полдень", "Закат", "Полночь", "Реальное")
            .selected(OFF);

    SelectSetting weather = new SelectSetting("Погода", "Подмена погоды на клиенте")
            .value(OFF, "Ясно", "Дождь", "Гроза")
            .selected(OFF);

    SelectSetting sky = new SelectSetting("Небо", "Шейдер неба поверх мира")
            .value(OFF, "Аврора", "Галактика", "Синтвейв", "Затмение", "Облака")
            .selected(OFF);

    ColorSetting skyColor = new ColorSetting("Цвет", "Основной оттенок шейдера")
            .value(0xFF5AA9FF)
            .visible(this::skyOn);

    SliderSettings skyStrength = new SliderSettings("Сила", "Насколько шейдер перекрывает небо")
            .range(0.1F, 1.0F)
            .setValue(0.85F)
            .visible(this::skyOn);

    SliderSettings skySpeed = new SliderSettings("Скорость неба", "Скорость анимации шейдера неба")
            .range(0.2F, 2.5F)
            .setValue(1.0F)
            .visible(this::skyOn);

    BooleanSetting wetWorld = new BooleanSetting("WetWorld", "Эффект мокрого мира: лужи, глянец и капли на земле")
            .setValue(false);

    SliderSettings wetIntensity = new SliderSettings("Влажность", "Насыщенность мокрого блеска и отражений")
            .range(0.1F, 1.0F)
            .setValue(0.65F)
            .visible(() -> wetWorld.isValue());

    SliderSettings wetPuddles = new SliderSettings("Лужи", "Размер и количество луж на поверхностях")
            .range(0.1F, 1.0F)
            .setValue(0.55F)
            .visible(() -> wetWorld.isValue());

    BooleanSetting wetRipples = new BooleanSetting("Капли на воде", "Анимированные круги от дождя в лужах")
            .setValue(true)
            .visible(() -> wetWorld.isValue());

    ColorSetting wetTint = new ColorSetting("Оттенок бликов", "Цвет отражений и влажного блеска")
            .value(0xFF88CCFF)
            .visible(() -> wetWorld.isValue());

    BooleanSetting fog = new BooleanSetting("Туман", "Свой туман")
            .setValue(false);

    ColorSetting fogColor = new ColorSetting("Цвет тумана", "Оттенок тумана")
            .value(0xFF9AC4FF)
            .visible(() -> fog.isValue());

    SliderSettings fogRange = new SliderSettings("Дальность", "Дистанция полного тумана в блоках")
            .range(32, 512)
            .setValue(160)
            .visible(() -> fog.isValue());

    SliderSettings atmoGlow = new SliderSettings("Атмосферный свет", "Мягкое свечение горизонта и атмосферы")
            .range(0.0F, 1.0F)
            .setValue(0.30F);

    SliderSettings saturation = new SliderSettings("Насыщенность", "Контраст и сочность красок мира")
            .range(0.6F, 1.6F)
            .setValue(1.05F);

    MultiSelectSetting effects = new MultiSelectSetting("Эффекты", "Пост-эффекты экрана")
            .value("Размытие скорости", "Низкое HP", "Свечение");

    double animatedTime = 13000.0;

    public static Ambience getInstance() {
        return Instance.get(Ambience.class);
    }

    public Ambience() {
        super();
        settings(
                time, weather,
                sky, skyColor, skyStrength, skySpeed,
                wetWorld, wetIntensity, wetPuddles, wetRipples, wetTint,
                fog, fogColor, fogRange,
                atmoGlow, saturation,
                effects
        );
    }

    @Override
    public void activate() {
        animatedTime = targetTime();
    }

    @Override
    public void deactivate() {
        if (mc.world != null) {
            mc.world.setRainGradient(mc.world.getLevelProperties().isRaining() ? 1.0f : 0.0f);
            mc.world.setThunderGradient(mc.world.getLevelProperties().isThundering() ? 1.0f : 0.0f);
        }
        AtmosphereRenderer.getInstance().invalidate();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        animatedTime = targetTime();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (!overridesTime()) return;
        animatedTime = wrap(animatedTime + shortest(targetTime() - animatedTime) * SMOOTHING);
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.world == null) return;
        int flags = 0;
        if (effects.isSelected("Размытие скорости")) flags |= 1;
        if (effects.isSelected("Низкое HP")) flags |= 2;
        if (effects.isSelected("Свечение")) flags |= 4;
        if (wetWorld.isValue()) flags |= 8;
        boolean skyOn = skyOn();
        boolean hasAtmo = atmoGlow.getValue() > 0.01f || Math.abs(saturation.getValue() - 1.0f) > 0.01f;
        if (!skyOn && flags == 0 && !hasAtmo) return;
        AtmosphereRenderer.getInstance().render(
                skyColor.getColorNoAlpha(),
                skyOn ? skyStrength.getValue() : 0f,
                0f,
                skyOn ? skyStyle() : -1f,
                0f,
                skySpeed.getValue(),
                flags,
                wetWorld.isValue() ? wetIntensity.getValue() : 0f,
                wetPuddles.getValue(),
                wetRipples.isValue(),
                atmoGlow.getValue(),
                wetTint.getColorNoAlpha(),
                saturation.getValue()
        );
    }

    public boolean overridesTime() {
        return !time.isSelected(OFF);
    }

    public long getCustomTime() {
        return (long) animatedTime;
    }

    public boolean overridesWeather() {
        return !weather.isSelected(OFF);
    }

    public float getRainGradient() {
        return weather.isSelected("Дождь") || weather.isSelected("Гроза") ? 1.0f : 0.0f;
    }

    public float getThunderGradient() {
        return weather.isSelected("Гроза") ? 1.0f : 0.0f;
    }

    public boolean overridesFog() {
        return isState() && fog.isValue();
    }

    public int getFogColor() {
        return fogColor.getColorNoAlpha();
    }

    public float getFogStrength() {
        return 0.8f;
    }

    public float getFogStart() {
        return fogRange.getValue() * 0.15f;
    }

    public float getFogEnd() {
        return fogRange.getValue();
    }

    private boolean skyOn() {
        return !sky.isSelected(OFF);
    }

    private float skyStyle() {
        return switch (sky.getSelected()) {
            case "Галактика" -> 1f;
            case "Синтвейв" -> 2f;
            case "Затмение" -> 3f;
            case "Облака" -> 4f;
            default -> 0f;
        };
    }

    private double targetTime() {
        return switch (time.getSelected()) {
            case "Рассвет" -> 23000.0;
            case "Полдень" -> 6000.0;
            case "Закат" -> 12800.0;
            case "Полночь" -> 18000.0;
            case "Реальное" -> realTime();
            default -> animatedTime;
        };
    }

    private double realTime() {
        LocalTime now = LocalTime.now();
        double hours = now.getHour() + now.getMinute() / 60.0 + now.getSecond() / 3600.0;
        if (hours >= 6.0 && hours < 21.0) return wrap(23000.0 + (hours - 6.0) / 15.0 * 13000.0);
        double sinceSunset = hours >= 21.0 ? hours - 21.0 : hours + 3.0;
        return wrap(12000.0 + sinceSunset / 9.0 * 11000.0);
    }

    private static double wrap(double ticks) {
        double wrapped = ticks % DAY;
        return wrapped < 0 ? wrapped + DAY : wrapped;
    }

    private static double shortest(double delta) {
        if (delta > DAY / 2) return delta - DAY;
        if (delta < -DAY / 2) return delta + DAY;
        return delta;
    }
}
