package axelotol.modules.impl.pve;

import axelotol.events.impl.InputEvent;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConfig;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.impl.combat.kkkshkea.impl.RotateConstructor;
import axelotol.modules.module.ModuleStructure;
import axelotol.util.autobrew.BotMovementController;
import axelotol.util.math.TaskPriority;
import axelotol.util.move.MoveUtil;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.concurrent.ThreadLocalRandom;

public final class PveBypass {

    public enum Profile {
        VANILLA("Обычный", 55, 90, 4.4, false, 0.85F, 45.0F, 35.0F, 12.0F, true),
        HOLYWORLD("HolyWorld", 130, 195, 4.1, true, 0.34F, 11.0F, 8.5F, 4.5F, false),
        SPOOKYTIME("SpookyTime", 105, 165, 4.2, true, 0.48F, 16.0F, 12.0F, 6.5F, true),
        FUNTIME("FunTime", 115, 175, 4.2, true, 0.42F, 14.0F, 10.5F, 6.0F, false),
        REALLYWORLD("ReallyWorld", 85, 140, 4.3, true, 0.56F, 20.0F, 15.0F, 8.0F, true);

        public final String label;
        public final long minDelayMs;
        public final long maxDelayMs;
        public final double reach;
        public final boolean smoothRotate;
        public final float smoothFactor;
        public final float maxYawStep;
        public final float maxPitchStep;
        public final float settleDeg;
        public final boolean allowSprintNear;
        public final AngleConfig angleConfig;

        Profile(String label, long minDelayMs, long maxDelayMs, double reach, boolean smoothRotate,
                float smoothFactor, float maxYawStep, float maxPitchStep, float settleDeg, boolean allowSprintNear) {
            this.label = label;
            this.minDelayMs = minDelayMs;
            this.maxDelayMs = maxDelayMs;
            this.reach = reach;
            this.smoothRotate = smoothRotate;
            this.smoothFactor = smoothFactor;
            this.maxYawStep = maxYawStep;
            this.maxPitchStep = maxPitchStep;
            this.settleDeg = settleDeg;
            this.allowSprintNear = allowSprintNear;
            this.angleConfig = new AngleConfig(new RotateConstructor("Pve-" + label) {
                @Override
                public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
                    Angle delta = MathAngle.calculateDelta(currentAngle, targetAngle);
                    float distDeg = (float) Math.hypot(delta.getYaw(), delta.getPitch());
                    float curve = distDeg > 25.0F ? 1.25F : (0.65F + (distDeg / 25.0F) * 0.60F);
                    float yawStep = MathHelper.clamp(delta.getYaw() * smoothFactor * curve, -maxYawStep, maxYawStep);
                    float pitchStep = MathHelper.clamp(delta.getPitch() * smoothFactor * curve, -maxPitchStep, maxPitchStep);
                    if (smoothRotate && distDeg > 4.0F) {
                        yawStep += (ThreadLocalRandom.current().nextFloat() - 0.5F) * 0.28F;
                        pitchStep += (ThreadLocalRandom.current().nextFloat() - 0.5F) * 0.18F;
                    }
                    Angle next = new Angle(
                            currentAngle.getYaw() + yawStep,
                            MathHelper.clamp(currentAngle.getPitch() + pitchStep, -89.5F, 89.5F)
                    );
                    return smoothRotate ? next.adjustSensitivity() : next;
                }

                @Override
                public Vec3d randomValue() {
                    return Vec3d.ZERO;
                }
            }, true, true);
        }

        public static Profile byName(String name) {
            if (name != null) {
                for (Profile p : values()) {
                    if (p.label.equalsIgnoreCase(name)) {
                        return p;
                    }
                }
            }
            return VANILLA;
        }

        public static String[] labels() {
            Profile[] values = values();
            String[] out = new String[values.length];
            for (int i = 0; i < values.length; i++) {
                out[i] = values[i].label;
            }
            return out;
        }

        public long nextDelayMs() {
            if (maxDelayMs <= minDelayMs) return minDelayMs;
            return ThreadLocalRandom.current().nextLong(minDelayMs, maxDelayMs + 1);
        }
    }

    private PveBypass() {}

    public static void rotateTo(Vec3d target, Profile profile, ModuleStructure owner) {
        if (target == null) return;
        Angle angle = MathAngle.calculateAngle(target);
        AngleConnection.INSTANCE.rotateTo(angle, 6, profile.angleConfig, TaskPriority.HIGH_IMPORTANCE_1, owner);
    }

    public static void holdSilent(ModuleStructure owner, Profile profile) {
        AngleConnection ac = AngleConnection.INSTANCE;
        Angle held = ac.getCurrentAngle();
        if (held == null) held = ac.getOutgoingAngle();
        if (held == null) held = ac.getServerAngle();
        if (held == null) return;
        ac.rotateTo(held, 6, profile.angleConfig, TaskPriority.HIGH_IMPORTANCE_1, owner);
    }

    public static void selectBestTool(BlockState state) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || state == null) return;
        int bestSlot = -1;
        float bestSpeed = 1.0F;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty()) continue;
            float speed = stack.getMiningSpeedMultiplier(state);
            if (speed > bestSpeed) {
                bestSpeed = speed;
                bestSlot = i;
            }
        }
        if (bestSlot != -1 && mc.player.getInventory().getSelectedSlot() != bestSlot) {
            mc.player.getInventory().setSelectedSlot(bestSlot);
        }
    }

    public static void applyMovementOrWalk(BotMovementController movement, BlockPos targetPos, InputEvent event) {
        applyMovementOrWalk(movement, targetPos, Profile.FUNTIME, event);
    }

    public static void applyMovementOrWalk(BotMovementController movement, BlockPos targetPos, Profile profile, InputEvent event) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || targetPos == null) return;
        if (movement != null && movement.isActive() && !movement.getPath().isEmpty()) {
            PlayerInput in = movement.applyInput(event.getInput());
            if (!profile.allowSprintNear && in.sprint()) {
                double distSq = mc.player.getEntityPos().squaredDistanceTo(Vec3d.ofCenter(targetPos));
                if (distSq < 25.0) {
                    in = new PlayerInput(in.forward(), in.backward(), in.left(), in.right(), in.jump(), in.sneak(), false);
                }
            }
            event.setInput(in);
            return;
        }
        Vec3d diff = Vec3d.ofCenter(targetPos).subtract(mc.player.getEntityPos());
        double horizSq = diff.x * diff.x + diff.z * diff.z;
        if (horizSq < 0.35) return;
        double degrees = MathHelper.wrapDegrees(MoveUtil.getDegreesRelativeToView(diff, mc.player.getYaw()));
        boolean jump = mc.player.horizontalCollision && mc.player.isOnGround();
        boolean sprint = mc.player.isOnGround() && Math.abs(degrees) < 40.0 && horizSq > (profile.allowSprintNear ? 4.0 : 25.0);
        PlayerInput base = new PlayerInput(false, false, false, false, jump, false, sprint);
        event.setInput(MoveUtil.getDirectionalInputForDegrees(base, degrees, 18.0F));
    }
}
