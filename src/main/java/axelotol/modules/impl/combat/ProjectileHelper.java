package axelotol.modules.impl.combat;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.TridentItem;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.EventType;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConfig;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.math.TaskPriority;
import axelotol.util.repository.friend.FriendUtils;

@FunctionRegister(name = "ProjectileHelper", category = ModuleCategory.COMBAT, description = "Помогает использовать метательные предметы")
public class ProjectileHelper extends ModuleStructure {

    private final SliderSettings searchDistance = new SliderSettings("Дистанция поиска", "Радиус поиска цели вокруг игрока")
            .setValue(24).range(5F, 64F);

    private final MultiSelectSetting targetType = new MultiSelectSetting("Тип таргета", "Фильтрует цели по типу")
            .value("Players", "Mobs", "Animals", "Armor Stand")
            .selected("Players", "Mobs", "Animals");

    private LivingEntity currentTarget;

    public ProjectileHelper() {
        super();
        settings(searchDistance, targetType);
    }
    public LivingEntity getTarget(World world, Iterable<Entity> entities) {
        if (mc.player == null || world == null) return null;
        LivingEntity nearestTarget = null;
        double maxDist = searchDistance.getValue();
        double nearestDistSq = maxDist * maxDist;
        Vec3d playerPos = mc.player.getEntityPos();

        for (Entity entity : entities) {
            if (!(entity instanceof LivingEntity living) || !isValidTarget(living)) continue;
            double distSq = living.getEntityPos().squaredDistanceTo(playerPos);
            if (distSq < nearestDistSq) {
                nearestDistSq = distSq;
                nearestTarget = living;
            }
        }

        currentTarget = nearestTarget;
        return currentTarget;
    }
    private boolean isValidTarget(LivingEntity entity) {
        if (entity == null || entity == mc.player || !entity.isAlive()) return false;
        if (FriendUtils.isFriend(entity)) return false;
        if (entity instanceof PlayerEntity player && AntiBot.isBot(player)) return false;

        if (entity instanceof PlayerEntity) return targetType.isSelected("Players");
        if (entity instanceof MobEntity) return targetType.isSelected("Mobs");
        if (entity instanceof AnimalEntity) return targetType.isSelected("Animals");
        if (entity instanceof ArmorStandEntity) return targetType.isSelected("Armor Stand");
        return false;
    }
    public Vec3d getPredictedPosition(LivingEntity target, Vec3d shooterPos, float projectileSpeed, float gravity) {
        Vec3d targetPos = target.getEntityPos().add(0, target.getHeight() * 0.55, 0);
        Vec3d targetVelocity = WebAura.isEntityWebbed(target)
                ? target.getVelocity().multiply(0.15, 0.05, 0.15)
                : target.getVelocity();
        Vec3d delta = targetPos.subtract(shooterPos);

        double a = projectileSpeed * projectileSpeed - targetVelocity.lengthSquared();
        double b = -2 * delta.dotProduct(targetVelocity);
        double c = -delta.lengthSquared();

        double t;
        double discriminant = b * b - 4 * a * c;
        if (discriminant > 0 && Math.abs(a) > 1e-4) {
            double sqrtD = Math.sqrt(discriminant);
            double t1 = (-b + sqrtD) / (2 * a);
            double t2 = (-b - sqrtD) / (2 * a);
            t = Math.max(t1, t2);
        } else {
            t = delta.length() / Math.max(0.5f, projectileSpeed);
        }
        t = MathHelper.clamp(t, 0.0, 45.0);

        Vec3d predicted = targetPos.add(targetVelocity.multiply(t));
        return predicted.add(0, 0.5 * gravity * t * t, 0);
    }

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent e) {
        if (mc.player == null || mc.world == null || e.getType() != EventType.PRE) return;
        BowAssist bowAssist = BowAssist.getInstance();
        if (bowAssist != null && bowAssist.isState()) {
            currentTarget = null;
            if (AngleConnection.INSTANCE.isControlledBy(this)) {
                AngleConnection.INSTANCE.release(this);
            }
            return;
        }

        ItemStack stack = resolveActiveProjectileStack();
        if (stack.isEmpty()) {
            currentTarget = null;
            return;
        }

        updateTarget();
        if (currentTarget != null) {
            performAim(stack);
        }
    }

    private ItemStack resolveActiveProjectileStack() {
        if (mc.player.isUsingItem()) {
            ItemStack active = mc.player.getActiveItem();
            if (active.getItem() instanceof BowItem || active.getItem() instanceof TridentItem) {
                return active;
            }
        }
        ItemStack main = mc.player.getMainHandStack();
        if (main.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(main)) return main;
        ItemStack off = mc.player.getOffHandStack();
        if (off.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(off)) return off;
        return ItemStack.EMPTY;
    }
    private void updateTarget() {
        if (currentTarget != null && (!isValidTarget(currentTarget)
                || currentTarget.distanceTo(mc.player) > searchDistance.getValue())) {
            currentTarget = null;
        }
        if (currentTarget == null) {
            currentTarget = getTarget(mc.world, mc.world.getEntities());
        }
    }
    private void performAim(ItemStack stack) {
        Vec3d shooterPos = mc.player.getEyePos();
        float projectileSpeed = resolveSpeed(stack);
        float gravity = 0.05f;

        Vec3d predictedPos = getPredictedPosition(currentTarget, shooterPos, projectileSpeed, gravity);
        double dx = predictedPos.x - shooterPos.x;
        double dy = predictedPos.y - shooterPos.y;
        double dz = predictedPos.z - shooterPos.z;
        double distanceXZ = Math.sqrt(dx * dx + dz * dz);

        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90f;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, distanceXZ));

        AngleConnection.INSTANCE.rotateTo(
                new Angle(yaw, MathHelper.clamp(pitch, -90f, 90f)),
                AngleConfig.DEFAULT,
                TaskPriority.HIGH_IMPORTANCE_1,
                this
        );
    }

    private float resolveSpeed(ItemStack stack) {
        if (stack.getItem() instanceof BowItem) {
            float pull = BowItem.getPullProgress(mc.player.getItemUseTime());
            return Math.max(0.6f, pull * 3.0f);
        }
        if (stack.getItem() instanceof TridentItem) return 2.5f;
        return 3.15f;
    }
}
