package axelotol.modules.impl.combat.macetarget.stage;

import lombok.Getter;
import lombok.Setter;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import axelotol.modules.impl.combat.macetarget.armor.ArmorSwapHandler;
import axelotol.modules.impl.combat.macetarget.armor.FireworkHandler;
import axelotol.modules.impl.combat.macetarget.attack.AttackHandler;
import axelotol.modules.impl.combat.macetarget.state.MaceState.Stage;
import axelotol.screens.hud.NotificationCenter;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.string.PlayerInteractionHelper;
import axelotol.util.timer.StopWatch;

@Getter
public class StageHandler {
    private static final MinecraftClient mc = MinecraftClient.getInstance();

    private final ArmorSwapHandler armorSwapHandler;
    private final FireworkHandler fireworkHandler;
    private final AttackHandler attackHandler;
    private final StopWatch fireworkTimer;
    private final StopWatch takeoffTimer = new StopWatch();
    private final StopWatch roofNotifyTimer = new StopWatch();

    @Setter
    private Stage stage = Stage.PREPARE;
    @Setter
    private boolean silentMode = true;
    @Setter
    private boolean reallyWorldMode = false;
    @Setter
    private float height = 30.0f;
    @Setter
    private float attackDistance = 4.5f;
    @Setter
    private boolean roofSafety = true;

    public StageHandler(ArmorSwapHandler armorSwapHandler, FireworkHandler fireworkHandler,
                        AttackHandler attackHandler, StopWatch fireworkTimer) {
        this.armorSwapHandler = armorSwapHandler;
        this.fireworkHandler = fireworkHandler;
        this.attackHandler = attackHandler;
        this.fireworkTimer = fireworkTimer;
    }

    public boolean isRoofObstructed(LivingEntity target, boolean checkDiveRay) {
        if (mc.player == null || mc.world == null || target == null) return false;
        BlockPos targetPos = target.getBlockPos();
        for (int i = 2; i <= 5; i++) {
            BlockPos checkPos = targetPos.up(i);
            BlockState state = mc.world.getBlockState(checkPos);
            if (!state.isAir() && !state.getCollisionShape(mc.world, checkPos).isEmpty()) {
                return true;
            }
        }
        if (!checkDiveRay || mc.player.getY() <= target.getY() + 2.5) return false;
        Vec3d eyePos = mc.player.getEyePos();
        Vec3d targetCenter = target.getBoundingBox().getCenter();
        BlockHitResult result = mc.world.raycast(new RaycastContext(
                eyePos, targetCenter, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
        return result != null && result.getType() == HitResult.Type.BLOCK;
    }

    private void notifyRoof(String msg) {
        if (roofNotifyTimer.finished(2200L)) {
            NotificationCenter.notifySwap("MaceTarget", msg);
            roofNotifyTimer.reset();
        }
    }

    public void handlePrepare(LivingEntity target, boolean hasElytra) {
        if (mc.player != null && target != null) {
            double dy = mc.player.getY() - target.getY();
            double horizDist = Math.hypot(mc.player.getX() - target.getX(), mc.player.getZ() - target.getZ());
            if (!mc.player.isOnGround() && (mc.player.fallDistance > 2.2f || dy >= 5.0) && horizDist <= 6.5) {
                if (hasElytra && !armorSwapHandler.isActive()) {
                    int chestSlot = InventoryUtils.findChestArmorSlot();
                    if (chestSlot != -1) armorSwapHandler.startSwap(chestSlot, silentMode);
                }
                stage = Stage.ATTACKING;
                return;
            }
        }

        if (!hasElytra) {
            int slot = InventoryUtils.findElytraSlot();
            if (slot != -1) {
                armorSwapHandler.startSwap(slot, silentMode);
                if (silentMode && InventoryUtils.hasElytra()) {
                    stage = Stage.FLYING_UP;
                }
            }
            return;
        }
        stage = Stage.FLYING_UP;
    }

    public void handleFlyingUp(LivingEntity target, boolean hasElytra) {
        if (!hasElytra) {
            stage = Stage.PREPARE;
            return;
        }
        if (roofSafety && isRoofObstructed(target, false)) {
            notifyRoof("Цель под крышей! Ожидание выхода.");
            return;
        }

        double dy = mc.player.getY() - target.getY();
        double horizDist = Math.hypot(mc.player.getX() - target.getX(), mc.player.getZ() - target.getZ());
        if (dy >= height - 1.2f && horizDist <= 9.0) {
            stage = Stage.TARGETTING;
            return;
        }

        boolean startedGlidingNow = false;
        if (!mc.player.isOnGround() && !mc.player.isGliding() && !mc.player.isTouchingWater()
                && takeoffTimer.finished(55L)) {
            PlayerInteractionHelper.startFallFlying();
            takeoffTimer.reset();
            startedGlidingNow = true;
        }

        if (mc.player.isGliding() || (silentMode && startedGlidingNow)) {
            long minInterval = reallyWorldMode ? 450L : 330L;
            boolean nearApex = dy >= height - 4.5f && mc.player.getVelocity().y > 0.35 && horizDist <= 6.0;
            boolean needsBoost = !nearApex && (startedGlidingNow || mc.player.getVelocity().y < 0.72 || fireworkTimer.finished(680L));
            if (needsBoost && fireworkTimer.finished(minInterval)) {
                fireworkHandler.useFirework(silentMode);
                fireworkTimer.reset();
            }
        }
    }

    public void handleTargetting(LivingEntity target) {
        if (roofSafety && isRoofObstructed(target, true)) {
            notifyRoof("Цель скрылась под блоками! Атака отменена.");
            stage = Stage.PREPARE;
            return;
        }

        double dy = mc.player.getY() - target.getY();
        if (dy < 2.5 && mc.player.fallDistance < 1.5f) {
            stage = Stage.PREPARE;
            return;
        }

        double horizDist = Math.hypot(mc.player.getX() - target.getX(), mc.player.getZ() - target.getZ());
        double dist = mc.player.distanceTo(target);
        boolean inDropCone = horizDist <= Math.max(4.2, dy * 0.28) || dist <= 16.5;

        if (InventoryUtils.hasElytra() && inDropCone && !armorSwapHandler.isActive()) {
            int slot = InventoryUtils.findChestArmorSlot();
            if (slot != -1) {
                armorSwapHandler.startSwap(slot, silentMode);
            }
        }

        if (!InventoryUtils.hasElytra() || !mc.player.isGliding() || dist <= 16.0) {
            stage = Stage.ATTACKING;
        }
    }

    public void handleAttacking(LivingEntity target, boolean hasElytra) {
        if (roofSafety && isRoofObstructed(target, true)) {
            notifyRoof("Цель под блоками! Атака отменена.");
            stage = Stage.PREPARE;
            return;
        }

        if (mc.player.isOnGround() && !attackHandler.isPendingMaceFollowUp()) {
            stage = Stage.PREPARE;
            return;
        }

        if (hasElytra && !armorSwapHandler.isActive()) {
            int slot = InventoryUtils.findChestArmorSlot();
            if (slot != -1) {
                armorSwapHandler.startSwap(slot, silentMode);
                if (!silentMode) return;
            }
        }

        Vec3d eye = mc.player.getEyePos();
        Vec3d vel = mc.player.getVelocity();
        Box targetBox = target.getBoundingBox();
        double d0 = boxDistance(targetBox, eye);
        double dHalf = boxDistance(targetBox, eye.add(vel.multiply(0.5)));
        double d1 = boxDistance(targetBox, eye.add(vel));
        double minDist = Math.min(d0, Math.min(dHalf, d1));
        float effectiveFall = (float) mc.player.fallDistance + (vel.y < 0 ? (float) -vel.y : 0f);
        boolean inReach = minDist <= attackDistance + 0.45f;

        if (!armorSwapHandler.isActive() && inReach && (effectiveFall > 1.5f || attackHandler.isPendingMaceFollowUp())) {
            attackHandler.setPendingAttack(true);
            if (reallyWorldMode) {
                attackHandler.setShouldDisableAfterAttack(true);
            }
        }
    }

    private static double boxDistance(Box box, Vec3d point) {
        double dx = Math.max(0.0, Math.max(box.minX - point.x, point.x - box.maxX));
        double dy = Math.max(0.0, Math.max(box.minY - point.y, point.y - box.maxY));
        double dz = Math.max(0.0, Math.max(box.minZ - point.z, point.z - box.maxZ));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public void onAttackComplete() {
        if (!reallyWorldMode && !attackHandler.isPendingMaceFollowUp()) {
            stage = Stage.PREPARE;
        }
    }

    public void reset() {
        stage = Stage.PREPARE;
    }
}
