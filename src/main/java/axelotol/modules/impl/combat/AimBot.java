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

@FunctionRegister(name = "AimBot", category = ModuleCategory.COMBAT, description = "Плавная наводка прицела на цель с обходами серверов")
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

    private final RotateConstructor smoothConstructor = new RotateConstructor("AimBot") {
        @Override
        public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
            Angle delta = MathAngle.calculateDelta(currentAngle, targetAngle);
            float factor = MathHelper.clamp(smoothness.getValue() / 25.0f, 0.08f, 0.92f) * bypassSpeedScale();
            float maxStep = bypassMaxTickStep();
            float yawStep = MathHelper.clamp(delta.getYaw() * factor, -maxStep, maxStep);
            float pitchStep = MathHelper.clamp(delta.getPitch() * factor * 0.85f, -maxStep * 0.8f, maxStep * 0.8f);
            return new Angle(
                    currentAngle.getYaw() + yawStep,
                    MathHelper.clamp(currentAngle.getPitch() + pitchStep, -90f, 90f)
            );
        }

        @Override
        public Vec3d randomValue() {
            return Vec3d.ZERO;
        }
    };

    public LivingEntity target;
    private long lastFrameNs;

    public AimBot() {
        settings(bypass, range, fov, smoothness, sway, targetType, walls, moveFix, silent);
    }

    public static AimBot getInstance() {
        return Instance.get(AimBot.class);
    }

    @Override
    public void activate() {
        lastFrameNs = System.nanoTime();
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

        target = updateTarget();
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

        Angle desired = aimAngle(target);
        Angle current = MathAngle.cameraAngle();
        Angle delta = MathAngle.calculateDelta(current, desired);

        float rate = smoothness.getValue() * 1.45f * bypassSpeedScale();
        float alpha = 1.0f - (float) Math.exp(-rate * dt);

        float maxDegPerFrame = bypassMaxTickStep() * (dt * 20.0f) * 1.25f;
        float yawDelta = MathHelper.clamp(delta.getYaw() * alpha, -maxDegPerFrame, maxDegPerFrame);
        float pitchDelta = MathHelper.clamp(delta.getPitch() * alpha * 0.9f, -maxDegPerFrame, maxDegPerFrame);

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

    private Angle aimAngle(LivingEntity entity) {
        Box box = entity.getBoundingBox();
        double centerX = (box.minX + box.maxX) * 0.5;
        double centerZ = (box.minZ + box.maxZ) * 0.5;
        double baseY = box.minY + (box.maxY - box.minY) * 0.72;

        float swayAmt = sway.getValue();
        double t = System.nanoTime() * 1.0e-9;
        double offsetX = 0.0;
        double offsetY = 0.0;
        double offsetZ = 0.0;

        if (swayAmt > 0.01f) {
            double halfW = (box.maxX - box.minX) * 0.22 * (swayAmt / 1.5);
            double halfH = (box.maxY - box.minY) * 0.14 * (swayAmt / 1.5);
            offsetX = Math.sin(t * 2.1) * halfW;
            offsetZ = Math.cos(t * 1.7) * halfW;
            offsetY = Math.sin(t * 2.6 + 0.7) * halfH;
        }

        Vec3d point = new Vec3d(
                MathHelper.clamp(centerX + offsetX, box.minX + 0.08, box.maxX - 0.08),
                MathHelper.clamp(baseY + offsetY, box.minY + 0.12, box.maxY - 0.1),
                MathHelper.clamp(centerZ + offsetZ, box.minZ + 0.08, box.maxZ - 0.08)
        );
        return MathAngle.calculateAngle(point);
    }

    private float bypassSpeedScale() {
        return switch (bypass.getSelected()) {
            case "HolyWorld" -> 0.82f;
            case "FunTime" -> 0.88f;
            case "SpookyTime" -> 0.92f;
            case "ReallyWorld" -> 0.95f;
            default -> 1.15f;
        };
    }

    private float bypassMaxTickStep() {
        return switch (bypass.getSelected()) {
            case "HolyWorld" -> 16.0f;
            case "FunTime" -> 20.0f;
            case "SpookyTime" -> 22.0f;
            case "ReallyWorld" -> 26.0f;
            default -> 45.0f;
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
