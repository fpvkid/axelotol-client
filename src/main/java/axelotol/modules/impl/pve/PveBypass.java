package axelotol.modules.impl.pve;

import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConfig;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.module.ModuleStructure;
import axelotol.util.math.TaskPriority;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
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

    private PveBypass() {}

    public static void rotateTo(Vec3d target, Profile profile, ModuleStructure owner) {
        if (target == null) return;
        Angle angle = MathAngle.calculateAngle(target);
        if (profile == Profile.SPOOKYTIME) {
            float jitter = (ThreadLocalRandom.current().nextFloat() - 0.5F) * 0.45F;
            angle = new Angle(angle.getYaw() + jitter, angle.getPitch() + jitter * 0.5F);
        }
        AngleConnection.INSTANCE.rotateTo(angle, AngleConfig.DEFAULT, TaskPriority.HIGH_IMPORTANCE_1, owner);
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
}
