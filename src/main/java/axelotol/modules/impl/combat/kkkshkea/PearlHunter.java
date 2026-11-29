package axelotol.modules.impl.combat.kkkshkea;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import axelotol.events.impl.EntitySpawnEvent;
import axelotol.modules.impl.combat.kkkkk;
import axelotol.modules.impl.combat.kkkshkea.impl.LinearConstructor;
import axelotol.modules.impl.combat.kkkshkea.impl.RotateConstructor;
import axelotol.util.IMinecraft;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.math.TaskPriority;
import axelotol.util.repository.friend.FriendUtils;
import axelotol.util.string.PlayerInteractionHelper;

import java.util.List;
import java.util.Optional;

public class PearlHunter implements IMinecraft {
    private static final double MIN_IMPACT_DIST_SQ = 12.25;
    private static final int MAX_WAIT_VELOCITY_TICKS = 3;
    private static final int MAX_AIM_TICKS = 10;
    private static final double THROW_ACCURACY_SQ = 0.64;
    private static final double MAX_UNOBSTRUCTED_ERR_SQ = 25.0;
    private static final float DEG_TO_RAD = 0.017453292F;

    private final kkkkk aura;
    private final RotateConstructor legitRotation = new RotateConstructor("Pearl") {
        @Override
        public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
            float yawDelta = MathHelper.wrapDegrees(targetAngle.getYaw() - currentAngle.getYaw());
            float pitchDelta = targetAngle.getPitch() - currentAngle.getPitch();
            float dist = (float) Math.hypot(yawDelta, pitchDelta);
            if (dist < 1e-3f) return targetAngle;
            float maxYaw = capStep(88f);
            float maxPitch = capStep(58f);
            boolean withinStep = Math.abs(yawDelta) <= maxYaw && Math.abs(pitchDelta) <= maxPitch;
            float speed = withinStep ? 1.0f : 0.95f;
            float stepYaw = clampToward(MathHelper.clamp(yawDelta, -maxYaw, maxYaw) * speed, yawDelta);
            float stepPitch = clampToward(MathHelper.clamp(pitchDelta, -maxPitch, maxPitch) * speed, pitchDelta);
            return new Angle(
                    MathHelper.wrapDegrees(currentAngle.getYaw() + stepYaw),
                    MathHelper.clamp(currentAngle.getPitch() + stepPitch, -90f, 90f));
        }

        @Override
        public Vec3d randomValue() {
            return Vec3d.ZERO;
        }
    };

    private State state = State.IDLE;
    private EnderPearlEntity trackedPearl;
    private LivingEntity trackedOwner;
    private float targetYaw;
    private float targetPitch;
    private int savedSlot = -1;
    private int pearlSlot = -1;
    private boolean fromInv;
    private boolean offhand;
    private int delayTicks;
    private int waitVelocityTicks;
    private int aimTicks;
    private int throwRetries;
    private int lastPearlId = -1;
    private long lastThrow;
    private Vec3d impactPoint;
    private Landing lastPearlLanding;
    private int lastPearlLandingAge = -1;
    private int lastAimAge = Integer.MIN_VALUE;
    private double bestLandingErrorSq;
    private boolean aimValid;

    private record Landing(Vec3d pos, int ticks) {}

    private record AimSolution(float yaw, float pitch, Landing landing) {}

    private enum State {
        IDLE, TRACKING, AIMING, THROW, RESTORE
    }

    public PearlHunter(kkkkk aura) {
        this.aura = aura;
    }

    public boolean isActive() {
        return state == State.TRACKING || state == State.AIMING || state == State.THROW;
    }

    public boolean isBusy() {
        return state != State.IDLE;
    }

    private LivingEntity resolveTargetCandidate() {
        if (kkkkk.target != null && kkkkk.target.isAlive()) return kkkkk.target;
        if (aura.lastTarget != null && aura.lastTarget.isAlive()
                && System.currentTimeMillis() - aura.getLastTargetTimeMs() <= 6000L) {
            return aura.lastTarget;
        }
        return axelotol.modules.impl.combat.CombatLock.resolveSharedTarget(aura.getLookRange().getValue() + 6.0f, true);
    }

    public void onEntitySpawn(EntitySpawnEvent event) {
        if (!aura.isState() || !aura.getPearlTargetEnabled().isValue()) return;
        if (mc.player == null || mc.world == null) return;
        if (!(event.getEntity() instanceof EnderPearlEntity pearl)) return;
        tryTrackPearl(pearl, true);
    }

    private boolean tryTrackPearl(EnderPearlEntity pearl, boolean immediateRotate) {
        if (pearl == null || !pearl.isAlive() || pearl.getId() == lastPearlId) return false;
        if (System.currentTimeMillis() - lastThrow < 400L) return false;
        if (mc.player.getItemCooldownManager().isCoolingDown(Items.ENDER_PEARL.getDefaultStack())) return false;
        if (mc.player.getHealth() <= aura.getPearlMinHp().getValue()) return false;
        if (state != State.IDLE) return false;

        LivingEntity currentTarget = resolveTargetCandidate();
        if (currentTarget == null) return false;

        Entity owner = pearl.getOwner();
        if (owner == mc.player) return false;
        if (owner instanceof LivingEntity living && FriendUtils.isFriend(living.getName().getString())) return false;

        double targetDist = pearl.getEntityPos().distanceTo(currentTarget.getEyePos());
        double selfDist = pearl.getEntityPos().distanceTo(mc.player.getEyePos());
        boolean matched = owner == currentTarget
                || (owner == null && targetDist <= 6.0 && (targetDist <= selfDist + 0.6 || selfDist > 1.35));
        if (!matched) return false;
        if (mc.player.distanceTo(pearl) > aura.getPearlMaxDist().getValue() + 4.0f) return false;
        if (resolvePearlSlot() == -1 && !hasOffhandPearl()) return false;

        trackedPearl = pearl;
        trackedOwner = currentTarget;
        lastPearlId = pearl.getId();
        impactPoint = null;
        lastPearlLanding = null;
        lastPearlLandingAge = -1;
        lastAimAge = Integer.MIN_VALUE;
        bestLandingErrorSq = Double.MAX_VALUE;
        waitVelocityTicks = MAX_WAIT_VELOCITY_TICKS;
        delayTicks = Math.max(0, Math.round(aura.getPearlDelay().getValue()));
        aimTicks = MAX_AIM_TICKS;
        state = State.TRACKING;
        aura.onPearlHunterStart();
        if (pearl.getVelocity().lengthSquared() >= 0.005) {
            aimValid = updateImpactAim();
            if (immediateRotate && aimValid && AngleConnection.INSTANCE.getLastTickAge() == mc.player.age) {
                onRotationUpdate();
                AngleConnection.INSTANCE.update();
            }
        } else {
            aimValid = false;
        }
        return true;
    }

    private Vec3d spawnOrigin() {
        return new Vec3d(mc.player.getX(), mc.player.getEyeY() - 0.10000000149011612, mc.player.getZ());
    }

    private Vec3d entityVelocity(LivingEntity entity) {
        if (entity == null) return Vec3d.ZERO;
        if (entity == mc.player) return mc.player.getMovement();
        Vec3d delta = new Vec3d(entity.getX() - entity.lastX, entity.getY() - entity.lastY, entity.getZ() - entity.lastZ);
        if (delta.lengthSquared() > 1.0E-5 && delta.lengthSquared() < 9.0) return delta;
        Vec3d vel = entity.getVelocity();
        return vel.lengthSquared() < 9.0 ? vel : Vec3d.ZERO;
    }

    private boolean updateImpactAim() {
        if (mc.player == null || mc.world == null) return false;
        if (lastAimAge == mc.player.age && impactPoint != null) return aimValid;
        lastAimAge = mc.player.age;

        boolean pearlAlive = trackedPearl != null && trackedPearl.isAlive();
        if (pearlAlive) {
            Landing impact = predictImpact(trackedPearl, trackedOwner);
            if (impact != null) {
                lastPearlLanding = impact;
                lastPearlLandingAge = mc.player.age;
            }
        }
        if (lastPearlLanding == null) {
            aimValid = false;
            return false;
        }

        int elapsed = Math.max(0, mc.player.age - lastPearlLandingAge);
        int enemyTicks = pearlAlive ? lastPearlLanding.ticks() : Math.max(0, lastPearlLanding.ticks() - elapsed);
        Vec3d basePos = lastPearlLanding.pos();
        Vec3d origin = spawnOrigin();

        AimSolution initial = solveTrajectory(origin, basePos);
        int totalSelfTicks = initial.landing().ticks() + Math.max(0, delayTicks);
        Vec3d ledPos = leadTargetPosition(basePos, enemyTicks, totalSelfTicks, pearlAlive);
        AimSolution best = initial;
        Vec3d finalTarget = basePos;
        if (ledPos.squaredDistanceTo(basePos) > 0.01) {
            AimSolution ledSol = solveTrajectory(origin, ledPos);
            if (ledSol.landing().pos().squaredDistanceTo(ledPos) <= initial.landing().pos().squaredDistanceTo(basePos) + 1.0) {
                best = ledSol;
                finalTarget = ledPos;
            }
        }

        impactPoint = finalTarget;
        bestLandingErrorSq = best.landing().pos().squaredDistanceTo(impactPoint);
        double maxDist = aura.getPearlMaxDist().getValue();
        double distSq = mc.player.getEntityPos().squaredDistanceTo(impactPoint);
        double minDistSq = state == State.TRACKING ? MIN_IMPACT_DIST_SQ : 9.0;
        double maxAllowed = state == State.TRACKING ? maxDist : maxDist + 4.0;
        if (distSq < minDistSq || distSq > maxAllowed * maxAllowed || bestLandingErrorSq > MAX_UNOBSTRUCTED_ERR_SQ) {
            aimValid = false;
            return false;
        }
        if (best.landing().pos().squaredDistanceTo(mc.player.getEntityPos()) < 9.0) {
            aimValid = false;
            return false;
        }

        targetYaw = best.yaw();
        targetPitch = best.pitch();
        aimValid = true;
        return true;
    }

    public void onRotationUpdate() {
        if (!isActive() || mc.player == null) return;
        if (state == State.TRACKING && trackedPearl != null && trackedPearl.isAlive()
                && trackedPearl.getVelocity().lengthSquared() < 0.005 && waitVelocityTicks > 0) {
            return;
        }
        aimValid = updateImpactAim();
        if (!aimValid) return;
        Angle targetAngle = new Angle(targetYaw, targetPitch);
        boolean packetMode = aura.getPearlMode().isSelected("Пакетный");
        AngleConfig baseCfg = aura.getRotationConfig();
        AngleConfig config = packetMode
                ? new AngleConfig(LinearConstructor.INSTANCE, true, false)
                : new AngleConfig(legitRotation, baseCfg.moveCorrection, baseCfg.freeCorrection);
        AngleConnection.INSTANCE.rotateTo(targetAngle, 2, config, TaskPriority.CRITICAL_FOR_USER_PROTECTION, aura);
        AngleConnection.INSTANCE.setRampUpFactor(1.0f);
    }

    private boolean isAngleClose(float maxDeg) {
        Angle current = AngleConnection.INSTANCE.getCurrentAngle();
        if (current == null) return false;
        float yawErr = Math.abs(MathHelper.wrapDegrees(current.getYaw() - targetYaw));
        float pitchErr = Math.abs(current.getPitch() - targetPitch);
        return yawErr <= maxDeg && pitchErr <= maxDeg;
    }

    private boolean isThrowAccurate() {
        if (!aimValid || impactPoint == null || mc.player == null) return false;
        Angle current = AngleConnection.INSTANCE.getCurrentAngle();
        if (current == null) return false;
        float yawErr = Math.abs(MathHelper.wrapDegrees(current.getYaw() - targetYaw));
        float pitchErr = Math.abs(current.getPitch() - targetPitch);
        if (yawErr <= 0.45f && pitchErr <= 0.45f) return true;
        if (yawErr > 2.5f || pitchErr > 1.5f) return false;
        Vec3d land = simulate(spawnOrigin(), current.getYaw(), current.getPitch()).pos();
        return land.squaredDistanceTo(impactPoint) <= Math.max(THROW_ACCURACY_SQ, bestLandingErrorSq + 0.25);
    }

    public void tick() {
        if (state == State.RESTORE) {
            restoreSlot();
            reset();
            return;
        }
        if (!aura.isState() || !aura.getPearlTargetEnabled().isValue()
                || mc.player == null || mc.world == null) {
            if (state != State.IDLE) reset();
            return;
        }
        if (state != State.THROW && (mc.player.getHealth() <= aura.getPearlMinHp().getValue()
                || mc.player.getItemCooldownManager().isCoolingDown(Items.ENDER_PEARL.getDefaultStack()))) {
            if (state != State.IDLE) reset();
            return;
        }
        if (state == State.IDLE) {
            for (Entity entity : mc.world.getEntities()) {
                if (entity instanceof EnderPearlEntity pearl && pearl.age <= 4 && tryTrackPearl(pearl, false)) {
                    break;
                }
            }
        }

        if (state == State.TRACKING) {
            aura.triggerPearlPause(3);
            if (trackedPearl != null && trackedPearl.isAlive()
                    && trackedPearl.getVelocity().lengthSquared() < 0.005 && --waitVelocityTicks > 0) {
                return;
            }
            aimValid = updateImpactAim();
            if (!aimValid) {
                reset();
                return;
            }
            if (delayTicks > 0) {
                delayTicks--;
                return;
            }
            aimTicks = aura.getPearlMode().isSelected("Пакетный") ? 3 : MAX_AIM_TICKS;
            state = State.AIMING;
        }

        if (state == State.AIMING) {
            aura.triggerPearlPause(3);
            aimValid = updateImpactAim();
            if (!aimValid) {
                reset();
                return;
            }
            if (AngleConnection.INSTANCE.getCurrentAngle() == null) {
                onRotationUpdate();
                AngleConnection.INSTANCE.update();
            }
            boolean ready = isThrowAccurate() || (--aimTicks <= 0 && isAngleClose(3.5f));
            if (!ready) {
                if (aimTicks <= 0) reset();
                return;
            }
            beginSwapAndThrow();
            return;
        }

        if (state == State.THROW) {
            aura.triggerPearlPause(3);
            updateImpactAim();
            completePendingThrow();
        }
    }

    private void beginSwapAndThrow() {
        if (mc.player == null || mc.interactionManager == null) {
            reset();
            return;
        }
        if (hasOffhandPearl()) {
            offhand = true;
            fromInv = false;
            pearlSlot = -1;
            if (usePearl(Hand.OFF_HAND)) {
                lastThrow = System.currentTimeMillis();
                reset();
            } else {
                throwRetries = 2;
                state = State.THROW;
            }
            return;
        }

        offhand = false;
        pearlSlot = resolvePearlSlot();
        if (pearlSlot == -1) {
            reset();
            return;
        }
        savedSlot = axelotol.modules.impl.combat.CombatLock.baselineSlot();
        fromInv = pearlSlot >= 9;
        boolean packetMode = aura.getPearlMode().isSelected("Пакетный");

        if (packetMode) {
            if (fromInv) {
                InventoryUtils.click(pearlSlot, savedSlot, SlotActionType.SWAP);
                boolean thrown = usePearl(Hand.MAIN_HAND);
                InventoryUtils.click(pearlSlot, savedSlot, SlotActionType.SWAP);
                InventoryUtils.closeScreen();
                fromInv = false;
                savedSlot = -1;
                if (thrown) lastThrow = System.currentTimeMillis();
            } else {
                InventoryUtils.selectSlot(pearlSlot);
                PlayerInteractionHelper.silentSlot(pearlSlot);
                boolean thrown = usePearl(Hand.MAIN_HAND);
                InventoryUtils.selectSlot(savedSlot);
                PlayerInteractionHelper.silentSlot(savedSlot);
                savedSlot = -1;
                if (thrown) lastThrow = System.currentTimeMillis();
            }
            reset();
            return;
        }

        if (fromInv) {
            InventoryUtils.click(pearlSlot, savedSlot, SlotActionType.SWAP);
            throwRetries = 3;
            state = State.THROW;
            return;
        }

        InventoryUtils.selectSlot(pearlSlot);
        PlayerInteractionHelper.silentSlot(pearlSlot);
        if (usePearl(Hand.MAIN_HAND)) {
            lastThrow = System.currentTimeMillis();
            if (savedSlot != pearlSlot) {
                state = State.RESTORE;
            } else {
                savedSlot = -1;
                reset();
            }
            return;
        }
        throwRetries = 3;
        state = State.THROW;
    }

    private void completePendingThrow() {
        if (mc.player == null || mc.interactionManager == null) {
            reset();
            return;
        }
        if (offhand && hasOffhandPearl()) {
            if (usePearl(Hand.OFF_HAND)) {
                lastThrow = System.currentTimeMillis();
                reset();
                return;
            }
        } else if (ensurePearlInMainHand()) {
            if (usePearl(Hand.MAIN_HAND)) {
                lastThrow = System.currentTimeMillis();
                state = State.RESTORE;
                return;
            }
        }
        if (--throwRetries <= 0) {
            restoreSlot();
            reset();
        }
    }

    private boolean ensurePearlInMainHand() {
        if (mc.player == null || mc.interactionManager == null) return false;
        if (mc.player.getMainHandStack().isOf(Items.ENDER_PEARL)) return true;

        if (!fromInv && pearlSlot >= 0 && pearlSlot < 9
                && mc.player.getInventory().getStack(pearlSlot).isOf(Items.ENDER_PEARL)) {
            InventoryUtils.selectSlot(pearlSlot);
            PlayerInteractionHelper.silentSlot(pearlSlot);
            return mc.player.getMainHandStack().isOf(Items.ENDER_PEARL);
        }
        if (fromInv && savedSlot >= 0 && savedSlot < 9) {
            if (mc.player.getInventory().getStack(savedSlot).isOf(Items.ENDER_PEARL)) {
                InventoryUtils.selectSlot(savedSlot);
                PlayerInteractionHelper.silentSlot(savedSlot);
                return mc.player.getMainHandStack().isOf(Items.ENDER_PEARL);
            }
            if (pearlSlot >= 9 && mc.player.getInventory().getStack(pearlSlot).isOf(Items.ENDER_PEARL)) {
                InventoryUtils.click(pearlSlot, savedSlot, SlotActionType.SWAP);
                InventoryUtils.selectSlot(savedSlot);
                PlayerInteractionHelper.silentSlot(savedSlot);
                return mc.player.getMainHandStack().isOf(Items.ENDER_PEARL);
            }
        }
        int hotbar = InventoryUtils.findItemInHotbar(Items.ENDER_PEARL);
        if (hotbar != -1) {
            fromInv = false;
            pearlSlot = hotbar;
            InventoryUtils.selectSlot(hotbar);
            PlayerInteractionHelper.silentSlot(hotbar);
            return mc.player.getMainHandStack().isOf(Items.ENDER_PEARL);
        }
        return false;
    }

    private boolean usePearl(Hand hand) {
        if (mc.player == null || mc.interactionManager == null) return false;
        ItemStack stack = mc.player.getStackInHand(hand);
        if (!stack.isOf(Items.ENDER_PEARL)) return false;
        if (mc.player.getItemCooldownManager().isCoolingDown(stack)) return false;
        if (mc.player.isUsingItem()) {
            mc.interactionManager.stopUsingItem(mc.player);
        }
        PlayerInteractionHelper.silentSlot(mc.player.getInventory().getSelectedSlot());
        ActionResult result = mc.interactionManager.interactItem(mc.player, hand);
        if (!result.isAccepted()) {
            PlayerInteractionHelper.interactItem(hand, new Angle(targetYaw, targetPitch));
        }
        mc.player.swingHand(hand);
        return true;
    }

    private void restoreSlot() {
        if (mc.player == null || mc.interactionManager == null) {
            savedSlot = -1;
            fromInv = false;
            return;
        }
        if (!offhand && savedSlot != -1) {
            if (fromInv && pearlSlot != -1) {
                InventoryUtils.click(pearlSlot, savedSlot, SlotActionType.SWAP);
                InventoryUtils.closeScreen();
                fromInv = false;
            }
            InventoryUtils.selectSlot(savedSlot);
            PlayerInteractionHelper.silentSlot(savedSlot);
            savedSlot = -1;
        }
    }

    private boolean hasOffhandPearl() {
        return mc.player != null && mc.player.getOffHandStack().getItem() == Items.ENDER_PEARL;
    }

    private int resolvePearlSlot() {
        int hotbar = InventoryUtils.findItemInHotbar(Items.ENDER_PEARL);
        if (hotbar != -1) return hotbar;
        if (aura.getPearlFromInv().isValue()) return InventoryUtils.findItemInInventory(Items.ENDER_PEARL);
        return -1;
    }

    private Landing predictImpact(EnderPearlEntity pearl, LivingEntity target) {
        Vec3d pos = pearl.getEntityPos();
        Vec3d vel = pearl.getVelocity();
        if (vel.lengthSquared() < 0.005) {
            if (target == null) return null;
            Vec3d move = entityVelocity(target);
            vel = target.getRotationVec(1.0f).normalize().multiply(1.5)
                    .add(move.x, target.isOnGround() ? 0.0 : move.y, move.z);
        }
        BlockPos.Mutable bp = new BlockPos.Mutable();
        for (int i = 0; i < 160; i++) {
            Vec3d next = pos.add(vel);
            BlockHitResult hit = mc.world.raycast(new RaycastContext(
                    pos, next,
                    RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE,
                    pearl
            ));
            boolean hitBlock = hit.getType() != HitResult.Type.MISS;
            if (hitBlock) next = hit.getPos();

            Vec3d entityHit = findEntityHit(pos, next, pearl, target);
            if (entityHit != null) return new Landing(snapToGround(entityHit, 4.0), i + 1);
            if (hitBlock) return new Landing(resolveBlockLanding(hit, target), i + 1);

            pos = next;
            bp.set(pos.x, pos.y, pos.z);
            double drag = mc.world.getFluidState(bp).isIn(FluidTags.WATER) ? 0.8 : 0.99;
            vel = vel.multiply(drag).subtract(0.0, 0.03, 0.0);
            if (vel.lengthSquared() < 1.0E-6) break;
        }
        return new Landing(snapToGround(pos, 6.0), 160);
    }

    private Vec3d resolveBlockLanding(BlockHitResult hit, LivingEntity owner) {
        Vec3d pos = hit.getPos();
        Direction side = hit.getSide();
        if (side == Direction.UP) return pos;
        if (side == Direction.DOWN) {
            double h = owner != null ? owner.getHeight() : 1.8;
            return snapToGround(pos.subtract(0.0, h, 0.0), 8.0);
        }
        Vec3d pushed = pos.add(side.getOffsetX() * 0.35, 0.0, side.getOffsetZ() * 0.35);
        return snapToGround(pushed, 8.0);
    }

    private Vec3d snapToGround(Vec3d pos, double maxDrop) {
        Vec3d start = pos.add(0.0, 0.1, 0.0);
        Vec3d end = pos.subtract(0.0, maxDrop, 0.0);
        Entity ctx = trackedOwner != null ? trackedOwner : mc.player;
        BlockHitResult down = mc.world.raycast(new RaycastContext(
                start, end,
                RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE,
                ctx
        ));
        return down.getType() != HitResult.Type.MISS ? down.getPos() : pos;
    }

    private Vec3d findEntityHit(Vec3d start, Vec3d end, Entity context, Entity ignore) {
        Box searchBox = new Box(start, end).expand(0.5);
        List<Entity> others = mc.world.getOtherEntities(context, searchBox, e ->
                e != ignore && e.isAlive() && !e.isSpectator() && e.canHit());
        if (others.isEmpty()) return null;
        double bestDistSq = start.squaredDistanceTo(end);
        Vec3d bestPos = null;
        for (Entity entity : others) {
            Box box = entity.getBoundingBox().expand(0.3);
            if (box.contains(start)) return start;
            Optional<Vec3d> clip = box.raycast(start, end);
            if (clip.isEmpty()) continue;
            double dSq = start.squaredDistanceTo(clip.get());
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                bestPos = clip.get();
            }
        }
        return bestPos;
    }

    private Vec3d leadTargetPosition(Vec3d basePos, int enemyTicks, int selfTicks, boolean pearlAlive) {
        if (trackedOwner == null || !trackedOwner.isAlive()) return basePos;
        Vec3d vel = entityVelocity(trackedOwner);
        double vx = vel.x;
        double vz = vel.z;
        double hSpeed = Math.hypot(vx, vz);

        if (!pearlAlive) {
            if (trackedOwner.getEntityPos().squaredDistanceTo(basePos) > 64.0) return basePos;
            Vec3d pos = trackedOwner.getEntityPos();
            if (hSpeed < 0.03) return snapToGround(pos, 4.0);
            double scale = Math.min(0.30, hSpeed) / hSpeed;
            vx *= scale;
            vz *= scale;
            int steps = MathHelper.clamp(selfTicks, 1, 10);
            return stepHorizontal(pos, vx, vz, steps, 0.90, 4.0);
        }

        int postTicks = selfTicks - enemyTicks;
        if (postTicks <= 1 || hSpeed < 0.05) return basePos;
        double tx = basePos.x - trackedOwner.getX();
        double tz = basePos.z - trackedOwner.getZ();
        double throwDist = Math.hypot(tx, tz);
        if (throwDist < 1.0) return basePos;
        double align = (vx * tx + vz * tz) / (hSpeed * throwDist);
        if (align <= 0.15) return basePos;
        double scale = (Math.min(0.28, hSpeed) / hSpeed) * 0.70 * align;
        int steps = MathHelper.clamp(postTicks - 1, 1, 7);
        return stepHorizontal(basePos, vx * scale, vz * scale, steps, 0.92, 3.0);
    }

    private Vec3d stepHorizontal(Vec3d start, double vx, double vz, int steps, double damping, double maxDrop) {
        Vec3d pos = start;
        Entity ctx = trackedOwner != null ? trackedOwner : mc.player;
        for (int i = 0; i < steps; i++) {
            Vec3d from = pos.add(0.0, 0.5, 0.0);
            Vec3d to = from.add(vx, 0.0, vz);
            BlockHitResult wall = mc.world.raycast(new RaycastContext(
                    from, to,
                    RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE,
                    ctx
            ));
            if (wall.getType() != HitResult.Type.MISS) break;
            Vec3d candidate = new Vec3d(pos.x + vx, pos.y, pos.z + vz);
            Vec3d grounded = snapToGround(candidate, maxDrop);
            if (Math.abs(grounded.y - pos.y) > maxDrop - 0.1) break;
            pos = grounded;
            vx *= damping;
            vz *= damping;
        }
        return pos;
    }

    private float solveYaw(Vec3d start, Vec3d target, float pitch) {
        double dx = target.x - start.x;
        double dz = target.z - start.z;
        double distXZ = Math.hypot(dx, dz);
        if (distXZ < 1.0E-4) return mc.player.getYaw();
        double ux = dx / distXZ;
        double uz = dz / distXZ;
        double nx = -uz;
        double nz = ux;
        Vec3d move = mc.player.getMovement();
        double vPerp = move.x * nx + move.z * nz;
        double vh = Math.max(0.05, 1.5 * Math.cos(pitch * DEG_TO_RAD));
        double throwPerp = MathHelper.clamp(-vPerp, -vh * 0.95, vh * 0.95);
        double throwPar = Math.sqrt(Math.max(0.0, vh * vh - throwPerp * throwPerp));
        double vx = throwPar * ux + throwPerp * nx;
        double vz = throwPar * uz + throwPerp * nz;
        return (float) Math.toDegrees(Math.atan2(-vx, vz));
    }

    private double scoreLanding(Landing land, Vec3d target, float pitch) {
        double distSq = land.pos().squaredDistanceTo(target);
        double arcPenalty = land.ticks() * 0.0015 + (pitch < -50f ? (-50f - pitch) * 0.008 : 0.0);
        return distSq + arcPenalty;
    }

    private AimSolution solveTrajectory(Vec3d start, Vec3d target) {
        float bestPitch = 0f;
        float bestYaw = solveYaw(start, target, 0f);
        Landing bestLand = simulate(start, bestYaw, 0f);
        double bestScore = scoreLanding(bestLand, target, 0f);

        for (float p = 65f; p >= -80f; p -= 3.0f) {
            float yaw = solveYaw(start, target, p);
            Landing land = simulate(start, yaw, p);
            double score = scoreLanding(land, target, p);
            if (score < bestScore) {
                bestScore = score;
                bestPitch = p;
                bestYaw = yaw;
                bestLand = land;
            }
        }
        float midStart = Math.min(65f, bestPitch + 3.0f);
        float midEnd = Math.max(-80f, bestPitch - 3.0f);
        for (float p = midStart; p >= midEnd; p -= 0.3f) {
            float yaw = solveYaw(start, target, p);
            Landing land = simulate(start, yaw, p);
            double score = scoreLanding(land, target, p);
            if (score < bestScore) {
                bestScore = score;
                bestPitch = p;
                bestYaw = yaw;
                bestLand = land;
            }
        }
        float fineStart = Math.min(65f, bestPitch + 0.3f);
        float fineEnd = Math.max(-80f, bestPitch - 0.3f);
        for (float p = fineStart; p >= fineEnd; p -= 0.05f) {
            float yaw = solveYaw(start, target, p);
            Landing land = simulate(start, yaw, p);
            double score = scoreLanding(land, target, p);
            if (score < bestScore) {
                bestScore = score;
                bestPitch = p;
                bestYaw = yaw;
                bestLand = land;
            }
        }
        return new AimSolution(bestYaw, bestPitch, bestLand);
    }

    private Landing simulate(Vec3d start, float yaw, float pitch) {
        float yr = yaw * DEG_TO_RAD;
        float pr = pitch * DEG_TO_RAD;
        double vx = -MathHelper.sin(yr) * MathHelper.cos(pr) * 1.5;
        double vy = -MathHelper.sin(pr) * 1.5;
        double vz = MathHelper.cos(yr) * MathHelper.cos(pr) * 1.5;
        Vec3d move = mc.player.getMovement();
        Vec3d pos = start;
        Vec3d vel = new Vec3d(
                vx + move.x,
                vy + (mc.player.isOnGround() ? 0.0 : move.y),
                vz + move.z);
        BlockPos.Mutable bp = new BlockPos.Mutable();
        for (int i = 0; i < 160; i++) {
            Vec3d next = pos.add(vel);
            BlockHitResult hit = mc.world.raycast(new RaycastContext(
                    pos, next,
                    RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE,
                    mc.player
            ));
            if (hit.getType() != HitResult.Type.MISS) return new Landing(hit.getPos(), i + 1);
            pos = next;
            bp.set(pos.x, pos.y, pos.z);
            double drag = mc.world.getFluidState(bp).isIn(FluidTags.WATER) ? 0.8 : 0.99;
            vel = vel.multiply(drag).subtract(0.0, 0.03, 0.0);
            if (vel.lengthSquared() < 1.0E-6) break;
        }
        return new Landing(pos, 160);
    }

    public void reset() {
        restoreSlot();
        state = State.IDLE;
        trackedPearl = null;
        trackedOwner = null;
        pearlSlot = -1;
        fromInv = false;
        offhand = false;
        delayTicks = 0;
        waitVelocityTicks = 0;
        aimTicks = 0;
        throwRetries = 0;
        impactPoint = null;
        lastPearlLanding = null;
        lastPearlLandingAge = -1;
        lastAimAge = Integer.MIN_VALUE;
        bestLandingErrorSq = Double.MAX_VALUE;
        aimValid = false;
    }
}
