package axelotol.modules.impl.movement;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import net.minecraft.block.Blocks;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.EventType;
import axelotol.events.api.types.Priority;
import axelotol.events.impl.PlayerTravelEvent;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.events.impl.InputEvent;
import axelotol.modules.impl.combat.kkkkk;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConfig;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.util.math.TaskPriority;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.move.MoveUtil;
import axelotol.util.move.CollisionSpeed;
import axelotol.util.move.HardGate;
import axelotol.util.move.SprintJumpPlanner;
import axelotol.util.string.PlayerInteractionHelper;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@FunctionRegister(name = "Speed", category = ModuleCategory.MOVEMENT, description = "Ускоряет передвижение выбранным режимом")
public class Speed extends ModuleStructure {

    SelectSetting mode = new SelectSetting("Режим", "Grim — рядом с сущностями; Grim Hop — разгон прыжками; Grim Impulse — сохранение разгона после толчка; Hard — рывок рядом с лодкой, шалкером или happy ghast")
            .value("Vanilla", "Grim", "Grim Hop", "Grim Impulse", "Hard", "FunTime", "HolyWorld-1", "HolyWorld-2", "HolyWorld-3", "HolyWorld-4", "HolyWorld-5")
            .selected("Grim").onChange(this::resetGrim);

    SliderSettings speed = new SliderSettings("Скорость", "Настройка скорости передвижения")
            .range(1.0f, 5.0f)
            .setValue(1.5f)
            .visible(() -> mode.isSelected("Vanilla"));

    @NonFinal
    boolean wasJumping = false;
    @NonFinal
    double groundY = 0;
    @NonFinal
    int roadY = 0;
    @NonFinal
    int hardHold = 0;
    private static final double HARD_STEP = 0.92D;
    @NonFinal
    BlockPos targetBasePos = null;
    @NonFinal
    int targetIceSlot = -1;
    @NonFinal
    boolean cadenceJump = false;
    @NonFinal
    ClientPlayerEntity grimPlayer;
    @NonFinal
    int grimTick = Integer.MIN_VALUE, grimResumeTick;
    @NonFinal
    volatile boolean grimCorrection;
    java.util.concurrent.atomic.AtomicReference<Vec3d> receivedImpulse = new java.util.concurrent.atomic.AtomicReference<>();
    @NonFinal
    int impulseUntil;

    public Speed() {
        super();
        settings(mode, speed);
    }

    @Override
    public void activate() {
        super.activate();
        resetGrim();
        grimPlayer = mc.player;
    }

    private static final class HolyConfig {
        final double mul, min, max;
        final boolean jump, placeOnPre, doPlacement, boostOnly;

        HolyConfig(double mul, double min, double max, boolean jump, boolean placeOnPre, boolean doPlacement, boolean boostOnly) {
            this.mul = mul;
            this.min = min;
            this.max = max;
            this.jump = jump;
            this.placeOnPre = placeOnPre;
            this.doPlacement = doPlacement;
            this.boostOnly = boostOnly;
        }
    }

    private HolyConfig getHolyConfig() {
        String v = mode.getSelected();
        if ("HolyWorld-1".equals(v)) return new HolyConfig(2.5, 0.2, 999.0, true, false, true, false);
        if ("HolyWorld-2".equals(v)) return new HolyConfig(2.0, 0.5, 1.5, true, true, true, false);
        if ("HolyWorld-3".equals(v)) return new HolyConfig(1.0, 0.4, 0.8, false, true, true, false);
        if ("HolyWorld-4".equals(v)) return new HolyConfig(2.2, 0.5, 1.5, true, true, true, false);
        if ("HolyWorld-5".equals(v)) return new HolyConfig(0.0, 0.0, 0.0, false, false, false, true);
        return new HolyConfig(2.5, 0.2, 999.0, true, false, true, false);
    }

    private boolean isHolyWorld() {
        String v = mode.getSelected();
        return v != null && v.startsWith("HolyWorld");
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (!state || mc.player == null || mc.world == null) return;

        if (mode.isSelected("Vanilla")) {
            MoveUtil.setVelocity(speed.getValue() / 3);
        }

        if (mc.player.isOnGround()) {
            double y = mc.player.getY();
            BlockPos standPos = BlockPos.ofFloored(mc.player.getX(), y - 0.1, mc.player.getZ());
            net.minecraft.block.Block standBlock = mc.world.getBlockState(standPos).getBlock();
            if (standBlock == Blocks.ICE || standBlock == Blocks.PACKED_ICE || standBlock == Blocks.BLUE_ICE) {
                roadY = standPos.getY();
            } else {
                roadY = (int) Math.round(y);
            }
            groundY = y;
        }

        if (isHolyWorld()) {
            HolyConfig cfg = getHolyConfig();
            int iceSlot = cfg.boostOnly ? -1 : findIceInHotbar();
            if (cfg.doPlacement && iceSlot != -1 && MoveUtil.hasPlayerMovement()
                    && !mc.player.isTouchingWater() && !mc.player.isSubmergedInWater() && !mc.player.isInLava()) {
                if (cfg.jump && mc.player.isOnGround()) {
                    boolean shouldJump = true;
                    if ("HolyWorld-4".equals(mode.getSelected())) {
                        shouldJump = cadenceJump;
                        cadenceJump = !cadenceJump;
                    }
                    if (shouldJump) {
                        mc.player.jump();
                    }
                }
                double vx = mc.player.getVelocity().x;
                double vz = mc.player.getVelocity().z;
                double spd = Math.sqrt(vx * vx + vz * vz);
                double forwardOffset = Math.max(cfg.min, Math.min(cfg.max, spd * cfg.mul));
                prepareIcePlacement(iceSlot, forwardOffset);
            } else {
                targetBasePos = null;
                targetIceSlot = -1;
            }
        } else {
            targetBasePos = null;
            targetIceSlot = -1;
        }
    }

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent event) {
        if (!state || mc.player == null || mc.world == null) return;
        if (!isHolyWorld()) return;

        HolyConfig cfg = getHolyConfig();
        if (event.getType() == EventType.POST && !cfg.placeOnPre && cfg.doPlacement
                && targetBasePos != null && targetIceSlot != -1) {
            placeIceBlock(targetBasePos, targetIceSlot);
            targetBasePos = null;
            targetIceSlot = -1;
        }
    }

    @EventHandler
    public void onMotion(PlayerTravelEvent e) {
        if (!state || mc.player == null) return;

        if (mode.isSelected("FunTime") && e.isPre()) {
            handleFunTimeMode();
        }

        if (mode.isSelected("Grim") && e.isPre()) {
            handleGrimMode();
        }

        if (mode.isSelected("Hard") && e.isPre()) {
            handleHardMode();
        }

        if (isHolyWorld() && e.isPre()) {
            HolyConfig cfg = getHolyConfig();
            if (cfg.doPlacement && cfg.placeOnPre && targetBasePos != null && targetIceSlot != -1) {
                placeIceBlock(targetBasePos, targetIceSlot);
                targetBasePos = null;
                targetIceSlot = -1;
            }
        }
    }
    private void handleFunTimeMode() {
        if (!MoveUtil.hasPlayerMovement() || mc.player.isSwimming() || mc.player.isGliding() || mc.player.isSneaking()) return;

        if (mc.player.isOnGround()) {
            mc.player.jump();
            double baseSpeed = mc.player.hasStatusEffect(StatusEffects.SPEED) ? 0.42 : 0.36;
            MoveUtil.setVelocity(baseSpeed);
        } else {
            double currentSpeed = Math.sqrt(mc.player.getVelocity().x * mc.player.getVelocity().x + mc.player.getVelocity().z * mc.player.getVelocity().z);
            double limit = mc.player.hasStatusEffect(StatusEffects.SPEED) ? 0.28 : 0.24;
            MoveUtil.setVelocity(Math.max(currentSpeed * 0.985, limit));
        }
    }
    private void handleGrimMode() {
        if (grimPlayer != mc.player) {
            resetGrim();
            grimPlayer = mc.player;
        }
        if (grimTick == mc.player.age) return;
        grimTick = mc.player.age;
        if (grimCorrection) {
            grimCorrection = false;
            grimResumeTick = mc.player.age + 20;
        }
        if (mc.player.age < grimResumeTick || mc.world == null || mc.currentScreen != null
                || mc.player.hasVehicle() || mc.player.isGliding() || mc.player.getAbilities().flying
                || mc.player.isSpectator() || mc.player.isClimbing() || mc.player.isTouchingWater()
                || mc.player.isInLava()
                || !MoveUtil.hasPlayerMovement()) return;
        int nearby = CollisionSpeed.countNearby(mc.player, mc.world);
        if (nearby == 0) return;
        double[] direction = MoveUtil.forward(1);
        mc.player.setVelocity(CollisionSpeed.accelerate(mc.player.getVelocity(), direction[0], direction[1], nearby));
    }
    private void handleHardMode() {
        if (mc.player == null || mc.world == null) return;
        if (!HardGate.active(mc.player)) {
            if (hardHold > 0) {
                hardHold = 0;
                Vec3d velocity = mc.player.getVelocity();
                double speed = Math.hypot(velocity.x, velocity.z);
                double vanilla = Math.max(0.02, mc.player.getMovementSpeed());
                if (speed > vanilla) {
                    double scale = vanilla / speed;
                    mc.player.setVelocity(velocity.x * scale, velocity.y, velocity.z * scale);
                }
            }
            return;
        }
        if (!MoveUtil.hasPlayerMovement() || mc.player.isUsingItem()) return;
        if (mc.player.hasVehicle() || mc.player.isGliding() || mc.player.getAbilities().flying
                || mc.player.isTouchingWater() || mc.player.isInLava() || mc.player.isClimbing()
                || mc.player.isSpectator()) return;
        double[] direction = MoveUtil.forward(1);
        double length = Math.hypot(direction[0], direction[1]);
        if (length < 1.0E-5) return;
        Vec3d velocity = mc.player.getVelocity();
        mc.player.setVelocity(direction[0] / length * HARD_STEP, velocity.y, direction[1] / length * HARD_STEP);
        hardHold = 3;
    }

    @EventHandler
    public void onGrimPacket(PacketEvent event) {
        if (event.isSend() || mc.player == null) return;
        if (event.getPacket() instanceof PlayerPositionLookS2CPacket) {
            grimCorrection = true;
            receivedImpulse.set(Vec3d.ZERO);
        } else if (event.getPacket() instanceof EntityVelocityUpdateS2CPacket packet && packet.getEntityId() == mc.player.getId()) {
            receivedImpulse.set(packet.getVelocity());
        } else if (event.getPacket() instanceof ExplosionS2CPacket packet) {
            packet.playerKnockback().ifPresent(receivedImpulse::set);
        }
    }

    @EventHandler(Priority.LOWEST)
    public void onGrimInput(InputEvent event) {
        if (!mode.isSelected("Grim Hop") && !mode.isSelected("Grim Impulse")) return;
        if (mc.player == null || mc.world == null) return;
        if (grimPlayer != mc.player) {
            resetGrim();
            grimPlayer = mc.player;
        }
        Vec3d impulse = receivedImpulse.getAndSet(null);
        if (impulse != null) impulseUntil = impulse.horizontalLengthSquared() > .0025 ? mc.player.age + 40 : 0;
        if (grimCorrection) {
            grimCorrection = false;
            grimResumeTick = mc.player.age + 20;
            impulseUntil = 0;
        }
        if (mc.player.age < grimResumeTick || mc.currentScreen != null || event.getInput() == null
                || !event.getInput().forward() || event.getInput().backward() || event.getInput().sneak()
                || mc.player.hasVehicle() || mc.player.isGliding() || mc.player.getAbilities().flying
                || mc.player.isSpectator() || mc.player.isClimbing() || mc.player.isTouchingWater()
                || mc.player.isInLava() || mc.player.isUsingItem() || mc.player.hasStatusEffect(StatusEffects.BLINDNESS)
                || (mc.player.getHungerManager().getFoodLevel() <= 6 && !mc.player.getAbilities().allowFlying)
                || (mc.player.horizontalCollision && !mc.player.collidedSoftly)) return;
        if (mode.isSelected("Grim Impulse") && mc.player.age >= impulseUntil) return;
        event.setSprinting(true);
        if (!mc.player.isOnGround()) return;
        double yaw = Math.toRadians(AngleConnection.INSTANCE.correctedMoveYaw());
        Vec3d velocity = mc.player.getVelocity();
        double along = -Math.sin(yaw) * velocity.x + Math.cos(yaw) * velocity.z;
        if (mode.isSelected("Grim Impulse") && along < .01) return;
        double sprintSpeed = mc.player.getMovementSpeed() * (mc.player.isSprinting() ? 1 : 1.3);
        double slip = mc.world.getBlockState(mc.player.getVelocityAffectingPos()).getBlock().getSlipperiness();
        double jumpPower = mc.player.getAttributeValue(EntityAttributes.JUMP_STRENGTH);
        var jumpEffect = mc.player.getStatusEffect(StatusEffects.JUMP_BOOST);
        if (jumpEffect != null) jumpPower += .1 * (jumpEffect.getAmplifier() + 1);
        jumpPower *= mc.world.getBlockState(mc.player.getVelocityAffectingPos()).getBlock().getJumpVelocityMultiplier();
        if (SprintJumpPlanner.shouldJump(along, sprintSpeed, slip, Math.max(jumpPower, velocity.y))) event.setJumping(true);
    }

    @EventHandler
    public void onGrimWorld(WorldChangeEvent event) {
        resetGrim();
    }

    private void resetGrim() {
        grimPlayer = null;
        grimTick = Integer.MIN_VALUE;
        grimResumeTick = 0;
        grimCorrection = false;
        receivedImpulse.set(null);
        impulseUntil = 0;
        hardHold = 0;
    }
    private void prepareIcePlacement(int iceSlot, double forwardOffset) {
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState() && kkkkk.target != null) {
            targetBasePos = null;
            targetIceSlot = -1;
            return;
        }
        double[] offset = MoveUtil.forward(forwardOffset);
        double targetX = mc.player.getX() + offset[0];
        double targetZ = mc.player.getZ() + offset[1];
        BlockPos basePos = new BlockPos(
                MathHelper.floor(targetX),
                roadY - 1,
                MathHelper.floor(targetZ)
        );
        BlockPos placePos = basePos.up();
        net.minecraft.block.Block baseBlock = mc.world.getBlockState(basePos).getBlock();
        net.minecraft.block.Block placeBlock = mc.world.getBlockState(placePos).getBlock();
        if (placeBlock == Blocks.ICE || placeBlock == Blocks.PACKED_ICE || placeBlock == Blocks.BLUE_ICE) {
            targetBasePos = null;
            targetIceSlot = -1;
            return;
        }
        if (baseBlock == Blocks.ICE || baseBlock == Blocks.PACKED_ICE || baseBlock == Blocks.BLUE_ICE) {
            targetBasePos = null;
            targetIceSlot = -1;
            return;
        }
        if (!mc.world.getBlockState(placePos).isAir() && !mc.world.getBlockState(placePos).isLiquid()) {
            targetBasePos = null;
            targetIceSlot = -1;
            return;
        }
        if (mc.world.getBlockState(basePos).isAir() || mc.world.getBlockState(basePos).isLiquid()) {
            targetBasePos = null;
            targetIceSlot = -1;
            return;
        }
        targetBasePos = basePos;
        targetIceSlot = iceSlot;

        Vec3d targetVec = new Vec3d(basePos.getX() + 0.5, basePos.getY() + 1.0, basePos.getZ() + 0.5);
        double diffX = targetVec.x - mc.player.getX();
        double diffY = targetVec.y - (mc.player.getY() + mc.player.getStandingEyeHeight());
        double diffZ = targetVec.z - mc.player.getZ();
        double diffXZ = Math.sqrt(diffX * diffX + diffZ * diffZ);
        float yaw = (float) (Math.atan2(diffZ, diffX) * 180.0 / Math.PI) - 90.0F;
        float pitch = (float) -(Math.atan2(diffY, diffXZ) * 180.0 / Math.PI);

        Angle angle = new Angle(yaw, pitch);
        AngleConnection.INSTANCE.rotateTo(angle, AngleConfig.DEFAULT, TaskPriority.HIGH_IMPORTANCE_1, this);
    }
    private void placeIceBlock(BlockPos basePos, int iceSlot) {
        BlockPos placePos = basePos.up();
        ItemStack stack = mc.player.getInventory().getStack(iceSlot);
        net.minecraft.block.Block iceBlockType = Blocks.ICE;
        if (stack.getItem() instanceof BlockItem blockItem) {
            net.minecraft.block.Block block = blockItem.getBlock();
            if (block == Blocks.PACKED_ICE || block == Blocks.BLUE_ICE) {
                iceBlockType = block;
            }
        }
        int currentSlot = mc.player.getInventory().getSelectedSlot();
        boolean silentSwap = iceSlot != currentSlot;
        if (silentSwap) {
            axelotol.util.string.PlayerInteractionHelper.silentSlot(iceSlot);
        }
        Vec3d hitVec = new Vec3d(basePos.getX() + 0.5, basePos.getY() + 1.0, basePos.getZ() + 0.5);
        BlockHitResult hitResult = new BlockHitResult(hitVec, Direction.UP, basePos, false);
        PlayerInteractionHelper.sendSequencedPacket(i -> new PlayerInteractBlockC2SPacket(Hand.MAIN_HAND, hitResult, i));
        if (silentSwap) {
            axelotol.util.string.PlayerInteractionHelper.silentSlot(currentSlot);
        }
        mc.world.setBlockState(placePos, iceBlockType.getDefaultState());
    }

    private int findIceInHotbar() {
        for (int i = 0; i < 9; ++i) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.getItem() instanceof BlockItem blockItem) {
                net.minecraft.block.Block block = blockItem.getBlock();
                if (block == Blocks.ICE || block == Blocks.PACKED_ICE || block == Blocks.BLUE_ICE) {
                    return i;
                }
            }
        }
        return -1;
    }

    @Override
    public void deactivate() {
        super.deactivate();
        wasJumping = false;
        cadenceJump = false;
        targetBasePos = null;
        targetIceSlot = -1;
        resetGrim();
    }
}
