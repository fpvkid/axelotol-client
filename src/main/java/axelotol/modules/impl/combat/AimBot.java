package axelotol.modules.impl.combat;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.EventType;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConfig;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.impl.combat.kkkshkea.impl.RotateConstructor;
import axelotol.modules.impl.combat.kkkshkea.target.TargetFinder;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.math.TaskPriority;

import java.util.concurrent.ThreadLocalRandom;

@FunctionRegister(name = "AimAssist", category = ModuleCategory.COMBAT, description = "Плавная наводка прицела на цель с обходами серверов")
public class AimBot extends ModuleStructure {

    private final SelectSetting bypass = new SelectSetting("Обход", "Профиль обхода античита")
            .value("Обычный", "HolyWorld", "SpookyTime", "FunTime", "ReallyWorld")
            .selected("FunTime");

    private final SliderSettings range = new SliderSettings("Дистанция", "Максимальная дистанция наводки")
            .range(2.0f, 8.0f)
            .setValue(4.5f);

    private final SliderSettings fov = new SliderSettings("Fov", "Угол захвата цели от прицела")
            .range(10.0f, 360.0f)
            .setValue(120.0f);

    private final SliderSettings smoothness = new SliderSettings("Смузнес", "Плавность доводки (меньше = мягче)")
            .range(1.0f, 25.0f)
            .setValue(8.5f);

    private final SliderSettings sway = new SliderSettings("Плавание", "Живое плавание прицела по телу цели")
            .range(0.0f, 3.0f)
            .setValue(0.65f);

    private final MultiSelectSetting targetType = new MultiSelectSetting("Цели", "Фильтр отслеживаемых сущностей")
            .value("Игроки", "Мобы", "Животные", "Друзья", "Стойки для брони", "Голые инвинки", "Инвизки", "Стойки")
            .selected("Игроки");

    private final BooleanSetting walls = new BooleanSetting("Сквозь стены", "Держать цель даже без прямой видимости")
            .setValue(false);

    private final BooleanSetting moveFix = new BooleanSetting("Коррекция движения", "Привязывать движение к углу наводки")
            .setValue(true);

    private final BooleanSetting silent = new BooleanSetting("Сайлент", "Только серверная наводка без поворота камеры")
            .setValue(false);

    private final RotateConstructor smoothConstructor = new RotateConstructor("AimAssist") {
        @Override
        public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
            Angle delta = MathAngle.calculateDelta(currentAngle, targetAngle);
            float factor = shapedFactor(delta);
            float maxStep = bypassMaxTickStep();
            float yawStep = MathHelper.clamp(delta.getYaw() * factor, -maxStep, maxStep);
            float pitchStep = MathHelper.clamp(delta.getPitch() * factor * 0.85f, -maxStep * 0.8f, maxStep * 0.8f);
            Angle next = new Angle(
                    currentAngle.getYaw() + yawStep,
                    MathHelper.clamp(currentAngle.getPitch() + pitchStep, -89.5f, 89.5f)
            );
            return bypassUsesGcd() ? next.adjustSensitivity() : next;
        }

        @Override
        public Vec3d randomValue() {
            return Vec3d.ZERO;
        }
    };

    public LivingEntity target;
    private LivingEntity pendingTarget;
    private long lastFrameNs;
    private long targetSwitchAtMs;

    public AimBot() {
        settings(bypass, range, fov, smoothness, sway, targetType, walls, moveFix, silent);
    }

    public static AimBot getInstance() {
        return Instance.get(AimBot.class);
    }

    @Override
    public void activate() {
        lastFrameNs = System.nanoTime();
        targetSwitchAtMs = 0L;
    }

    @Override
    public void deactivate() {
        release();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        release();
    }

    private void release() {
        target = null;
        pendingTarget = null;
        lastFrameNs = 0L;
        if (AngleConnection.INSTANCE.isControlledBy(this)) {
            AngleConnection.INSTANCE.release(this);
        }
    }

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent event) {
        if (!isState() || event.getType() != EventType.PRE) return;
        if (mc.player == null || mc.world == null) return;
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState() && kkkkk.target != null) {
            release();
            return;
        }

        LivingEntity next = updateTarget();
        if (next != target) {
            long switchDelay = bypassSwitchDelayMs();
            if (next != null && target != null && switchDelay > 0L) {
                if (pendingTarget != next) {
                    pendingTarget = next;
                    targetSwitchAtMs = System.currentTimeMillis() + switchDelay;
                    next = target;
                } else if (System.currentTimeMillis() < targetSwitchAtMs) {
                    next = target;
                } else {
                    pendingTarget = null;
                }
            } else {
                pendingTarget = null;
            }
        }
        target = next;

        if (target == null) {
            if (AngleConnection.INSTANCE.isControlledBy(this)) {
                AngleConnection.INSTANCE.release(this);
            }
            return;
        }

        if (silent.isValue()) {
            Angle angle = aimAngle(target);
            AngleConnection.INSTANCE.rotateTo(angle, 60,
                    new AngleConfig(smoothConstructor, moveFix.isValue(), true),
                    TaskPriority.HIGH_IMPORTANCE_2, this);
        } else if (AngleConnection.INSTANCE.isControlledBy(this)) {
            AngleConnection.INSTANCE.release(this);
        }
    }

    @EventHandler
    public void onRender(WorldRenderEvent event) {
        if (!isState() || silent.isValue()) return;
        if (mc.player == null || mc.world == null || mc.currentScreen != null) return;
        if (target == null || !target.isAlive()) return;
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState() && kkkkk.target != null) return;

        long now = System.nanoTime();
        float dt = lastFrameNs == 0L ? 0.016f : MathHelper.clamp((now - lastFrameNs) / 1_000_000_000.0f, 0.001f, 0.05f);
        lastFrameNs = now;

        // SpookyTime: если прицел уже наведён на хитбокс — не дёргаем камеру (выглядит как живая рука)
        if ("SpookyTime".equals(bypass.getSelected()) && isCrosshairInsideTarget(target)) {
            return;
        }

        Angle desired = aimAngle(target);
        Angle current = MathAngle.cameraAngle();
        Angle delta = MathAngle.calculateDelta(current, desired);
        float totalDeg = (float) Math.hypot(delta.getYaw(), delta.getPitch());

        float rate = smoothness.getValue() * 1.45f * bypassSpeedScale(totalDeg);
        float alpha = 1.0f - (float) Math.exp(-rate * dt);

        float maxDegPerFrame = bypassMaxTickStep() * (dt * 20.0f);
        float yawDelta = MathHelper.clamp(delta.getYaw() * alpha, -maxDegPerFrame, maxDegPerFrame);
        float pitchDelta = MathHelper.clamp(delta.getPitch() * alpha * bypassPitchRatio(), -maxDegPerFrame, maxDegPerFrame);

        if ("SpookyTime".equals(bypass.getSelected()) && totalDeg > 2.5f) {
            yawDelta += (ThreadLocalRandom.current().nextFloat() - 0.5f) * 0.22f;
            pitchDelta += (ThreadLocalRandom.current().nextFloat() - 0.5f) * 0.14f;
        }

        float nextYaw = current.getYaw() + yawDelta;
        float nextPitch = MathHelper.clamp(current.getPitch() + pitchDelta, -89.5f, 89.5f);

        if (bypassUsesGcd()) {
            Angle gcd = new Angle(nextYaw, nextPitch).adjustSensitivity();
            nextYaw = gcd.getYaw();
            nextPitch = MathHelper.clamp(gcd.getPitch(), -89.5f, 89.5f);
        }

        mc.player.setYaw(nextYaw);
        mc.player.setPitch(nextPitch);
    }

    private boolean isCrosshairInsideTarget(LivingEntity entity) {
        Vec3d eye = mc.player.getEyePos();
        Vec3d look = MathAngle.cameraAngle().toVector();
        Box contracted = entity.getBoundingBox().contract(0.06);
        return contracted.raycast(eye, eye.add(look.multiply(range.getValue()))).isPresent();
    }

    private Angle aimAngle(LivingEntity entity) {
        Box box = entity.getBoundingBox();
        double centerX = (box.minX + box.maxX) * 0.5;
        double centerZ = (box.minZ + box.maxZ) * 0.5;
        double baseY = box.minY + (box.maxY - box.minY) * 0.72;

        // FunTime: лёгкое упреждение движения цели
        if ("FunTime".equals(bypass.getSelected())) {
            Vec3d vel = entity.getVelocity();
            centerX += vel.x * 0.35;
            centerZ += vel.z * 0.35;
        }

        float swayAmt = sway.getValue();
        double t = System.nanoTime() * 1.0e-9;
        double offsetX = 0.0;
        double offsetY = 0.0;
        double offsetZ = 0.0;

        if (swayAmt > 0.01f && !"Обычный".equals(bypass.getSelected())) {
            double mult = "FunTime".equals(bypass.getSelected()) ? 0.26 : 0.20;
            double halfW = (box.maxX - box.minX) * mult * (swayAmt / 1.5);
            double halfH = (box.maxY - box.minY) * 0.14 * (swayAmt / 1.5);
            offsetX = Math.sin(t * 2.1) * halfW;
            offsetZ = Math.cos(t * 1.7) * halfW;
            offsetY = Math.sin(t * 2.6 + 0.7) * halfH;
        }

        Vec3d point = new Vec3d(
                MathHelper.clamp(centerX + offsetX, box.minX + 0.06, box.maxX - 0.06),
                MathHelper.clamp(baseY + offsetY, box.minY + 0.12, box.maxY - 0.10),
                MathHelper.clamp(centerZ + offsetZ, box.minZ + 0.06, box.maxZ - 0.06)
        );
        return MathAngle.calculateAngle(point);
    }

    private float shapedFactor(Angle delta) {
        float base = MathHelper.clamp(smoothness.getValue() / 25.0f, 0.08f, 0.92f);
        float mag = (float) Math.hypot(delta.getYaw(), delta.getPitch());
        return base * bypassSpeedScale(mag);
    }

    private float bypassSpeedScale(float angleDeg) {
        return switch (bypass.getSelected()) {
            case "HolyWorld" -> {
                // Строгий ease-out: замедляется вблизи цели
                float near = MathHelper.clamp(angleDeg / 25.0f, 0.35f, 0.90f);
                yield 0.65f * near;
            }
            case "FunTime" -> {
                // S-кривая: мягкий старт, быстрее в середине, мягкий финиш
                float mid = angleDeg > 18.0f ? 0.95f : (0.55f + (angleDeg / 18.0f) * 0.40f);
                yield 0.85f * mid;
            }
            case "SpookyTime" -> 0.82f;
            case "ReallyWorld" -> 1.15f;
            default -> 1.55f;
        };
    }

    private float bypassMaxTickStep() {
        return switch (bypass.getSelected()) {
            case "HolyWorld" -> 9.5f;
            case "FunTime" -> 13.5f;
            case "SpookyTime" -> 15.0f;
            case "ReallyWorld" -> 22.0f;
            default -> 55.0f;
        };
    }

    private float bypassPitchRatio() {
        return switch (bypass.getSelected()) {
            case "HolyWorld" -> 0.72f;
            case "FunTime" -> 0.82f;
            case "SpookyTime" -> 0.85f;
            case "ReallyWorld" -> 0.92f;
            default -> 1.0f;
        };
    }

    private long bypassSwitchDelayMs() {
        return switch (bypass.getSelected()) {
            case "HolyWorld" -> 180L;
            case "FunTime" -> 120L;
            case "SpookyTime" -> 110L;
            case "ReallyWorld" -> 75L;
            default -> 0L;
        };
    }

    private boolean bypassUsesGcd() {
        return !"Обычный".equals(bypass.getSelected());
    }

    private LivingEntity updateTarget() {
        TargetFinder.EntityFilter filter = new TargetFinder.EntityFilter(targetType.getSelected());
        float reach = range.getValue();
        if (target != null && target.isAlive() && filter.isValid(target)
                && mc.player.getEyePos().distanceTo(target.getBoundingBox().getCenter()) <= reach + 0.8
                && withinFov(target) && (walls.isValue() || mc.player.canSee(target))) {
            return target;
        }
        LivingEntity best = null;
        double bestDiff = Double.MAX_VALUE;
        Box search = mc.player.getBoundingBox().expand(reach + 0.5);
        for (Entity entity : mc.world.getOtherEntities(mc.player, search,
                e -> e instanceof LivingEntity living && filter.isValid(living))) {
            LivingEntity living = (LivingEntity) entity;
            if (mc.player.getEyePos().distanceTo(living.getBoundingBox().getCenter()) > reach) continue;
            if (!withinFov(living)) continue;
            if (!walls.isValue() && !mc.player.canSee(living)) continue;
            double diff = Math.abs(MathHelper.wrapDegrees(aimAngle(living).getYaw() - mc.player.getYaw()));
            if (diff < bestDiff) {
                bestDiff = diff;
                best = living;
            }
        }
        return best;
    }

    private boolean withinFov(LivingEntity entity) {
        float limit = fov.getValue();
        if (limit >= 359.5f) return true;
        float yawDiff = Math.abs(MathHelper.wrapDegrees(aimAngle(entity).getYaw() - mc.player.getYaw()));
        return yawDiff <= limit * 0.5f;
    }
}
