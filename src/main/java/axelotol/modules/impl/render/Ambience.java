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
import axelotol.modules.module.setting.implement.GroupSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.ColorUtil;
import axelotol.util.Instance;
import axelotol.util.render.Render3D;
import axelotol.util.render.shader.AtmosphereRenderer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

import java.time.LocalTime;
import java.util.Random;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "Ambience", category = ModuleCategory.RENDER, description = "Время, погода, небо, WetWorld, метель, дюна, листья на ветру и готовые атмосферы")
public class Ambience extends ModuleStructure {
    private static final String OFF = "Выкл";
    private static final double DAY = 24000.0;
    private static final double SMOOTHING = 0.16;
    private static final int MAX_WIND_PARTICLES = 1800;
    private static final int MAX_RAIN_DROPS = 320;
    private static final int MAX_SPLASHES = 72;

    SelectSetting preset = new SelectSetting("Атмосфера", "Готовые пресеты времени, погоды, неба, осадков и WetWorld")
            .value("Своя", "Дюна", "Метель", "Ветряно", "Сакура", "Ночной неон", "Золотой закат", "Кибер-дождь", "Затмение",
                    "Кровавая луна", "Глубокий космос", "Ретро VHS", "Изумрудная аврора")
            .selected("Своя");

    SelectSetting time = new SelectSetting("Время", "Подмена времени суток на клиенте")
            .value(OFF, "Рассвет", "Полдень", "Закат", "Полночь", "Реальное")
            .selected(OFF);

    SelectSetting weather = new SelectSetting("Погода", "Подмена погоды на клиенте")
            .value(OFF, "Ясно", "Дождь", "Гроза")
            .selected(OFF);

    SelectSetting particlesMode = new SelectSetting("Осадки мира", "Не-ванильные 3D-частицы с ветром: метель, листья, песчаная буря")
            .value(OFF, "Метель", "Листья сакуры", "Ветряно", "Песчаная буря", "Метель + Сакура")
            .selected(OFF);

    SliderSettings particlesDensity = new SliderSettings("Плотность частиц", "Количество частиц в воздухе")
            .range(0.2F, 4.0F)
            .setValue(1.25F)
            .visible(() -> !particlesMode.isSelected(OFF));

    SliderSettings particlesRadius = new SliderSettings("Радиус осадков", "Дальность спавна частиц вокруг игрока")
            .range(12, 48)
            .setValue(30)
            .visible(() -> !particlesMode.isSelected(OFF));

    SliderSettings windPower = new SliderSettings("Сила ветра", "Скорость и наклон порывов ветра")
            .range(0.0F, 2.5F)
            .setValue(1.25F)
            .visible(() -> !particlesMode.isSelected(OFF));

    SelectSetting sky = new SelectSetting("Небо", "Шейдер неба поверх мира")
            .value(OFF, "Аврора", "Галактика", "Синтвейв", "Затмение", "Облака", "Неон-сетка", "Кровавая луна", "Космос", "Чёрная дыра", "Энд-лучи", "Звездопад")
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

    SliderSettings bloom = new SliderSettings("Блум", "Мягкое HDR-свечение света, неба и частиц")
            .range(0.0F, 1.5F)
            .setValue(0.35F);

    SliderSettings atmoGlow = new SliderSettings("Атмосферный свет", "Мягкое свечение горизонта и атмосферы")
            .range(0.0F, 1.0F)
            .setValue(0.30F);

    SliderSettings saturation = new SliderSettings("Насыщенность", "Контраст и сочность красок мира")
            .range(0.6F, 1.6F)
            .setValue(1.05F);

    MultiSelectSetting effects = new MultiSelectSetting("Эффекты", "Не-ванильные GPU пост-эффекты экрана")
            .value("Размытие скорости", "Низкое HP", "Виньетка", "Хроматика", "VHS / Ретро", "Лучи света", "Зернистость");

    final GroupSetting worldGroup = new GroupSetting("Мир и Небо", "Время, погода и шейдер неба").setValue(true);
    final GroupSetting windGroup = new GroupSetting("Осадки и Ветер", "Метель, сакура, листья и песчаная буря").setValue(false);
    final GroupSetting wetFogGroup = new GroupSetting("WetWorld и Туман", "Мокрые лужи, отражения и туман").setValue(false);
    final GroupSetting fxGroup = new GroupSetting("Блум и Эффекты", "HDR Блум, свет и фильтры экрана").setValue(true);

    final Random random = new Random();
    final WindParticle[] windPool = new WindParticle[MAX_WIND_PARTICLES];
    final RainDrop[] rainPool = new RainDrop[MAX_RAIN_DROPS];
    final RainSplash[] splashPool = new RainSplash[MAX_SPLASHES];
    int splashCursor;
    long lastParticleNs;
    long lastRainNs;
    double animatedTime = 13000.0;
    boolean applyingPreset;

    public static Ambience getInstance() {
        return Instance.get(Ambience.class);
    }

    public Ambience() {
        super();
        for (int i = 0; i < MAX_WIND_PARTICLES; i++) {
            windPool[i] = new WindParticle();
        }
        for (int i = 0; i < MAX_RAIN_DROPS; i++) {
            rainPool[i] = new RainDrop();
        }
        for (int i = 0; i < MAX_SPLASHES; i++) {
            splashPool[i] = new RainSplash();
        }
        preset.onChange(() -> applyPreset(preset.getSelected()));
        worldGroup.settings(time, weather, sky, skyColor, skyStrength, skySpeed);
        windGroup.settings(particlesMode, particlesDensity, particlesRadius, windPower);
        wetFogGroup.settings(wetWorld, wetIntensity, wetPuddles, wetRipples, wetTint, fog, fogColor, fogRange);
        fxGroup.settings(bloom, atmoGlow, saturation, effects);
        settings(preset, worldGroup, windGroup, wetFogGroup, fxGroup);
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
        clearWindParticles();
        AtmosphereRenderer.getInstance().invalidate();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        animatedTime = targetTime();
        clearWindParticles();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (overridesTime()) {
            animatedTime = wrap(animatedTime + shortest(targetTime() - animatedTime) * SMOOTHING);
        }
    }

    private void clearWindParticles() {
        for (WindParticle p : windPool) {
            p.active = false;
        }
        for (RainDrop r : rainPool) {
            r.active = false;
        }
        for (RainSplash s : splashPool) {
            s.active = false;
        }
        lastParticleNs = 0L;
        lastRainNs = 0L;
    }

    private void updateAndRenderCustomRain() {
        if (mc.world == null || mc.player == null) return;
        boolean isRain = weather.isSelected("Дождь") || weather.isSelected("Гроза");
        if (!isRain) {
            lastRainNs = 0L;
            return;
        }
        boolean thunder = weather.isSelected("Гроза");
        long nowNs = System.nanoTime();
        float dt = lastRainNs == 0L ? 0.016f : MathHelper.clamp((nowNs - lastRainNs) / 1_000_000_000.0f, 0.001f, 0.05f);
        lastRainNs = nowNs;

        double px = mc.player.getX();
        double py = mc.player.getY();
        double pz = mc.player.getZ();
        int count = thunder ? MAX_RAIN_DROPS : 220;
        double windX = thunder ? 4.2 : 1.6;
        double windZ = thunder ? 2.4 : 0.9;
        double fallSpeed = thunder ? 26.0 : 21.0;
        int rainColor = thunder ? 0xFFB8DCFF : 0xFFAAD4FF;

        for (int i = 0; i < count; i++) {
            RainDrop d = rainPool[i];
            if (!d.active || d.y <= d.groundY || Math.abs(d.x - px) > 26 || Math.abs(d.z - pz) > 26) {
                if (d.active && d.y <= d.groundY) {
                    RainSplash sp = splashPool[splashCursor++ % MAX_SPLASHES];
                    sp.active = true;
                    sp.x = d.x;
                    sp.y = d.groundY + 0.03;
                    sp.z = d.z;
                    sp.age = 0f;
                    sp.maxAge = 0.28f + random.nextFloat() * 0.16f;
                }
                d.active = true;
                d.x = px + (random.nextDouble() - 0.5) * 44.0 - windX * 0.4;
                d.z = pz + (random.nextDouble() - 0.5) * 44.0 - windZ * 0.4;
                d.y = py + 2.0 + random.nextDouble() * 18.0;
                int topY = mc.world.getTopY(Heightmap.Type.MOTION_BLOCKING, MathHelper.floor(d.x), MathHelper.floor(d.z));
                d.groundY = Math.max(py - 8.0, topY);
            }

            d.x += windX * dt;
            d.z += windZ * dt;
            d.y -= fallSpeed * dt;

            if (d.y > d.groundY) {
                double tailX = d.x - windX * 0.035;
                double tailY = d.y + fallSpeed * 0.035;
                double tailZ = d.z - windZ * 0.035;
                Render3D.drawLine(d.x, d.y, d.z, tailX, tailY, tailZ,
                        ColorUtil.withAlpha(rainColor, 165), ColorUtil.withAlpha(rainColor, 35), 1.35f, true);
            }
        }

        for (int i = 0; i < MAX_SPLASHES; i++) {
            RainSplash sp = splashPool[i];
            if (!sp.active) continue;
            sp.age += dt;
            if (sp.age >= sp.maxAge) {
                sp.active = false;
                continue;
            }
            float p = sp.age / sp.maxAge;
            int a = Math.max(0, Math.min(255, Math.round((1.0f - p) * 170f)));
            double r = 0.06 + p * 0.34;
            Render3D.drawCircle(sp.x, sp.y, sp.z, r, 10, ColorUtil.withAlpha(0xFFD6EEFF, a), true);
        }
    }

    private void updateAndRenderWindParticles() {
        if (mc.world == null || mc.player == null) return;
        if (particlesMode.isSelected(OFF)) {
            if (lastParticleNs != 0L) clearWindParticles();
            return;
        }

        long nowNs = System.nanoTime();
        float dt = lastParticleNs == 0L ? 0.016f : MathHelper.clamp((nowNs - lastParticleNs) / 1_000_000_000.0f, 0.001f, 0.05f);
        lastParticleNs = nowNs;

        float timeSec = (System.currentTimeMillis() % 600_000L) / 1000.0f;
        float wind = windPower.getValue();
        float gust = 0.75f + 0.45f * (float) Math.sin(timeSec * 0.7f) + 0.2f * (float) Math.cos(timeSec * 1.9f);
        double windVx = (4.8 * wind * gust) * (Math.cos(timeSec * 0.15) * 0.35 + 0.75);
        double windVz = (2.6 * wind * gust) * (Math.sin(timeSec * 0.18) * 0.45 + 0.65);

        int activeLimit = Math.min(MAX_WIND_PARTICLES, Math.max(60, Math.round(400 * particlesDensity.getValue())));
        double radius = particlesRadius.getValue();
        double px = mc.player.getX();
        double py = mc.player.getY();
        double pz = mc.player.getZ();

        Vec3d camPos = mc.gameRenderer.getCamera().getCameraPos();
        org.joml.Quaternionf camRot = mc.gameRenderer.getCamera().getRotation();
        org.joml.Vector3f rightVec = camRot.transform(new org.joml.Vector3f(1f, 0f, 0f));
        org.joml.Vector3f upVec = camRot.transform(new org.joml.Vector3f(0f, 1f, 0f));

        String mode = particlesMode.getSelected();

        for (int i = 0; i < activeLimit; i++) {
            WindParticle p = windPool[i];
            if (!p.active || p.age >= p.maxAge || Math.abs(p.x - px) > radius + 6 || Math.abs(p.z - pz) > radius + 6) {
                respawnWindParticle(p, mode, px, py, pz, radius, wind);
            }

            p.age += dt;
            float lifeFrac = MathHelper.clamp(p.age / Math.max(0.1f, p.maxAge), 0f, 1f);
            float fade = (float) Math.sin(lifeFrac * Math.PI);

            double swayX = Math.sin(timeSec * 2.8 + p.phase) * p.swirl;
            double swayZ = Math.cos(timeSec * 2.4 + p.phase * 1.3) * p.swirl;
            double vx = p.vx + windVx * p.windFactor + swayX;
            double vy = p.vy + Math.sin(timeSec * 3.1 + p.phase) * p.flutterY;
            double vz = p.vz + windVz * p.windFactor + swayZ;

            p.x += vx * dt;
            p.y += vy * dt;
            p.z += vz * dt;
            p.angle += p.spin * dt;

            int alpha = Math.max(0, Math.min(255, Math.round(p.baseAlpha * fade)));
            if (alpha < 6) continue;
            int col = ColorUtil.withAlpha(p.color, alpha);

            if (p.streak) {
                double sx = p.x - vx * 0.045;
                double sy = p.y - vy * 0.045;
                double sz = p.z - vz * 0.045;
                Render3D.drawLine(p.x, p.y, p.z, sx, sy, sz, col, ColorUtil.withAlpha(p.color, alpha / 4), p.size * 10f, true);
            } else {
                float s = p.size;
                float cos = (float) Math.cos(p.angle);
                float sin = (float) Math.sin(p.angle);
                double rx = (rightVec.x * cos - upVec.x * sin) * s;
                double ry = (rightVec.y * cos - upVec.y * sin) * s;
                double rz = (rightVec.z * cos - upVec.z * sin) * s;
                double ux = (rightVec.x * sin + upVec.x * cos) * s * p.aspect;
                double uy = (rightVec.y * sin + upVec.y * cos) * s * p.aspect;
                double uz = (rightVec.z * sin + upVec.z * cos) * s * p.aspect;

                // Skip particles right inside camera near plane
                double dCamSq = (p.x - camPos.x) * (p.x - camPos.x) + (p.y - camPos.y) * (p.y - camPos.y) + (p.z - camPos.z) * (p.z - camPos.z);
                if (dCamSq < 1.2) continue;

                Render3D.drawQuad(
                        p.x - rx - ux, p.y - ry - uy, p.z - rz - uz,
                        p.x + rx - ux, p.y + ry - uy, p.z + rz - uz,
                        p.x + rx + ux, p.y + ry + uy, p.z + rz + uz,
                        p.x - rx + ux, p.y - ry + uy, p.z - rz + uz,
                        col, true
                );
            }
        }
    }

    private void respawnWindParticle(WindParticle p, String mode, double px, double py, double pz, double radius, float wind) {
        p.active = true;
        p.age = random.nextFloat() * 0.4f;
        p.maxAge = 2.2f + random.nextFloat() * 2.6f;
        p.x = px + (random.nextDouble() - 0.5) * radius * 2.0 - wind * 2.5;
        p.y = py - 1.5 + random.nextDouble() * 17.0;
        p.z = pz + (random.nextDouble() - 0.5) * radius * 2.0 - wind * 1.5;
        p.phase = random.nextFloat() * 6.283f;
        p.angle = random.nextFloat() * 6.283f;

        String kind = mode;
        if ("Метель + Сакура".equals(mode)) {
            kind = random.nextFloat() < 0.65f ? "Метель" : "Листья сакуры";
        }

        switch (kind) {
            case "Метель" -> {
                boolean isStreak = random.nextFloat() < 0.28f;
                p.streak = isStreak;
                p.color = random.nextFloat() < 0.25f ? 0xFFCFE8FF : 0xFFFFFFFF;
                p.baseAlpha = isStreak ? 145 : 215;
                p.size = isStreak ? 0.16f : (0.045f + random.nextFloat() * 0.05f);
                p.aspect = 1.0f;
                p.vx = (random.nextDouble() - 0.5) * 0.8;
                p.vy = -1.8 - random.nextDouble() * 1.6;
                p.vz = (random.nextDouble() - 0.5) * 0.8;
                p.windFactor = isStreak ? 1.55 : (0.85 + random.nextDouble() * 0.5);
                p.swirl = 1.2;
                p.flutterY = 0.25;
                p.spin = (random.nextFloat() - 0.5f) * 3.0f;
            }
            case "Листья сакуры" -> {
                p.streak = false;
                int[] sakuraPalette = {0xFFFFB7D5, 0xFFFF8EC2, 0xFFFFD6E8, 0xFFF7A1C4};
                p.color = sakuraPalette[random.nextInt(sakuraPalette.length)];
                p.baseAlpha = 235;
                p.size = 0.11f + random.nextFloat() * 0.075f;
                p.aspect = 0.62f;
                p.vx = (random.nextDouble() - 0.5) * 0.6;
                p.vy = -0.85 - random.nextDouble() * 0.7;
                p.vz = (random.nextDouble() - 0.5) * 0.6;
                p.windFactor = 0.55 + random.nextDouble() * 0.4;
                p.swirl = 1.35;
                p.flutterY = 0.45;
                p.spin = (random.nextFloat() < 0.5f ? -1f : 1f) * (1.8f + random.nextFloat() * 2.4f);
            }
            case "Ветряно" -> {
                boolean isGust = random.nextFloat() < 0.30f;
                p.streak = isGust;
                if (isGust) {
                    p.color = 0xFFDFF4FF;
                    p.baseAlpha = 110;
                    p.size = 0.14f;
                    p.vy = (random.nextDouble() - 0.5) * 0.4;
                    p.windFactor = 1.9;
                } else {
                    int[] leafPalette = {0xFF7FD957, 0xFFA3E063, 0xFFF2B644, 0xFFE87A3C, 0xFF5DC46E};
                    p.color = leafPalette[random.nextInt(leafPalette.length)];
                    p.baseAlpha = 230;
                    p.size = 0.085f + random.nextFloat() * 0.055f;
                    p.aspect = 0.55f;
                    p.vy = -0.65 - random.nextDouble() * 0.75;
                    p.windFactor = 0.9 + random.nextDouble() * 0.55;
                }
                p.vx = (random.nextDouble() - 0.5) * 0.7;
                p.vz = (random.nextDouble() - 0.5) * 0.7;
                p.swirl = 1.65;
                p.flutterY = 0.55;
                p.spin = (random.nextFloat() - 0.5f) * 5.0f;
            }
            case "Песчаная буря" -> {
                boolean isDustStreak = random.nextFloat() < 0.35f;
                p.streak = isDustStreak;
                int[] dunePalette = {0xFFF2B866, 0xFFE59E49, 0xFFFFD38C, 0xFFD4893B};
                p.color = dunePalette[random.nextInt(dunePalette.length)];
                p.baseAlpha = isDustStreak ? 130 : 195;
                p.size = isDustStreak ? 0.15f : (0.04f + random.nextFloat() * 0.045f);
                p.aspect = 1.0f;
                p.vx = (random.nextDouble() - 0.5) * 0.8;
                p.vy = -0.35 - random.nextDouble() * 0.65;
                p.vz = (random.nextDouble() - 0.5) * 0.8;
                p.windFactor = isDustStreak ? 1.85 : (1.1 + random.nextDouble() * 0.5);
                p.swirl = 1.4;
                p.flutterY = 0.35;
                p.spin = (random.nextFloat() - 0.5f) * 3.5f;
            }
        }
    }

    private void applyPreset(String name) {
        if (applyingPreset || "Своя".equals(name)) return;
        applyingPreset = true;
        try {
            switch (name) {
                case "Дюна" -> {
                    time.selected("Закат");
                    weather.selected("Ясно");
                    particlesMode.selected("Песчаная буря");
                    particlesDensity.setValue(1.45F);
                    particlesRadius.setValue(30F);
                    windPower.setValue(1.8F);
                    sky.selected("Облака");
                    skyColor.setColor(0xFFE89B48);
                    skyStrength.setValue(0.75F);
                    skySpeed.setValue(1.15F);
                    wetWorld.setValue(false);
                    fog.setValue(true);
                    fogColor.setColor(0xFFD99A58);
                    fogRange.setValue(72F);
                    atmoGlow.setValue(0.70F);
                    saturation.setValue(1.22F);
                    effects.selected("Лучи света", "Виньетка", "Зернистость");
                }
                case "Ветряно" -> {
                    time.selected("Закат");
                    weather.selected("Ясно");
                    particlesMode.selected("Ветряно");
                    particlesDensity.setValue(1.3F);
                    particlesRadius.setValue(32F);
                    windPower.setValue(1.75F);
                    sky.selected("Облака");
                    skyColor.setColor(0xFF7BC8FF);
                    skyStrength.setValue(0.65F);
                    skySpeed.setValue(1.6F);
                    wetWorld.setValue(false);
                    fog.setValue(true);
                    fogColor.setColor(0xFFB5D8F5);
                    fogRange.setValue(190F);
                    atmoGlow.setValue(0.50F);
                    saturation.setValue(1.12F);
                    effects.selected("Лучи света", "Размытие скорости");
                }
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
                    weather.selected("Ясно");
                    particlesMode.selected("Метель");
                    particlesDensity.setValue(3.5F);
                    particlesRadius.setValue(32F);
                    windPower.setValue(2.1F);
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
                    bloom.setValue(0.65F);
                    effects.selected("Виньетка", "Зернистость");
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
                    bloom.setValue(0.75F);
                    effects.selected("Лучи света");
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
                    bloom.setValue(0.65F);
                    effects.selected("Лучи света");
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
        updateAndRenderCustomRain();
        updateAndRenderWindParticles();
        int flags = 0;
        if (effects.isSelected("Размытие скорости")) flags |= 1;
        if (effects.isSelected("Низкое HP")) flags |= 2;
        if (bloom.getValue() > 0.01f) flags |= 4;
        if (wetWorld.isValue()) flags |= 8;
        if (effects.isSelected("Виньетка")) flags |= 16;
        if (effects.isSelected("Хроматика")) flags |= 32;
        if (effects.isSelected("VHS / Ретро")) flags |= 64;
        if (effects.isSelected("Лучи света")) flags |= 128;
        if (effects.isSelected("Зернистость")) flags |= 256;
        boolean skyOn = skyOn();
        boolean hasAtmo = atmoGlow.getValue() > 0.01f || Math.abs(saturation.getValue() - 1.0f) > 0.01f || bloom.getValue() > 0.01f;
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
                saturation.getValue(),
                bloom.getValue()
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
        return 0.0f;
    }

    public float getThunderGradient() {
        return weather.isSelected("Гроза") ? 0.5f : 0.0f;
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
            case "Чёрная дыра" -> 8f;
            case "Энд-лучи" -> 9f;
            case "Звездопад" -> 10f;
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

    private static final class WindParticle {
        boolean active;
        boolean streak;
        double x, y, z;
        double vx, vy, vz;
        double windFactor;
        double swirl;
        double flutterY;
        float age, maxAge;
        float size, aspect;
        float angle, spin, phase;
        int color, baseAlpha;
    }

    private static final class RainDrop {
        boolean active;
        double x, y, z, groundY;
    }

    private static final class RainSplash {
        boolean active;
        double x, y, z;
        float age, maxAge;
    }
}
