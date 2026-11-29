package axelotol.modules.impl.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.util.math.Vec3d;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.impl.render.worldparticles.Particle;
import axelotol.modules.impl.render.worldparticles.ParticleRenderer;
import axelotol.modules.impl.render.worldparticles.ParticleSpawner;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.timer.StopWatch;

import java.util.ArrayList;
import java.util.List;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "WorldParticles", category = ModuleCategory.RENDER, description = "Добавляет декоративные частицы в мире")
public class WorldParticles extends ModuleStructure {

    public static WorldParticles getInstance() {
        return Instance.get(WorldParticles.class);
    }

    final List<Particle> particles = new ArrayList<>();
    final StopWatch timer = new StopWatch();

    Vec3d lastPlayerPos = Vec3d.ZERO;
    Vec3d playerVelocity = Vec3d.ZERO;
    double playerSpeed = 0;
    boolean hasLastPlayerPos;

    public SelectSetting mode = new SelectSetting("Режим", "Тип частиц")
            .value("Сердечко 3D", "Звезда 3D", "Корона", "Доллар", "Сердце", "Молния", "Линия", "Ромб", "Снежинка", "Звезда", "Звезда 2", "Треугольник", "Свечение", "Рандом")
            .selected("Сердечко 3D");

    public SliderSettings cubeCount = new SliderSettings("Количество", "Количество частиц")
            .range(10, 500)
            .setValue(100);

    public SliderSettings lifeTime = new SliderSettings("Время жизни", "Время жизни (сек)")
            .range(2.0f, 60.0f)
            .setValue(10.0f);

    public SliderSettings size = new SliderSettings("Размер", "Размер частиц")
            .range(0.1f, 1.5f)
            .setValue(0.75f);

    public SliderSettings glowSize = new SliderSettings("Свечение", "Размер свечения")
            .range(0.1f, 5.0f)
            .setValue(3f);

    public BooleanSetting physics = new BooleanSetting("Физика", "Частицы падают вниз")
            .setValue(false);

    public MultiSelectSetting appearance = new MultiSelectSetting("Оформление", "Дополнительные свойства цвета")
            .value("Случайный цвет", "Белый старт", "Светлый центр")
            .selected("Белый старт");

    public ColorSetting cubeColor = new ColorSetting("Цвет", "Цвет частиц")
            .value(0xFF896148)
            .visible(() -> !appearance.isSelected("Случайный цвет"));

    public WorldParticles() {
        super();
        settings(mode, cubeCount, lifeTime, size, glowSize, physics, appearance, cubeColor);
    }

    @Override
    public void deactivate() {
        clearParticles();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        clearParticles();
    }

    private void clearParticles() {
        particles.clear();
        lastPlayerPos = Vec3d.ZERO;
        playerVelocity = Vec3d.ZERO;
        playerSpeed = 0;
        hasLastPlayerPos = false;
        timer.reset();
    }

    private String modeKey;
    private Particle.ParticleType cachedType = Particle.ParticleType.HEART_3D;

    private int appearanceRevision = -1;
    private boolean randomColorOn, whiteStartOn, whiteCenterOn;

    private void refreshAppearance() {
        int revision = appearance.getRevision();
        if (revision == appearanceRevision) return;
        appearanceRevision = revision;
        randomColorOn = appearance.isSelected("Случайный цвет");
        whiteStartOn = appearance.isSelected("Белый старт");
        whiteCenterOn = appearance.isSelected("Светлый центр");
    }

    private Particle.ParticleType getParticleType() {
        String selected = mode.getSelected();
        if (selected == modeKey) return cachedType;
        modeKey = selected;
        cachedType = switch (selected) {
            case "Сердечко 3D" -> Particle.ParticleType.HEART_3D;
            case "Звезда 3D" -> Particle.ParticleType.STAR_3D;
            case "Корона" -> Particle.ParticleType.CROWN;
            case "Доллар" -> Particle.ParticleType.DOLLAR;
            case "Сердце" -> Particle.ParticleType.HEART;
            case "Молния" -> Particle.ParticleType.LIGHTNING;
            case "Линия" -> Particle.ParticleType.LINE;
            case "Ромб" -> Particle.ParticleType.RHOMBUS;
            case "Снежинка" -> Particle.ParticleType.SNOWFLAKE;
            case "Звезда" -> Particle.ParticleType.STAR;
            case "Звезда 2" -> Particle.ParticleType.STAR_ALT;
            case "Треугольник" -> Particle.ParticleType.TRIANGLE;
            case "Свечение" -> Particle.ParticleType.GLOW;
            case "Рандом" -> Particle.ParticleType.RANDOM;
            default -> Particle.ParticleType.HEART_3D;
        };
        return cachedType;
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || mc.world == null) return;

        Vec3d currentPos = mc.player.getEntityPos();

        if (hasLastPlayerPos) {
            playerVelocity = currentPos.subtract(lastPlayerPos);
            playerSpeed = playerVelocity.horizontalLength();
        }
        lastPlayerPos = currentPos;
        hasLastPlayerPos = true;

        double despawnDistSq = ParticleSpawner.getDespawnDistanceSquared();
        for (int i = 0, n = particles.size(); i < n; i++) {
            Particle p = particles.get(i);
            if (!p.isFadingOut() && p.getHorizontalDistanceSquaredTo(currentPos) > despawnDistSq) {
                p.startFadeOut();
            }
        }

        int limit = (int) cubeCount.getValue();
        if (particles.size() >= limit || !timer.finished(ParticleSpawner.calculateSpawnDelay(playerSpeed))) return;

        int spawnCount = ParticleSpawner.calculateSpawnCount(playerSpeed, particles.size(), limit);
        long lifeTimeMs = (long) (lifeTime.getValue() * 1000);
        Particle.ParticleType type = getParticleType();
        boolean physicsOn = physics.isValue();
        float particleSize = size.getValue();

        for (int i = 0; i < spawnCount && particles.size() < limit; i++) {
            Particle particle = ParticleSpawner.createParticle(currentPos, playerVelocity, playerSpeed, lifeTimeMs, type);
            particle.setPhysics(physicsOn);
            particle.setSize(particleSize);
            particles.add(particle);
        }

        timer.reset();
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent e) {
        if (particles.isEmpty()) return;

        org.joml.Matrix4f base = e.getStack().peek().getPositionMatrix();
        var camera = mc.gameRenderer.getCamera();
        Vec3d cameraPos = camera.getCameraPos();
        long now = System.currentTimeMillis();
        float cameraYaw = camera.getYaw();
        float cameraPitch = camera.getPitch();
        float rotation = (float) (now % 9000L) / 9000.0F * 360.0F;
        float partialTicks = mc.getRenderTickCounter().getTickProgress(true);
        int baseColor = cubeColor.getColor();
        float glow = glowSize.getValue();
        refreshAppearance();
        boolean useRandomColor = randomColorOn;
        boolean useWhiteOnSpawn = whiteStartOn;
        boolean useWhiteCenter = whiteCenterOn;

        int alive = 0, total = particles.size();
        for (int i = 0; i < total; i++) {
            Particle p = particles.get(i);
            p.update(now);
            if (!p.shouldRemove()) {
                if (alive != i) particles.set(alive, p);
                alive++;
            }
        }
        if (alive < total) particles.subList(alive, total).clear();

        float cull = size.getValue() * glow;
        int drawn = 0;
        for (int i = 0, n = particles.size(); i < n; i++) {
            Particle p = particles.get(i);
            if (!p.isVisible(cameraPos, cull)) continue;
            p.render(base, cameraPos, partialTicks, now, baseColor, rotation,
                    cameraYaw, cameraPitch, glow, useRandomColor, useWhiteOnSpawn, useWhiteCenter);
            drawn++;
        }

        if (drawn > 0) ParticleRenderer.flush();
    }
}
