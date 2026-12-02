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
import net.minecraft.particle.ParticleTypes;

import java.time.LocalTime;
import java.util.Random;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "Ambience", category = ModuleCategory.RENDER, description = "Время, погода, небо, WetWorld, метель, сакура и готовые атмосферы")
public class Ambience extends ModuleStructure {
    private static final String OFF = "Выкл";
    private static final double DAY = 24000.0;
    private static final double SMOOTHING = 0.16;

    SelectSetting preset = new SelectSetting("Атмосфера", "Готовые пресеты времени, погоды, неба, осадков и WetWorld")
            .value("Своя", "Сакура", "Метель", "Ночной неон", "Золотой закат", "Кибер-дождь", "Затмение",
                    "Кровавая луна", "Глубокий космос", "Ретро VHS", "Изумрудная аврора")
            .selected("Своя");

    SelectSetting time = new SelectSetting("Время", "Подмена времени суток на клиенте")
            .value(OFF, "Рассвет", "Полдень", "Закат", "Полночь", "Реальное")
            .selected(OFF);

    SelectSetting weather = new SelectSetting("Погода", "Подмена погоды на клиенте")
            .value(OFF, "Ясно", "Дождь", "Гроза")
            .selected(OFF);

    SelectSetting particlesMode = new SelectSetting("Осадки мира", "Красивые 3D-частицы метели или листков сакуры вокруг игрока")
            .value(OFF, "Метель", "Листья сакуры", "Метель + Сакура")
            .selected(OFF);

    SliderSettings particlesDensity = new SliderSettings("Плотность частиц", "Количество снежинок или лепестков сакуры")
            .range(0.2F, 2.0F)
            .setValue(1.0F)
            .visible(() -> !particlesMode.isSelected(OFF));

    SliderSettings particlesRadius = new SliderSettings("Радиус осадков", "Дальность спавна метели и листков сакуры вокруг игрока")
            .range(12, 48)
            .setValue(30)
            .visible(() -> !particlesMode.isSelected(OFF));

    SelectSetting sky = new SelectSetting("Небо", "Шейдер неба поверх мира")
            .value(OFF, "Аврора", "Галактика", "Синтвейв", "Затмение", "Облака", "Неон-сетка", "Кровавая луна", "Космос")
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

    MultiSelectSetting effects = new MultiSelectSetting("Эффекты", "Не-ванильные GPU пост-эффекты экрана")
            .value("Размытие скорости", "Низкое HP", "Свечение", "Виньетка", "Хроматика", "VHS / Ретро", "Лучи света", "Зернистость");

    final Random random = new Random();
    double animatedTime = 13000.0;
    boolean applyingPreset;

    public static Ambience getInstance() {
        return Instance.get(Ambience.class);
    }

    public Ambience() {
        super();
        preset.onChange(() -> applyPreset(preset.getSelected()));
        settings(
                preset,
                time, weather,
                particlesMode, particlesDensity, particlesRadius,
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
        if (overridesTime()) {
            animatedTime = wrap(animatedTime + shortest(targetTime() - animatedTime) * SMOOTHING);
        }
        spawnAtmosphereParticles();
    }

    private void spawnAtmosphereParticles() {
        if (mc.world == null || mc.player == null || mc.particleManager == null) return;
        if (particlesMode.isSelected(OFF)) return;

        boolean snow = particlesMode.isSelected("Метель") || particlesMode.isSelected("Метель + Сакура");
        boolean sakura = particlesMode.isSelected("Листья сакуры") || particlesMode.isSelected("Метель + Сакура");
        float density = particlesDensity.getValue();
        double span = particlesRadius.getValue() * 2.0;
        double areaScale = Math.max(1.0, (particlesRadius.getValue() / 16.0));

        double px = mc.player.getX();
        double py = mc.player.getY();
        double pz = mc.player.getZ();

        if (snow) {
            int count = Math.max(1, Math.round(18 * density * (float) areaScale));
            for (int i = 0; i < count; i++) {
                double x = px + (random.nextDouble() - 0.5) * span;
                double y = py - 2.0 + random.nextDouble() * 18.0;
                double z = pz + (random.nextDouble() - 0.5) * span;
                double vx = 0.14 + random.nextDouble() * 0.08;
                double vy = -0.05 - random.nextDouble() * 0.05;
                double vz = 0.08 + random.nextDouble() * 0.06;
                mc.particleManager.addParticle(ParticleTypes.SNOWFLAKE, x, y, z, vx, vy, vz);
            }
        }
        if (sakura) {
            int count = Math.max(1, Math.round(9 * density * (float) areaScale));
            for (int i = 0; i < count; i++) {
                double x = px + (random.nextDouble() - 0.5) * span;
                double y = py + 1.0 + random.nextDouble() * 16.0;
                double z = pz + (random.nextDouble() - 0.5) * span;
                double vx = 0.03 + (random.nextDouble() - 0.5) * 0.04;
                double vy = -0.02 - random.nextDouble() * 0.02;
                double vz = 0.02 + (random.nextDouble() - 0.5) * 0.04;
                mc.particleManager.addParticle(ParticleTypes.CHERRY_LEAVES, x, y, z, vx, vy, vz);
            }
        }
    }

    private void applyPreset(String name) {
        if (applyingPreset || "Своя".equals(name)) return;
        applyingPreset = true;
        try {
            switch (name) {
                case "Сакура" -> {
                    time.selected("Рассвет");
                    weather.selected("Ясно");
                    particlesMode.selected("Листья сакуры");
                    particlesDensity.setValue(1.1F);
                    sky.selected("Облака");
                    skyColor.setColor(0xFFFF9EC7);
                    skyStrength.setValue(0.55F);
                    skySpeed.setValue(0.9F);
                    wetWorld.setValue(false);
                    fog.setValue(true);
                    fogColor.setColor(0xFFFFC4DC);
                    fogRange.setValue(180F);
                    atmoGlow.setValue(0.55F);
                    saturation.setValue(1.15F);
                }
                case "Метель" -> {
                    time.selected("Полночь");
                    weather.selected("Дождь");
                    particlesMode.selected("Метель");
                    particlesDensity.setValue(1.4F);
                    sky.selected("Аврора");
                    skyColor.setColor(0xFF9AD8FF);
                    skyStrength.setValue(0.75F);
                    skySpeed.setValue(1.2F);
                    wetWorld.setValue(false);
                    fog.setValue(true);
                    fogColor.setColor(0xFFD6EAFF);
                    fogRange.setValue(85F);
                    atmoGlow.setValue(0.45F);
                    saturation.setValue(0.90F);
                }
                case "Ночной неон" -> {
                    time.selected("Полночь");
                    weather.selected("Дождь");
                    particlesMode.selected(OFF);
                    sky.selected("Галактика");
                    skyColor.setColor(0xFF7B5CFF);
                    skyStrength.setValue(0.90F);
                    skySpeed.setValue(1.0F);
                    wetWorld.setValue(true);
                    wetIntensity.setValue(0.75F);
                    wetPuddles.setValue(0.65F);
                    wetRipples.setValue(true);
                    wetTint.setColor(0xFFA86BFF);
                    fog.setValue(true);
                    fogColor.setColor(0xFF282048);
                    fogRange.setValue(150F);
                    atmoGlow.setValue(0.45F);
                    saturation.setValue(1.20F);
                }
                case "Золотой закат" -> {
                    time.selected("Закат");
                    weather.selected("Ясно");
                    particlesMode.selected(OFF);
                    sky.selected("Облака");
                    skyColor.setColor(0xFFFF944D);
                    skyStrength.setValue(0.60F);
                    skySpeed.setValue(0.85F);
                    wetWorld.setValue(false);
                    fog.setValue(true);
                    fogColor.setColor(0xFFFFB07A);
                    fogRange.setValue(210F);
                    atmoGlow.setValue(0.65F);
                    saturation.setValue(1.18F);
                }
                case "Кибер-дождь" -> {
                    time.selected("Полночь");
                    weather.selected("Гроза");
                    particlesMode.selected(OFF);
                    sky.selected("Синтвейв");
                    skyColor.setColor(0xFFFF3E9D);
                    skyStrength.setValue(0.85F);
                    skySpeed.setValue(1.1F);
                    wetWorld.setValue(true);
                    wetIntensity.setValue(0.85F);
                    wetPuddles.setValue(0.75F);
                    wetRipples.setValue(true);
                    wetTint.setColor(0xFFFF4DA6);
                    fog.setValue(true);
                    fogColor.setColor(0xFF20183A);
                    fogRange.setValue(130F);
                    atmoGlow.setValue(0.50F);
                    saturation.setValue(1.25F);
                }
                case "Затмение" -> {
                    time.selected("Полночь");
                    weather.selected("Ясно");
                    particlesMode.selected(OFF);
                    sky.selected("Затмение");
                    skyColor.setColor(0xFFFF8833);
                    skyStrength.setValue(0.95F);
                    skySpeed.setValue(1.0F);
                    wetWorld.setValue(false);
                    fog.setValue(true);
                    fogColor.setColor(0xFF14101C);
                    fogRange.setValue(140F);
                    atmoGlow.setValue(0.40F);
                    saturation.setValue(1.10F);
                    effects.selected("Виньетка", "Зернистость");
                }
                case "Кровавая луна" -> {
                    time.selected("Полночь");
                    weather.selected("Ясно");
                    particlesMode.selected(OFF);
                    sky.selected("Кровавая луна");
                    skyColor.setColor(0xFFFF2A45);
                    skyStrength.setValue(0.95F);
                    skySpeed.setValue(1.0F);
                    wetWorld.setValue(true);
                    wetIntensity.setValue(0.55F);
                    wetPuddles.setValue(0.45F);
                    wetRipples.setValue(false);
                    wetTint.setColor(0xFFFF3855);
                    fog.setValue(true);
                    fogColor.setColor(0xFF420A14);
                    fogRange.setValue(120F);
                    atmoGlow.setValue(0.55F);
                    saturation.setValue(1.18F);
                    effects.selected("Свечение", "Виньетка", "Зернистость");
                }
                case "Глубокий космос" -> {
                    time.selected("Полночь");
                    weather.selected("Ясно");
                    particlesMode.selected(OFF);
                    sky.selected("Космос");
                    skyColor.setColor(0xFF7E4DFF);
                    skyStrength.setValue(1.0F);
                    skySpeed.setValue(0.85F);
                    wetWorld.setValue(false);
                    fog.setValue(true);
                    fogColor.setColor(0xFF1A1238);
                    fogRange.setValue(190F);
                    atmoGlow.setValue(0.50F);
                    saturation.setValue(1.22F);
                    effects.selected("Свечение", "Лучи света");
                }
                case "Ретро VHS" -> {
                    time.selected("Закат");
                    weather.selected("Ясно");
                    particlesMode.selected(OFF);
                    sky.selected("Синтвейв");
                    skyColor.setColor(0xFFFF4090);
                    skyStrength.setValue(0.90F);
                    skySpeed.setValue(1.05F);
                    wetWorld.setValue(false);
                    fog.setValue(true);
                    fogColor.setColor(0xFF3E1C4A);
                    fogRange.setValue(150F);
                    atmoGlow.setValue(0.45F);
                    saturation.setValue(1.25F);
                    effects.selected("VHS / Ретро", "Хроматика", "Виньетка", "Зернистость");
                }
                case "Изумрудная аврора" -> {
                    time.selected("Полночь");
                    weather.selected("Ясно");
                    particlesMode.selected("Метель");
                    particlesDensity.setValue(0.75F);
                    particlesRadius.setValue(32F);
                    sky.selected("Аврора");
                    skyColor.setColor(0xFF28F0A0);
                    skyStrength.setValue(0.95F);
                    skySpeed.setValue(1.15F);
                    wetWorld.setValue(false);
                    fog.setValue(true);
                    fogColor.setColor(0xFF143C38);
                    fogRange.setValue(140F);
                    atmoGlow.setValue(0.55F);
                    saturation.setValue(1.16F);
                    effects.selected("Свечение", "Лучи света");
                }
            }
            animatedTime = targetTime();
        } finally {
            applyingPreset = false;
        }
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.world == null) return;
        int flags = 0;
        if (effects.isSelected("Размытие скорости")) flags |= 1;
        if (effects.isSelected("Низкое HP")) flags |= 2;
        if (effects.isSelected("Свечение")) flags |= 4;
        if (wetWorld.isValue()) flags |= 8;
        if (effects.isSelected("Виньетка")) flags |= 16;
        if (effects.isSelected("Хроматика")) flags |= 32;
        if (effects.isSelected("VHS / Ретро")) flags |= 64;
        if (effects.isSelected("Лучи света")) flags |= 128;
        if (effects.isSelected("Зернистость")) flags |= 256;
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
            case "Неон-сетка" -> 5f;
            case "Кровавая луна" -> 6f;
            case "Космос" -> 7f;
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
