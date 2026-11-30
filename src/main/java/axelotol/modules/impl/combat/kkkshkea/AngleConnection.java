package axelotol.modules.impl.combat.kkkshkea;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.math.MathHelper;
import axelotol.AxelotolClient;
import axelotol.events.api.EventHandler;
import axelotol.events.api.EventManager;
import axelotol.events.api.types.EventType;
import axelotol.events.impl.*;
import axelotol.modules.impl.combat.kkkkk;
import axelotol.modules.module.ModuleStructure;
import axelotol.util.IMinecraft;
import axelotol.util.math.TaskPriority;
import axelotol.util.math.TaskProcessor;
import axelotol.util.string.PlayerInteractionHelper;

@Getter
@Setter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AngleConnection implements IMinecraft {
    public static AngleConnection INSTANCE = new AngleConnection();

    AngleConstructor lastRotationPlan;
    ModuleStructure activeProvider;
    final TaskProcessor<AngleConstructor> rotationPlanTaskProcessor = new TaskProcessor<>();
    public Angle currentAngle;
    Angle previousAngle;
    Angle serverAngle = new Angle(0, 0);
    Angle oldServerAngle = new Angle(0, 0);
    Angle fakeAngle;
    boolean returning;
    float rampUpFactor = 1.0f;
    boolean lastMoveCorrection;
    boolean lastFreeCorrection;
    float lastSentYaw;
    float lastSentPitch;
    boolean lastSentValid;
    float lastContinuousYaw = Float.NaN;
    boolean lastContinuousYawValid;
    boolean silentServerAim;
    int lastTickAge = Integer.MIN_VALUE;
    boolean requireUpdate;
    boolean useOverride;
    Angle outgoingAngle;

    public AngleConnection() {
        EventManager.register(this);
    }

    public void setOutgoing(float yaw, float pitch) {
        this.oldServerAngle = outgoingAngle;
        float clampedPitch = MathHelper.clamp(pitch, -90f, 90f);
        this.outgoingAngle = new Angle(yaw, clampedPitch);
        this.lastContinuousYaw = yaw;
        this.lastContinuousYawValid = true;
    }

    public void syncIdleOutgoing(float yaw, float pitch) {
        setOutgoing(lastContinuousYawValid ? Yaw.unwrap(lastContinuousYaw, yaw) : yaw, pitch);
    }

    public void setSilentServerAim(Angle angle) {
        if (angle == null) {
            silentServerAim = false;
            return;
        }
        silentServerAim = true;
        Angle applied = angle.adjustSensitivity();
        setOutgoing(applied.getYaw(), applied.getPitch());
        serverAngle = applied;
    }

    public void clearSilentServerAim() {
        silentServerAim = false;
    }

    public boolean isSilentServerAim() {
        return silentServerAim;
    }

    public Angle getOutgoingAngle() {
        if (currentAngle != null) return currentAngle;
        if (outgoingAngle != null) return outgoingAngle;
        return serverAngle != null ? serverAngle : getRotation();
    }

    public void setRotation(Angle value) {
        if (value == null) {
            this.previousAngle = this.currentAngle != null ? this.currentAngle : MathAngle.cameraAngle();
            this.currentAngle = null;
            return;
        }
        this.previousAngle = this.currentAngle;
        float base = lastSentValid ? lastSentYaw : lastContinuousYawValid
                ? lastContinuousYaw
                : (mc.player != null ? mc.player.getYaw() : value.getYaw());
        float continuousYaw = Math.abs(value.getYaw() - base) <= 180.0f
                ? value.getYaw()
                : Yaw.unwrap(base, value.getYaw());
        float clampedPitch = MathHelper.clamp(value.getPitch(), -90f, 90f);
        this.lastContinuousYaw = continuousYaw;
        this.lastContinuousYawValid = true;
        this.currentAngle = new Angle(continuousYaw, clampedPitch);
        this.oldServerAngle = this.outgoingAngle;
        this.outgoingAngle = this.currentAngle;
    }

    public Angle getRotation() {
        return currentAngle != null ? currentAngle : MathAngle.cameraAngle();
    }

    public Angle getFakeRotation() {
        if (fakeAngle != null) return fakeAngle;
        return currentAngle != null ? currentAngle : previousAngle != null ? previousAngle : MathAngle.cameraAngle();
    }

    public void setFakeRotation(Angle angle) {
        this.fakeAngle = angle;
    }

    public Angle getPreviousRotation() {
        if (currentAngle != null && previousAngle != null) return previousAngle;
        if (mc.player == null) return currentAngle != null ? currentAngle : MathAngle.cameraAngle();
        return new Angle(mc.player.lastYaw, mc.player.lastPitch);
    }

    public Angle getMoveRotation() {
        return currentAngle != null ? currentAngle : MathAngle.cameraAngle();
    }

    public AngleConstructor getCurrentRotationPlan() {
        AngleConstructor active = rotationPlanTaskProcessor.fetchActiveTaskValue();
        return active != null ? active : lastRotationPlan;
    }

    public boolean isControlledBy(ModuleStructure module) {
        if (module == null) return false;
        ModuleStructure current = rotationPlanTaskProcessor.fetchActiveProvider();
        return (current != null ? current : activeProvider) == module;
    }

    public boolean isControlledByOther(ModuleStructure module) {
        ModuleStructure current = rotationPlanTaskProcessor.fetchActiveProvider();
        ModuleStructure owner = current != null ? current : activeProvider;
        return owner != null && owner != module;
    }

    public void rotateTo(Angle.VecRotation vecRotation, LivingEntity entity, int reset, AngleConfig configurable, TaskPriority taskPriority, ModuleStructure provider) {
        rotateTo(configurable.createRotationPlan(vecRotation.getAngle(), vecRotation.getVec(), entity, reset), taskPriority, provider);
    }

    public void rotateTo(Angle angle, int reset, AngleConfig configurable, TaskPriority taskPriority, ModuleStructure provider) {
        rotateTo(configurable.createRotationPlan(angle, angle.toVector(), null, reset), taskPriority, provider);
    }

    public void rotateTo(Angle angle, AngleConfig configurable, TaskPriority taskPriority, ModuleStructure provider) {
        rotateTo(configurable.createRotationPlan(angle, angle.toVector(), null, 1), taskPriority, provider);
    }

    public void rotateTo(AngleConstructor plan, TaskPriority taskPriority, ModuleStructure provider) {
        boolean handoff = currentAngle == null || returning || activeProvider != provider
                || (lastRotationPlan != null && lastRotationPlan.getAngleSmooth() != plan.getAngleSmooth());
        if (handoff) {
            kkkkk aura = kkkkk.getInstance();
            rampUpFactor = (aura != null && aura.isState()) ? 1.0f : 0.88f;
        }
        returning = false;
        rotationPlanTaskProcessor.addTask(new TaskProcessor.Task<>(1, taskPriority.getPriority(), provider, plan));
    }

    public void release(ModuleStructure provider) {
        rotationPlanTaskProcessor.removeTasks(provider);
        if (activeProvider == provider) {
            activeProvider = null;
            if (rotationPlanTaskProcessor.fetchActiveProvider() == null) {
                Angle clientAngle = mc.player != null ? MathAngle.cameraAngle() : null;
                if (currentAngle != null && lastRotationPlan != null && clientAngle != null
                        && computeRotationDifference(currentAngle, clientAngle) > 1.2) {
                    returning = true;
                    rotationPlanTaskProcessor.tickCounter = 0;
                } else {
                    lastRotationPlan = null;
                    setRotation(null);
                    returning = false;
                    lastMoveCorrection = false;
                    lastFreeCorrection = false;
                }
            } else {
                lastRotationPlan = null;
            }
        }
    }

    public void update() {
        activeProvider = rotationPlanTaskProcessor.fetchActiveProvider();
        AngleConstructor activePlan = getCurrentRotationPlan();
        if (activePlan != lastRotationPlan) {
            rotationPlanTaskProcessor.tickCounter = 0;
        }
        if (activePlan == null) {
            activeProvider = null;
            if (currentAngle != null) {
                setRotation(null);
                previousAngle = null;
                lastRotationPlan = null;
                returning = false;
                fakeAngle = null;
                lastMoveCorrection = false;
                lastFreeCorrection = false;
            }
            return;
        }

        lastMoveCorrection = activePlan.isMoveCorrection();
        lastFreeCorrection = activePlan.isFreeCorrection();
        Angle clientAngle = MathAngle.cameraAngle();
        if (lastRotationPlan != null && activeProvider == null) {
            double diffToPlayer = computeRotationDifference(currentAngle != null ? currentAngle : serverAngle, clientAngle);
            int maxReturnTicks = 8;
            double returnSnapEps = 1.5;
            if (diffToPlayer <= returnSnapEps || rotationPlanTaskProcessor.tickCounter >= maxReturnTicks) {
                setRotation(null);
                previousAngle = null;
                lastRotationPlan = null;
                activeProvider = null;
                returning = false;
                fakeAngle = null;
                lastMoveCorrection = false;
                lastFreeCorrection = false;
                rotationPlanTaskProcessor.tickCounter = 0;
                return;
            }
        }

        Angle fromAngle = currentAngle != null ? currentAngle : clientAngle;
        Angle rawAngle = activePlan.nextRotation(fromAngle, activeProvider == null);

        if (rampUpFactor < 1.0f) {
            kkkkk aura = kkkkk.getInstance();
            float yawDelta = MathHelper.wrapDegrees(rawAngle.getYaw() - fromAngle.getYaw());
            float pitchDelta = rawAngle.getPitch() - fromAngle.getPitch();
            rawAngle = new Angle(
                    fromAngle.getYaw() + yawDelta * rampUpFactor,
                    MathHelper.clamp(fromAngle.getPitch() + pitchDelta * rampUpFactor, -90f, 90f)
            );
            float rampStep = (aura != null && aura.isState() && aura.isAdaptiveBoostActive()) ? 0.65f : 0.50f;
            rampUpFactor = Math.min(1.0f, rampUpFactor + rampStep);
        }

        Angle newAngle = rawAngle.adjustSensitivity();
        setRotation(newAngle);
        lastRotationPlan = activePlan;
        rotationPlanTaskProcessor.tick(1);
    }

    public static double computeRotationDifference(Angle a, Angle b) {
        if (a == null || b == null) return 0.0;
        return Math.hypot(Math.abs(computeAngleDifference(a.getYaw(), b.getYaw())), Math.abs(a.getPitch() - b.getPitch()));
    }

    public static float computeAngleDifference(float a, float b) {
        return MathHelper.wrapDegrees(a - b);
    }

    public float correctedMoveYaw() {
        float cameraYaw = mc.player != null ? mc.player.getYaw() : currentAngle != null ? currentAngle.getYaw() : 0f;
        return currentAngle != null && lastMoveCorrection ? currentAngle.getYaw() : cameraYaw;
    }

    public void clear() {
        rotationPlanTaskProcessor.activeTasks.clear();
        activeProvider = null;
    }

    public void startReturning() {
        clear();
        if (currentAngle != null && lastRotationPlan != null) {
            returning = true;
            rotationPlanTaskProcessor.tickCounter = 0;
        } else {
            currentAngle = null;
            previousAngle = null;
            lastRotationPlan = null;
            returning = false;
            lastMoveCorrection = false;
            lastFreeCorrection = false;
        }
        fakeAngle = null;
        rampUpFactor = 1.0f;
    }

    public void reset() {
        clear();
        silentServerAim = false;
        currentAngle = null;
        previousAngle = null;
        fakeAngle = null;
        lastRotationPlan = null;
        rotationPlanTaskProcessor.tickCounter = 0;
        returning = false;
        rampUpFactor = 1.0f;
        lastMoveCorrection = false;
        lastFreeCorrection = false;
        outgoingAngle = null;
        oldServerAngle = serverAngle;
        lastTickAge = Integer.MIN_VALUE;
        requireUpdate = false;
    }

    public void clearStaleRotationAfterDimensionChange() {
        UseAim.cancel();
        reset();
        lastContinuousYaw = Float.NaN;
        lastContinuousYawValid = false;
        lastSentValid = false;
        serverAngle = mc.player != null ? new Angle(mc.player.getYaw(), mc.player.getPitch()) : new Angle(0, 0);
        oldServerAngle = serverAngle;
    }

    @EventHandler
    public void onWorldChange(WorldChangeEvent event) {
        clearStaleRotationAfterDimensionChange();
        kkkkk.clearStaleWorldCombatState();
        try {
            AxelotolClient init = AxelotolClient.getInstance();
            if (init != null && init.getCore() != null && init.getCore().getAttackPerpetrator() != null) {
                var attackHandler = init.getCore().getAttackPerpetrator().getAttackHandler();
                attackHandler.discardSprintState();
                attackHandler.resetPendingState();
            }
        } catch (Throwable ignored) {
        }
    }

    @EventHandler
    public void onPlayerVelocityStrafe(PlayerVelocityStrafeEvent e) {
        if (currentAngle == null || !lastMoveCorrection) return;
        e.setVelocity(Entity.movementInputToVelocity(e.getMovementInput(), e.getSpeed(), correctedMoveYaw()));
    }

    public void tickUpdate() {
        if (mc.player == null || mc.world == null) return;
        if (lastTickAge == mc.player.age && !requireUpdate) return;
        lastTickAge = mc.player.age;
        requireUpdate = false;
        EventManager.callEvent(new RotationUpdateEvent(EventType.PRE));
        update();
        EventManager.callEvent(new RotationUpdateEvent(EventType.ON));
    }

    @EventHandler
    public void onRender(McRenderEvent e) {
        if (!requireUpdate) return;
        tickUpdate();
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.isCancelled()) return;
        switch (event.getPacket()) {
            case PlayerMoveC2SPacket player when player.changesLook() -> {
                Angle sent = new Angle(
                        player.getYaw(1),
                        MathHelper.clamp(player.getPitch(1), -90f, 90f));
                if (isOwnOutgoing(sent)) {
                    observeSentDelta(sent);
                }
                serverAngle = sent;
            }
            case PlayerPositionLookS2CPacket player -> {
                serverAngle = new Angle(
                        MathHelper.wrapDegrees(player.change().yaw()),
                        MathHelper.clamp(player.change().pitch(), -90f, 90f));
                lastSentValid = false;
                lastContinuousYaw = Float.NaN;
                lastContinuousYawValid = false;
                outgoingAngle = null;
            }
            case PlayerInteractItemC2SPacket use -> {
                if (useOverride) return;
                Angle stamp = currentAngle;
                float targetYaw = stamp != null ? stamp.getYaw()
                        : lastContinuousYawValid ? Yaw.unwrap(lastContinuousYaw, use.getYaw()) : use.getYaw();
                float targetPitch = MathHelper.clamp(stamp != null ? stamp.getPitch() : use.getPitch(), -90f, 90f);
                if (use.getYaw() == targetYaw && use.getPitch() == targetPitch) return;
                PlayerInteractItemC2SPacket modified = new PlayerInteractItemC2SPacket(
                        use.getHand(),
                        use.getSequence(),
                        targetYaw,
                        targetPitch
                );
                PlayerInteractionHelper.sendPacketWithOutEvent(modified);
                event.setCancelled(true);
            }
            default -> {}
        }
    }

    private boolean isOwnOutgoing(Angle sent) {
        if (outgoingAngle == null) return true;
        float yawGap = Math.abs(MathHelper.wrapDegrees(sent.getYaw() - outgoingAngle.getYaw()));
        float pitchGap = Math.abs(sent.getPitch() - outgoingAngle.getPitch());
        return yawGap < 0.05f && pitchGap < 0.05f;
    }

    private void observeSentDelta(Angle sent) {
        lastSentYaw = sent.getYaw();
        lastSentPitch = sent.getPitch();
        lastSentValid = true;
    }
}
