package axelotol.modules.impl.combat;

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
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.math.TaskPriority;
import axelotol.util.repository.friend.FriendUtils;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

@FunctionRegister(
        name = "BowAssist",
        category = ModuleCategory.COMBAT,
        description = "Дальнобойный AimAssist с просчётом гравитации, сопротивления воздуха и упреждения для лука и арбалета"
)
public class BowAssist extends ModuleStructure {
    private static final double ARROW_DRAG = 0.99;
    private static final double ARROW_GRAVITY = 0.05;

    private final SelectSetting bypass = new SelectSetting("Обход", "Профиль обхода античита")
            .value("Обычный", "HolyWorld", "SpookyTime", "FunTime", "ReallyWorld")
            .selected("FunTime");

    private final SliderSettings range = new SliderSettings("Дистанция", "Максимальная дистанция наводки")
            .range(12.0f, 128.0f)
            .setValue(64.0f);

    private final SliderSettings fov = new SliderSettings("Fov", "Угол захвата цели от прицела")
            .range(10.0f, 360.0f)
            .setValue(120.0f);

    private final SliderSettings smoothness = new SliderSettings("Смузнес", "Плавность доводки (меньше = мягче)")
            .range(1.0f, 25.0f)
            .setValue(10.0f);

    private final BooleanSetting onlyWhenAiming = new BooleanSetting("Только при прицеле", "Наводит только при натяжении лука или с заряженным арбалетом")
            .setValue(true);

    private final BooleanSetting leadTarget = new BooleanSetting("Упреждение цели", "Учитывает скорость движения цели в полёте стрелы")
            .setValue(true);

    private final SliderSettings heightOffset = new SliderSettings("Высота точки", "Куда целиться по высоте хитбокса (0.72 = грудь/голова)")
            .range(0.25f, 0.95f)
            .setValue(0.72f);

    private final MultiSelectSetting targetType = new MultiSelectSetting("Цели", "Фильтр отслеживаемых сущностей")
            .value("Игроки", "Мобы", "Животные", "Друзья", "Голые инвинки", "Инвизки")
            .selected("Игроки");

    private final BooleanSetting walls = new BooleanSetting("Сквозь стены", "Держать цель даже без прямой видимости")
            .setValue(false);

    private final BooleanSetting moveFix = new BooleanSetting("Коррекция движения", "Привязывать движение к углу наводки")
            .setValue(true);

    private final BooleanSetting silent = new BooleanSetting("Сайлент", "Только серверная наводка без поворота камеры")
            .setValue(false);

    private final RotateConstructor smoothConstructor = new RotateConstructor("BowAssist") {
        @Override
        public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
            Angle delta = MathAngle.calculateDelta(currentAngle, targetAngle);
            float factor = shapedFactor(delta);
            float maxStep = bypassMaxTickStep();
            float yawStep = MathHelper.clamp(delta.getYaw() * factor, -maxStep, maxStep);
            float pitchStep = MathHelper.clamp(delta.getPitch() * factor * 0.9f, -maxStep * 0.85f, maxStep * 0.85f);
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
    private long lastFrameNs;
    private boolean wasAiming;

    public BowAssist() {
        settings(bypass, range, fov, smoothness, onlyWhenAiming, leadTarget, heightOffset, targetType, walls, moveFix, silent);
    }

    public static BowAssist getInstance() {
        return Instance.get(BowAssist.class);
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
        wasAiming = false;
        if (AngleConnection.INSTANCE.isControlledBy(this)) {
            AngleConnection.INSTANCE.release(this);
        }
    }

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent event) {
        if (!isState() || event.getType() != EventType.PRE) return;
        if (mc.player == null || mc.world == null) return;

        if (!isHoldingBowOrCrossbow()) {
            release();
            return;
        }

        if (wasAiming && isStillValidTarget(target)) {
            // Keep locked on current target while drawing/aiming so TargetESP, camera, and shot never split
        } else {
            target = findBestTarget();
        }
        float projectileSpeed = resolveActiveProjectileSpeed();
        if (target == null || projectileSpeed <= 0f) {
            wasAiming = false;
            lastFrameNs = System.nanoTime();
            if (AngleConnection.INSTANCE.isControlledBy(this)) {
                AngleConnection.INSTANCE.release(this);
            }
            return;
        }

        if (!wasAiming) {
            wasAiming = true;
            lastFrameNs = System.nanoTime();
        }

        if (silent.isValue()) {
            Angle angle = solveBallisticAngle(target, projectileSpeed);
            if (angle != null) {
                AngleConnection.INSTANCE.rotateTo(angle, 60,
                        new AngleConfig(smoothConstructor, moveFix.isValue(), true),
                        TaskPriority.HIGH_IMPORTANCE_2, this);
            }
        } else if (AngleConnection.INSTANCE.isControlledBy(this)) {
            AngleConnection.INSTANCE.release(this);
        }
    }

    @EventHandler
    public void onRender(WorldRenderEvent event) {
        if (!isState() || silent.isValue()) return;
        if (mc.player == null || mc.world == null || mc.currentScreen != null) return;
        if (target == null || !target.isAlive()) return;

        float projectileSpeed = resolveActiveProjectileSpeed();
        if (projectileSpeed <= 0f) return;

        long now = System.nanoTime();
        float dt = lastFrameNs == 0L ? 0.016f : MathHelper.clamp((now - lastFrameNs) / 1_000_000_000.0f, 0.001f, 0.05f);
        lastFrameNs = now;

        Angle desired = solveBallisticAngle(target, projectileSpeed);
        if (desired == null) return;

        Angle current = MathAngle.cameraAngle();
        Angle delta = MathAngle.calculateDelta(current, desired);
        float totalDeg = (float) Math.hypot(delta.getYaw(), delta.getPitch());

        float rate = smoothness.getValue() * 1.45f * bypassSpeedScale(totalDeg);
        float alpha = 1.0f - (float) Math.exp(-rate * dt);

        float maxDegPerFrame = bypassMaxTickStep() * (dt * 20.0f);
        float yawDelta = MathHelper.clamp(delta.getYaw() * alpha, -maxDegPerFrame, maxDegPerFrame);
        float pitchDelta = MathHelper.clamp(delta.getPitch() * alpha, -maxDegPerFrame, maxDegPerFrame);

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

    private boolean isStillValidTarget(LivingEntity entity) {
        if (mc.player == null || !isValidTarget(entity)) return false;
        double maxDist = range.getValue();
        Vec3d eye = mc.player.getEyePos();
        if (entity.getEntityPos().squaredDistanceTo(eye) > maxDist * maxDist) return false;
        return walls.isValue() || canSee(eye, entity.getBoundingBox().getCenter());
    }

    private boolean isHoldingBowOrCrossbow() {
        if (mc.player == null) return false;
        ItemStack main = mc.player.getMainHandStack();
        ItemStack off = mc.player.getOffHandStack();
        return main.getItem() instanceof BowItem || main.getItem() instanceof CrossbowItem
                || off.getItem() instanceof BowItem || off.getItem() instanceof CrossbowItem;
    }

    private float resolveActiveProjectileSpeed() {
        if (mc.player == null) return -1f;
        ItemStack active = mc.player.isUsingItem() ? mc.player.getActiveItem() : ItemStack.EMPTY;
        if (active.getItem() instanceof BowItem) {
            int useTicks = mc.player.getItemUseTime();
            if (useTicks < 4) {
                return 3.0f;
            }
            float pull = BowItem.getPullProgress(useTicks);
            return Math.max(1.25f, pull * 3.0f);
        }
        if (active.getItem() instanceof CrossbowItem) {
            return 3.15f;
        }

        ItemStack main = mc.player.getMainHandStack();
        ItemStack off = mc.player.getOffHandStack();
        if (main.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(main)) {
            return 3.15f;
        }
        if (off.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(off)) {
            return 3.15f;
        }

        if (onlyWhenAiming.isValue()) {
            return -1f;
        }
        if (main.getItem() instanceof BowItem || off.getItem() instanceof BowItem) {
            return 3.0f;
        }
        if (main.getItem() instanceof CrossbowItem || off.getItem() instanceof CrossbowItem) {
            return 3.15f;
        }
        return -1f;
    }

    private Angle solveBallisticAngle(LivingEntity entity, float speed) {
        if (mc.player == null) return null;
        Vec3d eye = mc.player.getEyePos();
        Box box = entity.getBoundingBox();
        Vec3d baseTarget = new Vec3d(
                (box.minX + box.maxX) * 0.5,
                box.minY + (box.maxY - box.minY) * heightOffset.getValue(),
                (box.minZ + box.maxZ) * 0.5
        );

        Vec3d vel = leadTarget.isValue() ? entity.getVelocity() : Vec3d.ZERO;
        if (WebAura.isEntityWebbed(entity)) {
            vel = vel.multiply(0.15, 0.05, 0.15);
        }
        double vy = entity.isOnGround() ? 0.0 : vel.y;

        double baseDist = eye.distanceTo(baseTarget);
        double estTicks = MathHelper.clamp(baseDist / Math.max(0.6, speed), 1.0, 90.0);

        Vec3d predicted = new Vec3d(
                baseTarget.x + vel.x * estTicks,
                Math.max(entity.getY() + 0.15, baseTarget.y + vy * estTicks),
                baseTarget.z + vel.z * estTicks
        );

        double dx = predicted.x - eye.x;
        double dz = predicted.z - eye.z;
        double horiz = Math.hypot(dx, dz);
        float yaw = (float) MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        if (horiz < 0.25) {
            return MathAngle.fromVec3d(predicted.subtract(eye));
        }

        // Check if target is reachable at -45 deg; if not (e.g. partial draw at long range), fall back smoothly
        double[] maxRangeSim = simulateArrowAtHoriz(eye, yaw, -45.0f, speed, horiz);
        if (maxRangeSim[1] < 0.5) {
            float directPitch = MathAngle.fromVec3d(predicted.subtract(eye)).getPitch();
            return new Angle(yaw, MathHelper.clamp(directPitch - 12.0f, -45.0f, 80.0f));
        }

        // Binary search pitch in [-45°, +80°] (in MC negative pitch = aiming UP)
        float lo = -45.0f;
        float hi = 80.0f;
        for (int iter = 0; iter < 11; iter++) {
            float mid = (lo + hi) * 0.5f;
            double[] sim = simulateArrowAtHoriz(eye, yaw, mid, speed, horiz);
            double simY = sim[0];
            boolean reached = sim[1] > 0.5;
            if (!reached || simY < predicted.y) {
                hi = mid; // aim higher (more negative pitch)
            } else {
                lo = mid; // aim lower
            }
        }

        float solvedPitch = (lo + hi) * 0.5f;
        // Re-evaluate flight ticks once with solved pitch for cleaner lead at long range
        if (leadTarget.isValue()) {
            double[] sim = simulateArrowAtHoriz(eye, yaw, solvedPitch, speed, horiz);
            double refinedTicks = sim[2];
            predicted = new Vec3d(
                    baseTarget.x + vel.x * refinedTicks,
                    Math.max(entity.getY() + 0.15, baseTarget.y + vy * refinedTicks),
                    baseTarget.z + vel.z * refinedTicks
            );
            dx = predicted.x - eye.x;
            dz = predicted.z - eye.z;
            horiz = Math.hypot(dx, dz);
            yaw = (float) MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
            lo = -45.0f;
            hi = 80.0f;
            for (int iter = 0; iter < 8; iter++) {
                float mid = (lo + hi) * 0.5f;
                double[] rsim = simulateArrowAtHoriz(eye, yaw, mid, speed, horiz);
                if (rsim[1] < 0.5 || rsim[0] < predicted.y) {
                    hi = mid;
                } else {
                    lo = mid;
                }
            }
            solvedPitch = (lo + hi) * 0.5f;
        }

        return new Angle(yaw, MathHelper.clamp(solvedPitch, -89.5f, 89.5f));
    }

    private static double[] simulateArrowAtHoriz(Vec3d eye, float yaw, float pitch, float speed, double targetHoriz) {
        Vec3d dir = new Angle(yaw, pitch).toVector();
        double px = eye.x;
        double py = eye.y;
        double pz = eye.z;
        double vx = dir.x * speed;
        double vy = dir.y * speed;
        double vz = dir.z * speed;

        double prevPy = py;
        double prevHoriz = 0.0;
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
                double interpY = prevPy + (py - prevPy) * frac;
                return new double[]{interpY, 1.0, (t - 1) + frac};
            }
            prevPy = py;
            prevHoriz = curHoriz;
        }
        return new double[]{py, 0.0, 120.0};
    }

    private LivingEntity findBestTarget() {
        if (mc.player == null || mc.world == null) return null;
        double maxDist = range.getValue();
        double maxDistSq = maxDist * maxDist;
        float maxFov = fov.getValue() * 0.5f;
        Vec3d eye = mc.player.getEyePos();
        Angle cam = MathAngle.cameraAngle();

        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;

        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof LivingEntity living)) continue;
            if (!isValidTarget(living)) continue;

            double distSq = living.getEntityPos().squaredDistanceTo(eye);
            if (distSq > maxDistSq) continue;

            Vec3d center = living.getBoundingBox().getCenter();
            Angle toTarget = MathAngle.fromVec3d(center.subtract(eye));
            Angle delta = MathAngle.calculateDelta(cam, toTarget);
            float fovDist = (float) Math.hypot(delta.getYaw(), delta.getPitch());
            if (fovDist > maxFov) continue;

            if (!walls.isValue() && !canSee(eye, center)) continue;

            double score = fovDist + Math.sqrt(distSq) * 0.25;
            if (score < bestScore) {
                bestScore = score;
                best = living;
            }
        }
        return best;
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
        if (entity instanceof PlayerEntity player) {
            if (AntiBot.isBot(player)) return false;
            if (FriendUtils.isFriend(player) && !targetType.isSelected("Друзья")) return false;
            if (player.isInvisible()) {
                boolean hasArmor = !player.getEquippedStack(net.minecraft.entity.EquipmentSlot.HEAD).isEmpty()
                        || !player.getEquippedStack(net.minecraft.entity.EquipmentSlot.CHEST).isEmpty()
                        || !player.getEquippedStack(net.minecraft.entity.EquipmentSlot.LEGS).isEmpty()
                        || !player.getEquippedStack(net.minecraft.entity.EquipmentSlot.FEET).isEmpty();
                if (!hasArmor && !targetType.isSelected("Голые инвинки")) return false;
                if (hasArmor && !targetType.isSelected("Инвизки")) return false;
            }
            return targetType.isSelected("Игроки");
        }
        if (entity instanceof MobEntity) return targetType.isSelected("Мобы");
        if (entity instanceof AnimalEntity) return targetType.isSelected("Животные");
        return false;
    }

    private float shapedFactor(Angle delta) {
        float abs = (float) Math.hypot(delta.getYaw(), delta.getPitch());
        float base = MathHelper.clamp(smoothness.getValue() * 0.06f, 0.08f, 0.9f);
        return MathHelper.clamp(base * (abs > 15f ? 1.25f : 1.0f), 0.06f, 0.95f);
    }

    private float bypassSpeedScale(float totalDeg) {
        return switch (bypass.getSelected()) {
            case "HolyWorld" -> totalDeg > 35f ? 1.15f : 0.9f;
            case "SpookyTime" -> totalDeg > 30f ? 1.05f : 0.8f;
            case "ReallyWorld" -> 1.1f;
            case "Обычный" -> 1.35f;
            default -> 1.0f;
        };
    }

    private float bypassMaxTickStep() {
        return switch (bypass.getSelected()) {
            case "SpookyTime" -> 18f;
            case "HolyWorld" -> 24f;
            case "FunTime" -> 28f;
            case "ReallyWorld" -> 35f;
            default -> 60f;
        };
    }

    private boolean bypassUsesGcd() {
        return !"Обычный".equals(bypass.getSelected());
    }
}
