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
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.math.TaskPriority;

@FunctionRegister(name = "AimBot", category = ModuleCategory.COMBAT, description = "Плавная наводка прицела на цель без атаки")
public class AimBot extends ModuleStructure {
    private final SliderSettings range = new SliderSettings("Дистанция", "Максимальная дистанция наводки")
            .range(2.0f, 8.0f)
            .setValue(4.5f);
    private final SliderSettings fov = new SliderSettings("Fov", "Угол захвата цели от прицела")
            .range(10.0f, 360.0f)
            .setValue(120.0f);
    private final SliderSettings speed = new SliderSettings("Скорость", "Скорость доводки прицела в градусах за тик")
            .range(1.0f, 20.0f)
            .setValue(8.0f);
    private final MultiSelectSetting targetType = new MultiSelectSetting("Цели", "Фильтр отслеживаемых сущностей")
            .value("Игроки", "Мобы", "Животные", "Друзья", "Стойки для брони", "Голые инвинки", "Инвизки", "Стойки")
            .selected("Игроки");
    private final BooleanSetting walls = new BooleanSetting("Сквозь стены", "Держать цель даже без прямой видимости")
            .setValue(false);
    private final BooleanSetting moveFix = new BooleanSetting("Коррекция движения", "Привязывать движение к углу наводки")
            .setValue(true);

    private final RotateConstructor smooth = new RotateConstructor("AimBot") {
        @Override
        public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
            Angle delta = MathAngle.calculateDelta(currentAngle, targetAngle);
            float step = capStep(speed.getValue());
            float yaw = currentAngle.getYaw() + clampToward(step, delta.getYaw());
            float pitch = MathHelper.clamp(currentAngle.getPitch() + clampToward(step * 0.8f, delta.getPitch()), -90f, 90f);
            return new Angle(yaw, pitch);
        }

        @Override
        public Vec3d randomValue() {
            return Vec3d.ZERO;
        }
    };

    public LivingEntity target;

    public AimBot() {
        settings(range, fov, speed, targetType, walls, moveFix);
    }

    public static AimBot getInstance() {
        return Instance.get(AimBot.class);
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
        if (AngleConnection.INSTANCE.isControlledBy(this)) {
            AngleConnection.INSTANCE.startReturning();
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
                AngleConnection.INSTANCE.startReturning();
            }
            return;
        }
        Angle angle = aimAngle(target);
        AngleConnection.INSTANCE.rotateTo(angle, 60,
                new AngleConfig(smooth, moveFix.isValue(), true),
                TaskPriority.HIGH_IMPORTANCE_2, this);
    }

    private Angle aimAngle(LivingEntity entity) {
        Box box = entity.getBoundingBox();
        Vec3d point = new Vec3d(
                (box.minX + box.maxX) * 0.5,
                box.minY + (box.maxY - box.minY) * 0.72,
                (box.minZ + box.maxZ) * 0.5);
        return MathAngle.calculateAngle(point);
    }

    private LivingEntity updateTarget() {
        TargetFinder.EntityFilter filter = new TargetFinder.EntityFilter(targetType.getSelected());
        float reach = range.getValue();
        if (target != null && target.isAlive() && filter.isValid(target)
                && mc.player.getEyePos().distanceTo(target.getBoundingBox().getCenter()) <= reach + 1.0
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
