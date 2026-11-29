package axelotol.modules.impl.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.TridentEntity;
import net.minecraft.entity.projectile.thrown.ThrownEntity;
import net.minecraft.util.TypeFilter;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.AttackEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.impl.render.particles.Particle3D;
import axelotol.modules.impl.render.particles.TotemEmitter;
import axelotol.modules.impl.render.worldparticles.ParticleRenderer;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.GroupSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "Particles", category = ModuleCategory.RENDER, description = "Настраивает частицы клиента")
public class Particles extends ModuleStructure {

    public static Particles getInstance() {
        return Instance.get(Particles.class);
    }

    final List<Particle3D> particles = new ArrayList<>();
    final List<TotemEmitter> totemEmitters = new ArrayList<>();

    public SelectSetting mode = new SelectSetting("Режим", "Тип партиклов")
            .value("Сердечко 3D", "Звезда 3D", "Корона", "Доллар", "Сердце", "Молния", "Линия", "Ромб", "Снекинка", "Звезда", "Звезда 2", "Треугольник", "Рандом")
            .selected("Сердечко 3D");

    public ColorSetting color = new ColorSetting("Цвет", "Цвет партиклов")
            .value(0xFFFFFFFF);

    public SliderSettings amount = new SliderSettings("Количество", "Кол-во партиклов при ударе")
            .range(10, 35).setValue(25);

    public MultiSelectSetting triggers = new MultiSelectSetting("Триггеры", "Когда спавнить партиклы")
            .value("Удар", "Тотем", "Ходьба", "Бросаемый предмет")
            .selected("Удар", "Тотем", "Ходьба", "Бросаемый предмет");

    public SliderSettings walkAmount = new SliderSettings("Кол-во при ходьбе", "Кол-во партиклов в секунду при ходьбе")
            .range(5, 25).setValue(15).visible(() -> triggers.isSelected("Ходьба"));

    public SliderSettings spread = new SliderSettings("Разброс", "Сила разброса частиц в стороны")
            .range(0.4f, 2.5f).setValue(0.8f);

    public SliderSettings speed = new SliderSettings("Скорость", "Скорость движения частиц")
            .range(0.1f, 10.0f).setValue(2.0f);

    public SliderSettings lifeTime = new SliderSettings("Время жизни", "Время жизни частиц в секундах")
            .range(0.1f, 2.0f).setValue(0.8f);

    public SliderSettings size = new SliderSettings("Размер", "Размер частиц")
            .range(0.05f, 0.8f).setValue(0.3f);

    final GroupSetting mainGroup = new GroupSetting("Внешний вид", "Настройки отображения и цвета")
            .setValue(true)
            .settings(mode, color);

    final GroupSetting physicsGroup = new GroupSetting("Физика", "Настройки движения и поведения частиц")
            .setValue(true)
            .settings(amount, walkAmount, spread, speed, lifeTime, size);

    final GroupSetting triggerGroup = new GroupSetting("Триггеры", "Условия появления частиц")
            .setValue(true)
            .settings(triggers);

    private static final float GLOW_SIZE = 7.5f;
    private static final int TOTEM_DURATION = 20;
    private static final float GRAVITY = 0.004f;
    private static final int MAX_PARTICLES = 800;
    private static final double PROJECTILE_RANGE = 64.0;
    private static final TypeFilter<Entity, ProjectileEntity> PROJECTILES =
            TypeFilter.instanceOf(ProjectileEntity.class);
    private static final Predicate<ProjectileEntity> TRAILED = projectile ->
            projectile instanceof ThrownEntity || projectile instanceof ArrowEntity || projectile instanceof TridentEntity;
    private static final int[] TOTEM_COLORS = {
            0xFF7CFC00, 0xFFFFD700, 0xFF32CD32, 0xFFFFA500, 0xFF00FF00, 0xFFADFF2F
    };

    private final List<ProjectileEntity> projectileBuffer = new ArrayList<>();

    private float walkParticleAccumulator = 0;

    private String modeKey;
    private Particle3D.ParticleMode cachedMode = Particle3D.ParticleMode.HEART_3D;

    public Particles() {
        super();
        color.setColorMode(ColorSetting.CLIENT_MODE);
        color.value(0xFFFFFFFF);
        settings(mainGroup, physicsGroup, triggerGroup);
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
        totemEmitters.clear();
        walkParticleAccumulator = 0;
    }

    private Particle3D.ParticleMode getParticleMode() {
        String selected = mode.getSelected();
        if (selected == modeKey) return cachedMode;
        modeKey = selected;
        cachedMode = switch (selected) {
            case "Сердечко 3D" -> Particle3D.ParticleMode.HEART_3D;
            case "Звезда 3D" -> Particle3D.ParticleMode.STAR_3D;
            case "Корона" -> Particle3D.ParticleMode.CROWN;
            case "Доллар" -> Particle3D.ParticleMode.DOLLAR;
            case "Сердце" -> Particle3D.ParticleMode.HEART;
            case "Молния" -> Particle3D.ParticleMode.LIGHTNING;
            case "Линия" -> Particle3D.ParticleMode.LINE;
            case "Ромб" -> Particle3D.ParticleMode.RHOMBUS;
            case "Снекинка" -> Particle3D.ParticleMode.SNOWFLAKE;
            case "Звезда" -> Particle3D.ParticleMode.STAR;
            case "Звезда 2" -> Particle3D.ParticleMode.STAR_ALT;
            case "Треугольник" -> Particle3D.ParticleMode.TRIANGLE;
            case "Рандом" -> Particle3D.ParticleMode.RANDOM;
            default -> Particle3D.ParticleMode.HEART_3D;
        };
        return cachedMode;
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || mc.world == null) return;

        if (triggers.isSelected("Ходьба")) {
            handleWalkParticles();
        }

        if (triggers.isSelected("Бросаемый предмет")) {
            handleProjectileParticles();
        }

        for (int i = totemEmitters.size() - 1; i >= 0; i--) {
            TotemEmitter emitter = totemEmitters.get(i);
            emitter.tick();
            if (emitter.isAlive()) {
                spawnTotemParticlesBurst(emitter.getEntity(), emitter.getProgress());
            } else {
                totemEmitters.remove(i);
            }
        }

        int alive = 0, total = particles.size();
        for (int i = 0; i < total; i++) {
            Particle3D p = particles.get(i);
            p.update();
            if (!p.isDead()) {
                if (alive != i) particles.set(alive, p);
                alive++;
            }
        }
        if (alive < total) particles.subList(alive, total).clear();
    }

    private void handleWalkParticles() {
        Vec3d velocity = mc.player.getVelocity();
        boolean isMoving;
        if (mc.player.isOnGround()) {
            isMoving = velocity.horizontalLengthSquared() > 0.001 && !mc.player.isSneaking();
        } else {
            isMoving = mc.player.isGliding() || velocity.y < -0.1 || velocity.horizontalLengthSquared() > 0.001;
        }

        if (!isMoving) {
            walkParticleAccumulator = 0;
            return;
        }

        walkParticleAccumulator += walkAmount.getValue() / 20f;

        int particlesToSpawn = (int) walkParticleAccumulator;
        walkParticleAccumulator -= particlesToSpawn;

        if (particlesToSpawn <= 0) return;

        double radian = Math.toRadians(mc.player.getYaw() + 90);
        double offsetX = Math.cos(radian) * 0.5;
        double offsetZ = Math.sin(radian) * 0.5;

        float spreadValue = spread.getValue() * 0.05f;
        float speedMult = speed.getValue();
        int tint = color.getColor();
        Particle3D.ParticleMode particleMode = getParticleMode();
        float particleSize = size.getValue() * 0.6f;
        float life = lifeTime.getValue() * 0.5f;

        double baseX = mc.player.getX() - offsetX;
        double baseY = mc.player.getY() + 0.3;
        double baseZ = mc.player.getZ() - offsetZ;
        double height = mc.player.getHeight() - 0.3;

        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < particlesToSpawn; i++) {
            double px = baseX + (random.nextDouble() - 0.5) * 0.3;
            double py = baseY + random.nextDouble() * height;
            double pz = baseZ + (random.nextDouble() - 0.5) * 0.3;

            double velX = (random.nextDouble() - 0.5) * spreadValue * speedMult;
            double velY = (random.nextDouble() - 0.5) * spreadValue * 0.5 * speedMult;
            double velZ = (random.nextDouble() - 0.5) * spreadValue * speedMult;

            addParticle(new Particle3D(px, py, pz, velX, velY, velZ, tint, particleSize, life)
                    .setGravity(GRAVITY).setMode(particleMode));
        }
    }

    private void handleProjectileParticles() {
        if (particles.size() >= MAX_PARTICLES) return;

        projectileBuffer.clear();
        Box search = mc.player.getBoundingBox().expand(PROJECTILE_RANGE);
        mc.world.collectEntitiesByType(PROJECTILES, search, TRAILED, projectileBuffer);
        if (projectileBuffer.isEmpty()) return;

        float spreadValue = spread.getValue() * 0.03f;
        float speedMult = speed.getValue();
        int tint = color.getColor();
        Particle3D.ParticleMode particleMode = getParticleMode();
        float particleSize = size.getValue() * 0.5f;
        float life = lifeTime.getValue() * 0.3f;
        ThreadLocalRandom random = ThreadLocalRandom.current();

        for (int p = 0, n = projectileBuffer.size(); p < n; p++) {
            ProjectileEntity projectile = projectileBuffer.get(p);
            double currentX = projectile.getX();
            double currentY = projectile.getY();
            double currentZ = projectile.getZ();

            boolean isMoving = Math.abs(currentX - projectile.lastX) > 0.01
                    || Math.abs(currentY - projectile.lastY) > 0.01
                    || Math.abs(currentZ - projectile.lastZ) > 0.01;
            if (!isMoving && projectile.getVelocity().lengthSquared() <= 0.01) continue;

            double projectileHeight = projectile.getHeight();
            for (int i = 0; i < 2; i++) {
                double px = currentX + (random.nextDouble() - 0.5) * 0.5;
                double py = currentY + random.nextDouble() * projectileHeight;
                double pz = currentZ + (random.nextDouble() - 0.5) * 0.5;

                double velX = (random.nextDouble() - 0.5) * 2 * spreadValue * speedMult;
                double velY = (random.nextDouble() - 0.5) * 2 * spreadValue * speedMult;
                double velZ = (random.nextDouble() - 0.5) * 2 * spreadValue * speedMult;

                addParticle(new Particle3D(px, py, pz, velX, velY, velZ, tint, particleSize, life)
                        .setGravity(GRAVITY).setMode(particleMode));
            }
        }
    }

    @EventHandler
    public void onAttack(AttackEvent e) {
        if (!triggers.isSelected("Удар") || e.getTarget() == null) return;

        Entity target = e.getTarget();

        float spreadValue = spread.getValue() * 0.15f;
        float speedMult = speed.getValue();
        int tint = color.getColor();
        Particle3D.ParticleMode particleMode = getParticleMode();
        float particleSize = size.getValue();
        float life = lifeTime.getValue();

        double px = target.getX();
        double baseY = target.getY();
        double height = target.getHeight();
        double pz = target.getZ();

        ThreadLocalRandom random = ThreadLocalRandom.current();
        int count = amount.getInt();
        for (int i = 0; i < count; i++) {
            double velX = (random.nextDouble() - 0.5) * 2 * spreadValue * speedMult;
            double velY = (random.nextDouble() - 0.5) * 2 * spreadValue * speedMult;
            double velZ = (random.nextDouble() - 0.5) * 2 * spreadValue * speedMult;

            addParticle(new Particle3D(px, baseY + random.nextDouble() * height, pz,
                    velX, velY, velZ, tint, particleSize, life)
                    .setGravity(GRAVITY).setMode(particleMode));
        }
    }

    public void onTotemPop(Entity entity) {
        if (!triggers.isSelected("Тотем")) return;

        totemEmitters.add(new TotemEmitter(entity, TOTEM_DURATION));
    }

    private void spawnTotemParticlesBurst(Entity entity, float progress) {
        if (entity == null || entity.isRemoved()) return;

        float spreadMultiplier = 1.0f - (progress * 0.5f);
        float spreadValue = spread.getValue();
        float speedMult = speed.getValue();
        Particle3D.ParticleMode particleMode = getParticleMode();
        float particleSize = size.getValue() * 0.8f;
        float life = lifeTime.getValue() * 0.8f;

        double entityX = entity.getX();
        double entityY = entity.getBodyY(0.5);
        double entityZ = entity.getZ();
        double halfWidth = entity.getWidth() * 0.5;
        double halfHeight = entity.getHeight() * 0.5;
        double velocityScale = spreadValue * 0.18 * spreadMultiplier * speedMult;

        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < 4; i++) {
            double d = random.nextDouble() * 2.0 - 1.0;
            double e = random.nextDouble() * 2.0 - 1.0;
            double f = random.nextDouble() * 2.0 - 1.0;
            if (d * d + e * e + f * f > 1.0) continue;

            double initialUpward = random.nextDouble() < 0.4
                    ? (0.15 + random.nextDouble() * 0.2) * speedMult
                    : (0.03 + random.nextDouble() * 0.07) * speedMult;

            addParticle(new Particle3D(
                    entityX + d * halfWidth,
                    entityY + e * halfHeight,
                    entityZ + f * halfWidth,
                    d * velocityScale, initialUpward, f * velocityScale,
                    TOTEM_COLORS[random.nextInt(TOTEM_COLORS.length)],
                    particleSize, life)
                    .setGravity(GRAVITY).setMode(particleMode));
        }
    }

    @EventHandler
    public void onRender3D(WorldRenderEvent e) {
        if (particles.isEmpty()) return;

        org.joml.Matrix4f base = e.getStack().peek().getPositionMatrix();
        float partialTicks = e.getPartialTicks();

        var camera = mc.gameRenderer.getCamera();
        Vec3d cameraPos = camera.getCameraPos();
        float cameraYaw = camera.getYaw();
        float cameraPitch = camera.getPitch();
        long now = System.currentTimeMillis();

        int drawn = 0;
        for (int i = 0, n = particles.size(); i < n; i++) {
            Particle3D p = particles.get(i);
            if (!p.isVisible(cameraPos)) continue;
            p.render(base, GLOW_SIZE, partialTicks, cameraPos, cameraYaw, cameraPitch, now);
            drawn++;
        }

        if (drawn > 0) ParticleRenderer.flush();
    }

    private void addParticle(Particle3D particle) {
        if (particles.size() < MAX_PARTICLES) {
            particles.add(particle);
        }
    }
}
