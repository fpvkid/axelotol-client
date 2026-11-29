package axelotol.modules.impl.pve;

import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConfig;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.impl.combat.kkkshkea.impl.RotateConstructor;
import axelotol.events.impl.InputEvent;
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
        VANILLA("Обычный", 60, 95, 4.4, false),
        HOLYWORLD("HolyWorld", 125, 190, 4.1, true),
        SPOOKYTIME("SpookyTime", 105, 165, 4.2, true),
        FUNTIME("FunTime", 115, 175, 4.2, true),
        REALLYWORLD("ReallyWorld", 90, 145, 4.3, true);

        public final String label;
        public final long minDelayMs;
        public final long maxDelayMs;
        public final double reach;
        public final boolean smoothRotate;

        Profile(String label, long minDelayMs, long maxDelayMs, double reach, boolean smoothRotate) {
            this.label = label;
            this.minDelayMs = minDelayMs;
            this.maxDelayMs = maxDelayMs;
            this.reach = reach;
            this.smoothRotate = smoothRotate;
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

    private static final RotateConstructor SMOOTH_ROTATE = new RotateConstructor("PveSmooth") {
        @Override
        public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
            Angle delta = MathAngle.calculateDelta(currentAngle, targetAngle);
            float yawStep = MathHelper.clamp(delta.getYaw() * 0.45F, -14.0F, 14.0F);
            float pitchStep = MathHelper.clamp(delta.getPitch() * 0.45F, -11.0F, 11.0F);
            return new Angle(
                    currentAngle.getYaw() + yawStep,
                    MathHelper.clamp(currentAngle.getPitch() + pitchStep, -89.5F, 89.5F)
            );
        }

        @Override
        public Vec3d randomValue() {
            return Vec3d.ZERO;
        }
    };

    private static final AngleConfig SMOOTH_CONFIG = new AngleConfig(SMOOTH_ROTATE, true, true);

    private PveBypass() {}

    public static void rotateTo(Vec3d target, Profile profile, ModuleStructure owner) {
        if (target == null) return;
        Angle angle = MathAngle.calculateAngle(target);
        if (profile == Profile.SPOOKYTIME) {
            float jitter = (ThreadLocalRandom.current().nextFloat() - 0.5F) * 0.35F;
            angle = new Angle(angle.getYaw() + jitter, angle.getPitch() + jitter * 0.5F);
        }
        AngleConnection.INSTANCE.rotateTo(angle, 2, profile.smoothRotate ? SMOOTH_CONFIG : AngleConfig.DEFAULT, TaskPriority.HIGH_IMPORTANCE_1, owner);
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
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || targetPos == null) return;
        if (movement != null && movement.isActive() && !movement.getPath().isEmpty()) {
            event.setInput(movement.applyInput(event.getInput()));
            return;
        }
        Vec3d diff = Vec3d.ofCenter(targetPos).subtract(mc.player.getEntityPos());
        double horizSq = diff.x * diff.x + diff.z * diff.z;
        if (horizSq < 0.35) return;
        double degrees = MathHelper.wrapDegrees(MoveUtil.getDegreesRelativeToView(diff, mc.player.getYaw()));
        boolean jump = mc.player.horizontalCollision && mc.player.isOnGround();
        boolean sprint = mc.player.isOnGround() && Math.abs(degrees) < 45.0 && horizSq > 4.0;
        PlayerInput base = new PlayerInput(false, false, false, false, jump, false, sprint);
        event.setInput(MoveUtil.getDirectionalInputForDegrees(base, degrees, 18.0F));
    }
}
