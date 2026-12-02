package axelotol.modules.impl.combat;

import axelotol.events.api.EventHandler;
import axelotol.events.api.types.EventType;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConfig;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.math.TaskPriority;
import axelotol.util.repository.friend.FriendUtils;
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
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

@FunctionRegister(name = "ProjectileHelper", category = ModuleCategory.COMBAT, description = "Помогает целиться из лука, арбалета и трезубца с просчётом гравитации")
public class ProjectileHelper extends ModuleStructure {
    private static final double ARROW_DRAG = 0.99;
    private static final double ARROW_GRAVITY = 0.05;

    private final SliderSettings searchDistance = new SliderSettings("Дистанция поиска", "Радиус поиска цели вокруг игрока")
            .range(5F, 128F)
            .setValue(48F);

    private final SliderSettings fov = new SliderSettings("Fov", "Угол захвата цели")
            .range(10F, 360F)
            .setValue(120F);

    private final MultiSelectSetting targetType = new MultiSelectSetting("Тип таргета", "Фильтр целей")
            .value("Players", "Mobs", "Animals", "Armor Stand")
            .selected("Players", "Mobs", "Animals");

    private final BooleanSetting walls = new BooleanSetting("Сквозь стены", "Целиться в цели за стенами")
            .setValue(false);

    private final BooleanSetting silent = new BooleanSetting("Сайлент", "Серверная наводка без поворота камеры")
            .setValue(true);

    public LivingEntity currentTarget;

    public ProjectileHelper() {
        super();
        settings(searchDistance, fov, targetType, walls, silent);
    }

    public static ProjectileHelper getInstance() {
        return Instance.get(ProjectileHelper.class);
    }

    @Override
    public void deactivate() {
        currentTarget = null;
        if (AngleConnection.INSTANCE.isControlledBy(this)) {
            AngleConnection.INSTANCE.release(this);
        }
    }

    public LivingEntity getTarget(World world, Iterable<Entity> entities) {
        if (mc.player == null || world == null) return null;
        LivingEntity best = null;
        double maxDist = searchDistance.getValue();
        double maxDistSq = maxDist * maxDist;
        float maxFov = fov.getValue() * 0.5f;
        Vec3d eye = mc.player.getEyePos();
        Angle cam = MathAngle.cameraAngle();
        double bestScore = Double.MAX_VALUE;

        for (Entity entity : entities) {
            if (!(entity instanceof LivingEntity living) || !isValidTarget(living)) continue;
            double distSq = living.getEntityPos().squaredDistanceTo(eye);
            if (distSq > maxDistSq) continue;

            Vec3d center = living.getBoundingBox().getCenter();
            Angle delta = MathAngle.calculateDelta(cam, MathAngle.fromVec3d(center.subtract(eye)));
            float fovDist = (float) Math.hypot(delta.getYaw(), delta.getPitch());
            if (fovDist > maxFov) continue;

            if (!walls.isValue() && !canSee(eye, center)) continue;

            double score = fovDist + Math.sqrt(distSq) * 0.25;
            if (score < bestScore) {
                bestScore = score;
                best = living;
            }
        }

        currentTarget = best;
        return currentTarget;
    }

    private boolean canSee(Vec3d from, Vec3d to) {
        if (mc.world == null || mc.player == null) return false;
        HitResult result = mc.world.raycast(new RaycastContext(
                from, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player
        ));
        return result.getType() == HitResult.Type.MISS;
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

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent e) {
        if (mc.player == null || mc.world == null || e.getType() != EventType.PRE) return;

        ItemStack stack = resolveActiveProjectileStack();
        if (stack.isEmpty()) {
            currentTarget = null;
            if (AngleConnection.INSTANCE.isControlledBy(this)) {
                AngleConnection.INSTANCE.release(this);
            }
            return;
        }

        updateTarget();
        if (currentTarget == null) {
            if (AngleConnection.INSTANCE.isControlledBy(this)) {
                AngleConnection.INSTANCE.release(this);
            }
            return;
        }

        if (silent.isValue()) {
            Angle aim = solveAimAngle(currentTarget, resolveSpeed(stack));
            AngleConnection.INSTANCE.rotateTo(aim, AngleConfig.DEFAULT, TaskPriority.HIGH_IMPORTANCE_1, this);
        } else if (AngleConnection.INSTANCE.isControlledBy(this)) {
            AngleConnection.INSTANCE.release(this);
        }
    }

    @EventHandler
    public void onRender(WorldRenderEvent e) {
        if (silent.isValue() || mc.player == null || mc.world == null || mc.currentScreen != null) return;
        if (currentTarget == null || !currentTarget.isAlive()) return;
        ItemStack stack = resolveActiveProjectileStack();
        if (stack.isEmpty()) return;

        Angle desired = solveAimAngle(currentTarget, resolveSpeed(stack));
        Angle current = MathAngle.cameraAngle();
        Angle delta = MathAngle.calculateDelta(current, desired);
        mc.player.setYaw(current.getYaw() + MathHelper.clamp(delta.getYaw() * 0.35f, -18f, 18f));
        mc.player.setPitch(MathHelper.clamp(current.getPitch() + MathHelper.clamp(delta.getPitch() * 0.35f, -15f, 15f), -89.5f, 89.5f));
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
                || currentTarget.distanceTo(mc.player) > searchDistance.getValue()
                || (!walls.isValue() && !canSee(mc.player.getEyePos(), currentTarget.getBoundingBox().getCenter())))) {
            currentTarget = null;
        }
        if (currentTarget == null) {
            currentTarget = getTarget(mc.world, mc.world.getEntities());
        }
    }

    private Angle solveAimAngle(LivingEntity entity, float speed) {
        Vec3d eye = mc.player.getEyePos();
        Vec3d targetPos = entity.getEntityPos().add(0, entity.getHeight() * 0.65, 0);
        Vec3d vel = WebAura.isEntityWebbed(entity)
                ? entity.getVelocity().multiply(0.15, 0.05, 0.15)
                : entity.getVelocity();
        double vy = entity.isOnGround() ? 0.0 : vel.y;

        double estTicks = MathHelper.clamp(eye.distanceTo(targetPos) / Math.max(0.6, speed), 1.0, 90.0);
        Vec3d predicted = new Vec3d(
                targetPos.x + vel.x * estTicks,
                Math.max(entity.getY() + 0.15, targetPos.y + vy * estTicks),
                targetPos.z + vel.z * estTicks
        );

        double dx = predicted.x - eye.x;
        double dz = predicted.z - eye.z;
        double horiz = Math.hypot(dx, dz);
        float yaw = (float) MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        if (horiz < 0.25) {
            return MathAngle.fromVec3d(predicted.subtract(eye));
        }

        double[] maxSim = simulateArrowAtHoriz(eye, yaw, -45.0f, speed, horiz);
        if (maxSim[1] < 0.5) {
            float directPitch = MathAngle.fromVec3d(predicted.subtract(eye)).getPitch();
            return new Angle(yaw, MathHelper.clamp(directPitch - 12.0f, -45.0f, 80.0f));
        }

        float lo = -45.0f;
        float hi = 80.0f;
        for (int i = 0; i < 10; i++) {
            float mid = (lo + hi) * 0.5f;
            double[] sim = simulateArrowAtHoriz(eye, yaw, mid, speed, horiz);
            if (sim[1] < 0.5 || sim[0] < predicted.y) {
                hi = mid;
            } else {
                lo = mid;
            }
        }
        return new Angle(yaw, MathHelper.clamp((lo + hi) * 0.5f, -89.5f, 89.5f));
    }

    private static double[] simulateArrowAtHoriz(Vec3d eye, float yaw, float pitch, float speed, double targetHoriz) {
        Vec3d dir = new Angle(yaw, pitch).toVector();
        double px = eye.x, py = eye.y, pz = eye.z;
        double vx = dir.x * speed, vy = dir.y * speed, vz = dir.z * speed;
        double prevPy = py, prevHoriz = 0.0;
        for (int t = 1; t <= 120; t++) {
            px += vx;
            py += vy;
            pz += vz;
            vx *= ARROW_DRAG;
            vy = vy * ARROW_DRAG - ARROW_GRAVITY;
            vz *= ARROW_DRAG;
            double curHoriz = Math.hypot(px - eye.x, pz - eye.z);
            if (curHoriz >= targetHoriz) {
                double frac = (targetHoriz - prevHoriz) / Math.max(1e-6, curHoriz - prevHoriz);
                return new double[]{prevPy + (py - prevPy) * frac, 1.0};
            }
            prevPy = py;
            prevHoriz = curHoriz;
        }
        return new double[]{py, 0.0};
    }

    private float resolveSpeed(ItemStack stack) {
        if (stack.getItem() instanceof BowItem) {
            int ticks = mc.player.getItemUseTime();
            if (ticks < 4) return 3.0f;
            float pull = BowItem.getPullProgress(ticks);
            return Math.max(1.25f, pull * 3.0f);
        }
        if (stack.getItem() instanceof TridentItem) return 2.5f;
        return 3.15f;
    }
}
