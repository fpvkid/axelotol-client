package axelotol.modules.impl.combat;

import lombok.Getter;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.Vec3d;
import axelotol.AxelotolClient;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.EventType;
import axelotol.events.impl.GameLeftEvent;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.util.math.TaskPriority;
import axelotol.util.Instance;

import java.util.concurrent.atomic.AtomicReference;

@FunctionRegister(name = "Velocity", category = ModuleCategory.COMBAT, description = "Уменьшает отбрасывание после попадания")
public class Velocity extends ModuleStructure {
    @Getter
    private final SelectSetting mode = new SelectSetting("Режим", "Способ уменьшения отбрасывания")
            .value("Grim-V", "Grim-N", "Grim-J").onChange(this::reset);
    private final AtomicReference<Vec3d> impulse = new AtomicReference<>();
    private Vec3d push;
    private int ticks;
    private boolean hop;

    public static Velocity getInstance() {
        return Instance.get(Velocity.class);
    }

    public Velocity() {
        settings(mode);
    }

    public void accept(Vec3d velocity) {
        if (isState()) impulse.set(velocity);
    }

    public void corrected() {
        reset();
    }

    @EventHandler
    public void onRotation(RotationUpdateEvent event) {
        if (event.getType() != EventType.PRE || !mode.isSelected("Grim-J")) return;
        Vec3d next = impulse.get();
        Vec3d velocity = next != null ? next : push;
        kkkkk aura = kkkkk.getInstance();
        TriggerBot trigger = TriggerBot.getInstance();
        if (velocity == null || next == null && ticks <= 0 || mc.player == null || mc.currentScreen != null
                || mc.player.isUsingItem() || mc.player.hasVehicle() || mc.player.isGliding()
                || mc.player.isTouchingWater() || mc.player.isInLava() || mc.player.isClimbing()
                || mc.player.isSneaking() || CombatLock.isTotemBusy() || CombatLock.isUtilityBusy()
                || aura != null && aura.isState() && kkkkk.target != null
                || trigger != null && trigger.isState() && trigger.target != null
                || Math.hypot(velocity.x, velocity.z) < 0.05 || !CombatLock.tryAcquireRotation(this)) {
            releaseAim();
            return;
        }
        float yaw = (float) Math.toDegrees(Math.atan2(velocity.x, -velocity.z));
        AngleConnection.INSTANCE.rotateTo(new Angle(yaw, mc.player.getPitch()), 1, CombatLock.PACKET_CONFIG,
                TaskPriority.HIGH_IMPORTANCE_1, this);
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (mc.player == null || mc.currentScreen != null || mc.player.hasVehicle() || mc.player.isGliding()
                || mc.player.isTouchingWater() || mc.player.isInLava() || mc.player.isClimbing() || event.getInput().sneak()
                || AutoTotem.getInstance().isSwapping()) {
            reset();
            return;
        }
        Vec3d next = impulse.getAndSet(null);
        if (next != null) {
            if (next.x * next.x + next.z * next.z < 0.0025) {
                stop();
                return;
            }
            push = next;
            ticks = mode.isSelected("Grim-V") ? 6 : mode.isSelected("Grim-N") ? 10 : 12;
            hop = !mode.isSelected("Grim-N") && next.y > 0 && next.y <= 0.42;
        }
        if (push == null || ticks <= 0) {
            stop();
            return;
        }
        double view = Math.toRadians(mc.player.getYaw());
        double x = event.sideways() * Math.cos(view) - event.forward() * Math.sin(view);
        double z = event.forward() * Math.cos(view) + event.sideways() * Math.sin(view);
        if (x * push.x + z * push.z > 0) {
            stop();
            return;
        }
        ticks--;
        if (mc.player.hurtTime <= 0) return;
        Vec3d velocity = mc.player.getVelocity();
        if (push.x * velocity.x + push.z * velocity.z <= (mode.isSelected("Grim-V") ? 0.0025 : 0.0001)) {
            stop();
            return;
        }
        if (!mode.isSelected("Grim-V")) {
            trim(event, velocity);
            return;
        }
        double yaw = Math.toRadians(mc.player.getYaw());
        double forward = push.x * Math.sin(yaw) - push.z * Math.cos(yaw);
        double sideways = -push.x * Math.cos(yaw) - push.z * Math.sin(yaw);
        int f = Math.abs(forward) > Math.abs(sideways) * 0.4142 ? (forward > 0 ? 1 : -1) : 0;
        int s = Math.abs(sideways) > Math.abs(forward) * 0.4142 ? (sideways > 0 ? 1 : -1) : 0;
        event.setDirectionalLow(f > 0, f < 0, s > 0, s < 0);
        event.setSprinting(f > 0 && mc.player.getHungerManager().getFoodLevel() > 6 && !shouldSuppressSprint());
        if (hop && mc.player.isOnGround()) {
            event.setJumping(true);
            hop = false;
        }
    }

    private void trim(InputEvent event, Vec3d velocity) {
        double yaw = Math.toRadians(AngleConnection.INSTANCE.correctedMoveYaw());
        double sin = Math.sin(yaw), cos = Math.cos(yaw);
        boolean ground = mc.player.isOnGround();
        double slip = mc.world.getBlockState(mc.player.getVelocityAffectingPos()).getBlock().getSlipperiness();
        double speed = mc.player.getMovementSpeed() / (mc.player.isSprinting() ? 1.3 : 1);
        boolean canSprint = mc.player.getHungerManager().getFoodLevel() > 6 && !mc.player.isUsingItem()
                && !mc.player.hasStatusEffect(StatusEffects.BLINDNESS)
                && (!mc.player.horizontalCollision || mc.player.collidedSoftly)
                && !shouldSuppressSprint();
        double size = Math.hypot(push.x, push.z);
        double best = Double.POSITIVE_INFINITY;
        int bestF = 0, bestS = 0;
        boolean bestSprint = false;
        for (int f = -1; f <= 1; f++) {
            for (int s = -1; s <= 1; s++) {
                boolean sprint = canSprint && f > 0;
                double accel = ground ? speed * (sprint ? 1.3 : 1) * 0.21600002 / (slip * slip * slip)
                        : sprint ? 0.026 : 0.02;
                double norm = Math.max(1, Math.hypot(f, s));
                double x = velocity.x + (s * cos - f * sin) / norm * accel * 0.98;
                double z = velocity.z + (f * cos + s * sin) / norm * accel * 0.98;
                double outward = Math.max(0, (x * push.x + z * push.z) / size);
                double score = outward * 10 + x * x + z * z;
                if (score >= best) continue;
                best = score;
                bestF = f;
                bestS = s;
                bestSprint = sprint;
            }
        }
        event.setDirectionalLow(bestF > 0, bestF < 0, bestS > 0, bestS < 0);
        event.markMoveHandled();
        event.setSprinting(bestSprint);
        boolean jump = mode.isSelected("Grim-J") && hop && ground && bestSprint
                && (-sin * push.x + cos * push.z) / size < -0.9
                && velocity.x * push.x + velocity.z * push.z > size * 0.15;
        event.setJumping(jump);
        if (jump) hop = false;
    }

    private static boolean shouldSuppressSprint() {
        AxelotolClient client = AxelotolClient.getInstance();
        return client != null
                && client.getCore() != null
                && client.getCore().getAttackPerpetrator() != null
                && client.getCore().getAttackPerpetrator().getAttackHandler().shouldSuppressAutoSprint();
    }

    @EventHandler
    public void onWorldChange(WorldChangeEvent event) {
        reset();
    }

    @EventHandler
    public void onGameLeft(GameLeftEvent event) {
        reset();
    }

    @Override
    public void activate() {
        reset();
    }

    @Override
    public void deactivate() {
        reset();
    }

    private void reset() {
        impulse.set(null);
        stop();
    }

    private void stop() {
        push = null;
        ticks = 0;
        hop = false;
        releaseAim();
    }

    private void releaseAim() {
        if (AngleConnection.INSTANCE.isControlledBy(this)) AngleConnection.INSTANCE.startReturning();
        CombatLock.release(this);
    }
}
