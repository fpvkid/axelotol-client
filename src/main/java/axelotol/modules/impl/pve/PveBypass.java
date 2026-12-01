package axelotol.modules.impl.pve;

import axelotol.events.impl.InputEvent;
import axelotol.modules.impl.combat.CombatLock;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConfig;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.impl.combat.kkkshkea.impl.RotateConstructor;
import axelotol.modules.module.ModuleStructure;
import axelotol.util.autobrew.BotMovementController;
import axelotol.util.math.HumanRotationEmulator;
import axelotol.util.math.RotationDynamics;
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

import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

public final class PveBypass {

    public enum AimHint {
        TRACK,
        PRECISION,
        HOLD
    }

    public static final class CameraState {
        private long lastFrameNs;
        private boolean initialized;
        private float rawYaw;
        private float rawPitch;
        private float lastAppliedYaw;
        private float lastAppliedPitch;
        private float velYaw;
        private float velPitch;

        public void reset() {
            lastFrameNs = 0L;
            initialized = false;
            velYaw = 0.0F;
            velPitch = 0.0F;
        }
    }

    private abstract static class PveRotateConstructor extends RotateConstructor {
        protected AimHint activeHint = AimHint.TRACK;
        protected Object activeKey;

        protected PveRotateConstructor(String name) {
            super(name);
        }

        void updateContext(AimHint hint, Object targetKey) {
            this.activeHint = hint != null ? hint : AimHint.TRACK;
            if (!Objects.equals(this.activeKey, targetKey)) {
                this.activeKey = targetKey;
                onTargetChanged();
            }
        }

        protected void onTargetChanged() {
        }

        protected Angle returnStep(Angle currentAngle, Angle targetAngle) {
            float curYaw = currentAngle != null ? currentAngle.getYaw() : (mc.player != null ? mc.player.getYaw() : 0f);
            float curPitch = currentAngle != null ? currentAngle.getPitch() : (mc.player != null ? mc.player.getPitch() : 0f);
            float dy = MathHelper.wrapDegrees(targetAngle.getYaw() - curYaw);
            float dp = targetAngle.getPitch() - curPitch;
            float stepY = clampToward(MathHelper.clamp(dy * 0.78f, -capStep(58f), capStep(58f)), dy);
            float stepP = clampToward(MathHelper.clamp(dp * 0.78f, -capStep(40f), capStep(40f)), dp);
            return new Angle(MathHelper.wrapDegrees(curYaw + stepY), MathHelper.clamp(curPitch + stepP, -90f, 90f));
        }

        protected Angle holdStep(Angle currentAngle, Angle targetAngle) {
            if (currentAngle == null) {
                return targetAngle;
            }
            float dy = MathHelper.wrapDegrees(targetAngle.getYaw() - currentAngle.getYaw());
            float dp = targetAngle.getPitch() - currentAngle.getPitch();
            if (Math.hypot(dy, dp) < 0.15f) {
                return currentAngle;
            }
            float stepY = clampToward(MathHelper.clamp(dy * 0.65f, -capStep(24f), capStep(24f)), dy);
            float stepP = clampToward(MathHelper.clamp(dp * 0.65f, -capStep(18f), capStep(18f)), dp);
            return new Angle(MathHelper.wrapDegrees(currentAngle.getYaw() + stepY), MathHelper.clamp(currentAngle.getPitch() + stepP, -90f, 90f));
        }

        @Override
        public Vec3d randomValue() {
            return Vec3d.ZERO;
        }
    }

    /**
     * Port of KillAura's FTAngle for PVE targets: pitch history lag, dual-harmonic wave
     * attenuated on precision lock, randomized lerp, sensScale/capStep, and clampToward.
     */
    private static final class PveFuntimeConstructor extends PveRotateConstructor {
        private final float[] pitchHistory = new float[30];
        private int trackTicks;
        private float lastGoalYaw;
        private float lastGoalPitch;

        PveFuntimeConstructor() {
            super("Pve-FunTime");
        }

        @Override
        public void reset() {
            trackTicks = 0;
            activeKey = null;
            Arrays.fill(pitchHistory, 0f);
        }

        @Override
        protected void onTargetChanged() {
            trackTicks = 0;
        }

        @Override
        public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
            if (mc.player == null) return targetAngle;
            if (vec3d == null) return returnStep(currentAngle, targetAngle);
            if (activeHint == AimHint.HOLD) return holdStep(currentAngle, targetAngle);

            float curYaw = currentAngle != null ? currentAngle.getYaw() : mc.player.getYaw();
            float curPitch = currentAngle != null ? currentAngle.getPitch() : mc.player.getPitch();
            float yawToTarget = targetAngle.getYaw();
            float pitchToTarget = targetAngle.getPitch();

            float goalJump = (float) Math.hypot(
                    MathHelper.wrapDegrees(yawToTarget - lastGoalYaw),
                    pitchToTarget - lastGoalPitch
            );
            if (trackTicks == 0 || (activeKey == null && goalJump > 12f)) {
                trackTicks = 0;
                Arrays.fill(pitchHistory, pitchToTarget);
            }
            lastGoalYaw = yawToTarget;
            lastGoalPitch = pitchToTarget;
            trackTicks++;

            System.arraycopy(pitchHistory, 0, pitchHistory, 1, 29);
            pitchHistory[0] = pitchToTarget;

            float t = mc.player.age;
            float smoothW = (float) (Math.sin(t * 0.40) * 1.9 + Math.sin(t * 0.95 + 1.40) * 1.1);
            float smoothH = (float) (Math.cos(t * 0.50 + 0.70) * 0.35 + Math.cos(t * 0.78 + 3.10) * 0.85);

            ThreadLocalRandom r = ThreadLocalRandom.current();
            int histIdx = MathHelper.clamp(2 - trackTicks, 0, 2);
            float pitchTarget = pitchHistory[histIdx] + smoothH;

            float rawYawDelta = MathHelper.wrapDegrees(yawToTarget - curYaw);
            float rawPitchDelta = pitchToTarget - curPitch;
            float diffDeg = (float) Math.hypot(rawYawDelta, rawPitchDelta);
            boolean precision = activeHint == AimHint.PRECISION;
            boolean onBox = diffDeg <= 4.5f;

            float waveScale = precision ? (diffDeg < 3.0f ? 0.04f : 0.14f) : (onBox ? 0.35f : 0.22f);
            smoothW *= waveScale;
            smoothH *= waveScale;

            float yawLerp = precision ? (diffDeg < 3.0f ? 0.95f : 0.90f + r.nextFloat() * 0.08f) : (0.74f + r.nextFloat() * 0.14f);
            float pitchLerp = precision ? (diffDeg < 3.0f ? 0.94f : 0.88f + r.nextFloat() * 0.08f) : (0.72f + r.nextFloat() * 0.14f);

            float wavedYaw = yawToTarget + smoothW;
            float wavedPitch = precision ? pitchToTarget + smoothH : pitchTarget;
            float finalYaw = curYaw + MathHelper.wrapDegrees(wavedYaw - curYaw) * yawLerp;
            float finalPitch = MathHelper.lerp(pitchLerp, curPitch, wavedPitch);

            float maxYaw = capStep(precision ? 92f : 68f);
            float maxPitch = capStep(precision ? 60f : 44f);
            float goalYaw = precision ? yawToTarget : wavedYaw;
            float goalPitch = precision ? pitchToTarget : wavedPitch;
            float yawStep = clampToward(MathHelper.wrapDegrees(finalYaw - curYaw), MathHelper.wrapDegrees(goalYaw - curYaw));
            yawStep = MathHelper.clamp(yawStep, -maxYaw, maxYaw);
            float pitchStep = clampToward(finalPitch - curPitch, goalPitch - curPitch);
            pitchStep = MathHelper.clamp(pitchStep, -maxPitch, maxPitch);

            return new Angle(MathHelper.wrapDegrees(curYaw + yawStep), MathHelper.clamp(curPitch + pitchStep, -90f, 90f));
        }
    }

    /**
     * Port of KillAura's GrimAngle (SpookyTime) for PVE targets: velocity momentum,
     * burst flicks, HumanRotationEmulator + RotationDynamics, sensScale/capStep, clampToward.
     */
    private static final class PveGrimConstructor extends PveRotateConstructor {
        private int burstTicks;
        private float velYaw;
        private float velPitch;

        PveGrimConstructor() {
            super("Pve-SpookyTime");
        }

        @Override
        public void reset() {
            burstTicks = 0;
            velYaw = 0f;
            velPitch = 0f;
            activeKey = null;
        }

        @Override
        protected void onTargetChanged() {
            velYaw *= 0.35f;
            velPitch *= 0.35f;
        }

        @Override
        public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
            if (mc.player == null) return targetAngle;
            if (vec3d == null) {
                Angle ret = returnStep(currentAngle, targetAngle);
                velYaw = 0f;
                velPitch = 0f;
                return ret;
            }
            if (activeHint == AimHint.HOLD) {
                velYaw = 0f;
                velPitch = 0f;
                return holdStep(currentAngle, targetAngle);
            }

            Angle delta = MathAngle.calculateDelta(currentAngle, targetAngle);
            float yawDelta = MathHelper.wrapDegrees(delta.getYaw());
            float pitchDelta = delta.getPitch();
            float difference = Math.max(0.001f, (float) Math.hypot(Math.abs(yawDelta), Math.abs(pitchDelta)));

            boolean precision = activeHint == AimHint.PRECISION;
            boolean settled = difference < 2.2f;
            float urgency = RotationDynamics.urgencyFromAngleDiff(difference);
            ThreadLocalRandom random = ThreadLocalRandom.current();

            if (precision) {
                burstTicks = 0;
            } else if (burstTicks > 0) {
                burstTicks--;
            } else if (difference > 14f && random.nextFloat() < 0.28f) {
                burstTicks = random.nextInt(1, 3);
            }

            float baseSpeed;
            if (precision) {
                baseSpeed = MathHelper.lerp(urgency, 0.89f, 0.97f);
            } else {
                baseSpeed = settled ? 0.74f + random.nextFloat() * 0.12f : MathHelper.lerp(urgency, 0.76f, 0.92f);
                baseSpeed *= RotationDynamics.snapSpeedMultiplier(false, urgency);
            }
            if (burstTicks > 0) {
                baseSpeed = Math.min(0.99f, baseSpeed + 0.08f + random.nextFloat() * 0.03f);
            }

            HumanRotationEmulator emu = HumanRotationEmulator.get();
            float speed = emu.humanizeSpeed(baseSpeed, yawDelta, pitchDelta, difference, precision);

            float capYaw = capStep(precision || burstTicks > 0 ? 96f : 74f + random.nextFloat() * 8f);
            float capPitch = capStep(precision || burstTicks > 0 ? 64f : 48f + random.nextFloat() * 6f);

            float desiredYaw = MathHelper.clamp(yawDelta, -capYaw, capYaw) * speed;
            float desiredPitch = MathHelper.clamp(pitchDelta, -capPitch, capPitch) * speed;

            float blend = precision ? 0.91f : 0.80f;
            velYaw = velYaw * (1f - blend) + desiredYaw * blend;
            velPitch = velPitch * (1f - blend) + desiredPitch * blend;

            float jitterYaw = precision ? 0f : RotationDynamics.microYawJitter() * 0.07f + emu.yawNoiseOffset(false);
            float jitterPitch = precision ? 0f : RotationDynamics.microPitchJitter() * 0.05f + emu.pitchNoiseOffset(false);

            float stepYaw = clampToward(velYaw + jitterYaw, yawDelta);
            float stepPitch = clampToward(velPitch + jitterPitch, pitchDelta);

            return new Angle(
                    MathHelper.wrapDegrees(currentAngle.getYaw() + stepYaw),
                    MathHelper.clamp(currentAngle.getPitch() + stepPitch, -90f, 90f)
            );
        }
    }

    /**
     * Port of KillAura's MatrixAngle (HolyWorld) for PVE targets: tighter Matrix/Grim caps,
     * velocity momentum, HumanRotationEmulator, sensScale/capStep, clampToward.
     */
    private static final class PveMatrixConstructor extends PveRotateConstructor {
        private float velYaw;
        private float velPitch;

        PveMatrixConstructor() {
            super("Pve-HolyWorld");
        }

        @Override
        public void reset() {
            velYaw = 0f;
            velPitch = 0f;
            activeKey = null;
        }

        @Override
        protected void onTargetChanged() {
            velYaw *= 0.35f;
            velPitch *= 0.35f;
        }

        @Override
        public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
            if (mc.player == null) return targetAngle;
            if (vec3d == null) {
                velYaw = 0f;
                velPitch = 0f;
                return returnStep(currentAngle, targetAngle);
            }
            if (activeHint == AimHint.HOLD) {
                velYaw = 0f;
                velPitch = 0f;
                return holdStep(currentAngle, targetAngle);
            }

            Angle delta = MathAngle.calculateDelta(currentAngle, targetAngle);
            float yawDelta = MathHelper.wrapDegrees(delta.getYaw());
            float pitchDelta = delta.getPitch();
            float rotationDifference = Math.max(0.01f, (float) Math.hypot(Math.abs(yawDelta), Math.abs(pitchDelta)));

            boolean precision = activeHint == AimHint.PRECISION;
            ThreadLocalRandom r = ThreadLocalRandom.current();
            HumanRotationEmulator emu = HumanRotationEmulator.get();
            float urgency = RotationDynamics.urgencyFromAngleDiff(rotationDifference);

            float rawSpeed = precision
                    ? MathHelper.lerp(urgency, 0.88f, 0.96f)
                    : (rotationDifference < 3.0f ? 0.72f + r.nextFloat() * 0.14f : MathHelper.lerp(urgency, 0.76f, 0.92f));
            float speed = emu.humanizeSpeed(rawSpeed, yawDelta, pitchDelta, rotationDifference, precision);

            float capYaw = capStep(precision ? 92f : 70f);
            float capPitch = capStep(precision ? 60f : 46f);
            float desiredYaw = MathHelper.clamp(yawDelta, -capYaw, capYaw) * speed;
            float desiredPitch = MathHelper.clamp(pitchDelta, -capPitch, capPitch) * speed;

            float blend = precision ? 0.92f : 0.84f;
            velYaw = velYaw * (1f - blend) + desiredYaw * blend;
            velPitch = velPitch * (1f - blend) + desiredPitch * blend;

            float jitterYaw = precision ? 0f : RotationDynamics.microYawJitterWeighted(0.10f);
            float jitterPitch = precision ? 0f : RotationDynamics.microPitchJitterWeighted(0.06f);
            float accelPerturb = precision ? 1f : 1f + (r.nextFloat() - 0.5f) * 0.05f;

            float stepYaw = clampToward(velYaw * accelPerturb + jitterYaw, yawDelta);
            float stepPitch = clampToward(velPitch * accelPerturb + jitterPitch, pitchDelta);

            return new Angle(
                    MathHelper.wrapDegrees(currentAngle.getYaw() + stepYaw),
                    MathHelper.clamp(currentAngle.getPitch() + stepPitch, -90f, 90f)
            );
        }
    }

    /**
     * Port of KillAura's RWAngle (ReallyWorld) for PVE targets: drift ticks,
     * rwSpeedMultiplier, HumanRotationEmulator, sensScale/capStep, clampToward.
     */
    private static final class PveRwConstructor extends PveRotateConstructor {
        private int driftTicks;

        PveRwConstructor() {
            super("Pve-ReallyWorld");
        }

        @Override
        public void reset() {
            driftTicks = 0;
            activeKey = null;
        }

        @Override
        protected void onTargetChanged() {
            driftTicks = 0;
        }

        @Override
        public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
            if (mc.player == null) return targetAngle;
            if (vec3d == null) return returnStep(currentAngle, targetAngle);
            if (activeHint == AimHint.HOLD) return holdStep(currentAngle, targetAngle);

            Angle angleDelta = MathAngle.calculateDelta(currentAngle, targetAngle);
            float yawDelta = MathHelper.wrapDegrees(angleDelta.getYaw());
            float pitchDelta = angleDelta.getPitch();
            float rotationDifference = Math.max(0.002f, (float) Math.hypot(Math.abs(yawDelta), Math.abs(pitchDelta)));

            boolean precision = activeHint == AimHint.PRECISION;
            ThreadLocalRandom r = ThreadLocalRandom.current();
            if (driftTicks > 0) {
                driftTicks--;
            } else if (!precision && r.nextFloat() < 0.08f) {
                driftTicks = r.nextInt(1, 3);
            }

            float urgency = RotationDynamics.urgencyFromAngleDiff(rotationDifference);
            float base;
            if (precision) {
                base = MathHelper.lerp(urgency, 0.88f, 0.98f);
            } else {
                base = MathHelper.lerp(urgency, 0.64f, 0.94f);
                base = MathHelper.clamp(base * RotationDynamics.rwSpeedMultiplier(urgency), 0.56f, 0.98f);
            }
            if (driftTicks > 0 && !precision) {
                base *= 0.94f + r.nextFloat() * 0.05f;
            }

            HumanRotationEmulator emu = HumanRotationEmulator.get();
            float speed = emu.humanizeSpeed(base, yawDelta, pitchDelta, rotationDifference, precision);

            float capYaw = capStep((precision ? 92f : 68f) + r.nextFloat() * 10f);
            float capPitch = capStep((precision ? 60f : 44f) + r.nextFloat() * 8f);
            float moveYaw = MathHelper.clamp(yawDelta, -capYaw, capYaw);
            float movePitch = MathHelper.clamp(pitchDelta, -capPitch, capPitch);

            float jy = precision ? 0f : RotationDynamics.microYawJitter() * 0.25f + emu.yawNoiseOffset(false);
            float jp = precision ? 0f : RotationDynamics.microPitchJitter() * 0.20f + emu.pitchNoiseOffset(false);
            float accelPerturb = precision ? 1f : 1f + (r.nextFloat() - 0.5f) * 0.06f;

            float stepYaw = clampToward(moveYaw * accelPerturb * speed + jy, yawDelta);
            float stepPitch = clampToward(movePitch * accelPerturb * speed + jp, pitchDelta);

            return new Angle(
                    MathHelper.wrapDegrees(currentAngle.getYaw() + stepYaw),
                    MathHelper.clamp(currentAngle.getPitch() + stepPitch, -90f, 90f)
            );
        }
    }

    /**
     * Port of KillAura's BeastAngle for Vanilla/fast mode.
     */
    private static final class PveVanillaConstructor extends PveRotateConstructor {
        private float velYaw;
        private float velPitch;

        PveVanillaConstructor() {
            super("Pve-Vanilla");
        }

        @Override
        public void reset() {
            velYaw = 0f;
            velPitch = 0f;
            activeKey = null;
        }

        @Override
        public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
            if (mc.player == null) return targetAngle;
            if (vec3d == null) return returnStep(currentAngle, targetAngle);
            if (activeHint == AimHint.HOLD) return holdStep(currentAngle, targetAngle);

            Angle delta = MathAngle.calculateDelta(currentAngle, targetAngle);
            float yawDelta = MathHelper.wrapDegrees(delta.getYaw());
            float pitchDelta = delta.getPitch();

            float capYaw = capStep(122f);
            float capPitch = capStep(84f);
            float blend = activeHint == AimHint.PRECISION ? 0.96f : 0.90f;
            float desiredYaw = MathHelper.clamp(yawDelta, -capYaw, capYaw);
            float desiredPitch = MathHelper.clamp(pitchDelta, -capPitch, capPitch);
            velYaw = velYaw * (1f - blend) + desiredYaw * blend;
            velPitch = velPitch * (1f - blend) + desiredPitch * blend;

            float stepYaw = clampToward(velYaw, yawDelta);
            float stepPitch = clampToward(velPitch, pitchDelta);

            return new Angle(
                    MathHelper.wrapDegrees(currentAngle.getYaw() + stepYaw),
                    MathHelper.clamp(currentAngle.getPitch() + stepPitch, -90f, 90f)
            );
        }
    }

    public enum Profile {
        VANILLA("Обычный", 55, 90, 4.4, false, 0.85F, 55.0F, 40.0F, 6.0F, true, new PveVanillaConstructor()),
        HOLYWORLD("HolyWorld", 130, 195, 4.15, true, 0.48F, 26.0F, 18.0F, 3.0F, false, new PveMatrixConstructor()),
        SPOOKYTIME("SpookyTime", 105, 165, 4.2, true, 0.56F, 30.0F, 22.0F, 3.2F, true, new PveGrimConstructor()),
        FUNTIME("FunTime", 115, 175, 4.2, true, 0.52F, 28.0F, 20.0F, 3.0F, false, new PveFuntimeConstructor()),
        REALLYWORLD("ReallyWorld", 85, 140, 4.3, true, 0.62F, 34.0F, 24.0F, 3.8F, true, new PveRwConstructor());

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
        private final PveRotateConstructor constructor;
        public final AngleConfig angleConfig;

        Profile(String label, long minDelayMs, long maxDelayMs, double reach, boolean smoothRotate,
                float smoothFactor, float maxYawStep, float maxPitchStep, float settleDeg, boolean allowSprintNear,
                PveRotateConstructor constructor) {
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
            this.constructor = constructor;
            this.angleConfig = new AngleConfig(constructor, true, true);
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
        rotateTo(target, null, AimHint.TRACK, profile, owner);
    }

    public static void rotateTo(Vec3d target, Object targetKey, AimHint hint, Profile profile, ModuleStructure owner) {
        if (target == null || profile == null || owner == null) return;
        Angle angle = MathAngle.calculateAngle(target);
        rotateTo(angle, targetKey, hint, profile, owner);
    }

    public static void rotateTo(Angle angle, Object targetKey, AimHint hint, Profile profile, ModuleStructure owner) {
        if (angle == null || profile == null || owner == null) return;
        profile.constructor.updateContext(hint, targetKey);
        AngleConnection.INSTANCE.rotateTo(angle, 6, profile.angleConfig, TaskPriority.HIGH_IMPORTANCE_1, owner);
    }

    public static void holdSilent(ModuleStructure owner, Profile profile) {
        if (owner == null || profile == null) return;
        AngleConnection ac = AngleConnection.INSTANCE;
        Angle held = ac.getCurrentAngle();
        if (held == null) held = ac.getOutgoingAngle();
        if (held == null) held = ac.getServerAngle();
        if (held == null) return;
        profile.constructor.updateContext(AimHint.HOLD, null);
        ac.rotateTo(held, 6, profile.angleConfig, TaskPriority.HIGH_IMPORTANCE_1, owner);
    }

    public static void rotateCameraFrame(Vec3d target, CameraState state, AimHint hint, Profile profile) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null || mc.currentScreen != null || target == null || state == null || profile == null) {
            if (state != null) state.reset();
            return;
        }

        long now = System.nanoTime();
        float dt = state.lastFrameNs == 0L ? 0.016F
                : MathHelper.clamp((now - state.lastFrameNs) / 1_000_000_000.0F, 0.001F, 0.05F);
        state.lastFrameNs = now;

        Angle current = MathAngle.cameraAngle();
        if (!state.initialized
                || Math.abs(MathHelper.wrapDegrees(current.getYaw() - state.lastAppliedYaw)) > 2.5F
                || Math.abs(current.getPitch() - state.lastAppliedPitch) > 2.5F) {
            state.rawYaw = current.getYaw();
            state.rawPitch = current.getPitch();
            state.lastAppliedYaw = current.getYaw();
            state.lastAppliedPitch = current.getPitch();
            state.velYaw = 0.0F;
            state.velPitch = 0.0F;
            state.initialized = true;
        }

        Angle desired = MathAngle.calculateAngle(target);
        float goalYaw = desired.getYaw();
        float goalPitch = desired.getPitch();

        if (profile == Profile.FUNTIME && hint != AimHint.PRECISION) {
            double age = mc.player.age + dt * 20.0;
            float waveScale = hint == AimHint.HOLD ? 0.0F : 0.25F;
            goalYaw += (float) ((Math.sin(age * 0.40) * 1.9 + Math.sin(age * 0.95 + 1.40) * 1.1) * waveScale);
            goalPitch += (float) ((Math.cos(age * 0.50 + 0.70) * 0.35 + Math.cos(age * 0.78 + 3.10) * 0.85) * waveScale);
        }

        Angle delta = MathAngle.calculateDelta(new Angle(state.rawYaw, state.rawPitch), new Angle(goalYaw, MathHelper.clamp(goalPitch, -89.5F, 89.5F)));
        float speedScale = hint == AimHint.PRECISION ? 1.15F : 0.85F;
        float rate = 22.0F * profile.smoothFactor * speedScale;
        float alpha = 1.0F - (float) Math.exp(-rate * dt);

        float maxYaw = profile.maxYawStep * (dt * 20.0F);
        float maxPitch = profile.maxPitchStep * (dt * 20.0F);
        float desiredYawStep = MathHelper.clamp(delta.getYaw() * alpha, -maxYaw, maxYaw);
        float desiredPitchStep = MathHelper.clamp(delta.getPitch() * alpha, -maxPitch, maxPitch);

        float blend = MathHelper.clamp(1.0F - (float) Math.exp(-18.0F * dt), 0.25F, 0.95F);
        state.velYaw = state.velYaw * (1.0F - blend) + desiredYawStep * blend;
        state.velPitch = state.velPitch * (1.0F - blend) + desiredPitchStep * blend;

        float stepYaw = MathHelper.clamp(state.velYaw, -Math.abs(delta.getYaw()), Math.abs(delta.getYaw()));
        float stepPitch = MathHelper.clamp(state.velPitch, -Math.abs(delta.getPitch()), Math.abs(delta.getPitch()));
        if (stepYaw * delta.getYaw() < 0.0F) stepYaw = 0.0F;
        if (stepPitch * delta.getPitch() < 0.0F) stepPitch = 0.0F;

        state.rawYaw += stepYaw;
        state.rawPitch = MathHelper.clamp(state.rawPitch + stepPitch, -89.5F, 89.5F);

        float nextYaw = state.rawYaw;
        float nextPitch = state.rawPitch;
        if (profile.smoothRotate) {
            float gcd = MathAngle.liveGcd();
            nextYaw = MathAngle.snapYaw(state.lastAppliedYaw, nextYaw, gcd);
            nextPitch = MathAngle.snapPitch(state.lastAppliedPitch, nextPitch, gcd);
        }

        mc.player.setYaw(nextYaw);
        mc.player.setPitch(nextPitch);
        state.lastAppliedYaw = nextYaw;
        state.lastAppliedPitch = nextPitch;
    }

    public static boolean isMovementCleanForInv() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return false;
        Vec3d vel = mc.player.getVelocity();
        if (vel.x * vel.x + vel.z * vel.z >= 0.0015) return false;
        return CombatLock.isMovementCleanForInv();
    }

    public static boolean canSprintToward(Vec3d moveDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || moveDelta == null) return false;
        double horizSq = moveDelta.x * moveDelta.x + moveDelta.z * moveDelta.z;
        if (horizSq < 1.0E-4) return false;
        float refYaw = AngleConnection.INSTANCE.getCurrentAngle() != null && AngleConnection.INSTANCE.isLastMoveCorrection()
                ? AngleConnection.INSTANCE.correctedMoveYaw()
                : mc.player.getYaw();
        double degrees = Math.abs(MathHelper.wrapDegrees(MoveUtil.getDegreesRelativeToView(moveDelta, refYaw)));
        return degrees < 42.0;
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

    public static Vec3d getWalkLookPoint(BotMovementController movement, BlockPos fallback) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return null;
        BlockPos wp = movement != null ? movement.getCurrentWaypoint() : null;
        if (wp == null) wp = fallback;
        if (wp == null) return null;
        return new Vec3d(wp.getX() + 0.5, mc.player.getY() + 1.25, wp.getZ() + 0.5);
    }

    public static void applyMovementOrWalk(BotMovementController movement, BlockPos targetPos, Profile profile, InputEvent event) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || targetPos == null) return;
        if (movement != null && movement.isActive() && !movement.getPath().isEmpty()) {
            PlayerInput in = movement.applyInput(event.getInput());
            double distSq = mc.player.getEntityPos().squaredDistanceTo(Vec3d.ofCenter(targetPos));
            boolean sprint = in.sprint() && (profile.allowSprintNear || distSq >= 25.0);
            if (sprint) {
                BlockPos wp = movement.getCurrentWaypoint();
                if (wp != null) {
                    sprint = canSprintToward(Vec3d.ofCenter(wp).subtract(mc.player.getEntityPos()));
                }
            }
            if (sprint != in.sprint()) {
                in = new PlayerInput(in.forward(), in.backward(), in.left(), in.right(), in.jump(), in.sneak(), sprint);
            }
            event.setInput(in);
            return;
        }
        Vec3d diff = Vec3d.ofCenter(targetPos).subtract(mc.player.getEntityPos());
        double horizSq = diff.x * diff.x + diff.z * diff.z;
        if (horizSq < 0.35) return;
        double degrees = MathHelper.wrapDegrees(MoveUtil.getDegreesRelativeToView(diff, mc.player.getYaw()));
        boolean jump = mc.player.horizontalCollision && mc.player.isOnGround();
        boolean sprint = mc.player.isOnGround()
                && Math.abs(degrees) < 40.0
                && horizSq > (profile.allowSprintNear ? 4.0 : 25.0)
                && canSprintToward(diff);
        PlayerInput base = new PlayerInput(false, false, false, false, jump, false, sprint);
        event.setInput(MoveUtil.getDirectionalInputForDegrees(base, degrees, 18.0F));
    }
}
