package axelotol.modules.impl.combat.kkkshkea.attack;

import net.minecraft.entity.effect.StatusEffects;
import axelotol.events.api.types.EventListener;
import axelotol.events.impl.InputEvent;
import axelotol.util.IMinecraft;

import java.util.concurrent.ThreadLocalRandom;

final class SprintResetController implements IMinecraft {

    enum Mode {
        LEGIT,
        FUNTIME,
        PACKET;

        static Mode fromSetting(String value) {
            if ("Пакетный".equals(value)) return PACKET;
            if ("Funtime".equals(value)) return FUNTIME;
            return LEGIT;
        }
    }

    private enum Phase {
        IDLE,
        PREPARING,
        ARMED,
        RECOVERING,
        COOLDOWN
    }

    record Snapshot(boolean resetApplied, boolean restoreIntent, boolean critReset) {
        static final Snapshot NONE = new Snapshot(false, false, false);
    }

    private static final int STUCK_LIMIT = 7;
    private static final int HARD_STUCK_LIMIT = 20;
    private static final int MIN_RESET_INTERVAL_LEGIT = 2;
    private static final int MIN_RESET_INTERVAL_FUNTIME = 2;
    private static final int MIN_RESET_INTERVAL_PACKET = 1;

    private Phase phase = Phase.IDLE;
    private int phaseTicks;
    private boolean restoreIntent;
    private boolean forwardTapPending;
    private int prepDuration = 1;
    private float forwardTapChance = 1.0f;
    private float skipChance = 0.06f;
    private int profileSeedCounter;
    private boolean latchedForwardIntent;
    private int stuckTicks;
    private int lastResetTick = -100;
    private int lastPreparedTick = -100;
    private int attackCycleTicks = 12;
    private Mode activeMode = Mode.LEGIT;
    private int rhythmPersona;
    private int personaTicks;
    private int desyncWaitTicks;

    void reset() {
        phase = Phase.IDLE;
        phaseTicks = 0;
        restoreIntent = false;
        forwardTapPending = false;
        prepDuration = 1;
        forwardTapChance = 1.0f;
        skipChance = 0.06f;
        profileSeedCounter = 0;
        latchedForwardIntent = false;
        stuckTicks = 0;
        lastResetTick = -100;
        lastPreparedTick = -100;
        desyncWaitTicks = 0;
    }

    void cancelAndRestore() {
        boolean pendingRestore = restoreIntent || latchedForwardIntent;
        if (phase == Phase.IDLE || !pendingRestore || mc.player == null || mc.world == null) {
            reset();
            return;
        }
        restoreNow();
    }

    void tick() {
        tick(false, false);
    }

    void tick(boolean holdSprintSuppressed, boolean groundJumpStarting) {
        if (mc.player == null || mc.world == null || !canManipulateSprint()) {
            reset();
            return;
        }
        int age = mc.player.age;
        if (mc.player.isSprinting() != EventListener.serverSprint) {
            if (++desyncWaitTicks >= 2 && phase == Phase.IDLE) {
                EventListener.serverSprint = mc.player.isSprinting();
                desyncWaitTicks = 0;
            }
        } else {
            desyncWaitTicks = 0;
        }
        if (phase == Phase.COOLDOWN) {
            restorePendingIntent();
            if (--phaseTicks <= 0) phase = Phase.IDLE;
            return;
        }
        if (phase == Phase.PREPARING || phase == Phase.ARMED) {
            int stuckCap = holdSprintSuppressed ? HARD_STUCK_LIMIT : STUCK_LIMIT;
            if (++stuckTicks > stuckCap) {
                stuckTicks = 0;
                beginRecovery(0);
                return;
            }
        } else {
            stuckTicks = 0;
        }

        switch (phase) {
            case PREPARING -> {
                latchIntent();
                if (age == lastPreparedTick) return;
                if (!EventListener.serverSprint && !mc.player.isSprinting() && !forwardTapPending) {
                    phase = Phase.ARMED;
                    phaseTicks = Math.max(4, prepDuration + 2);
                } else if (--phaseTicks <= 0 && !forwardTapPending) {
                    phase = Phase.ARMED;
                    phaseTicks = Math.max(4, prepDuration + 2);
                }
            }
            case ARMED -> {
                if (holdSprintSuppressed) {
                    phaseTicks = Math.max(phaseTicks, 2);
                } else if (--phaseTicks <= 0) {
                    beginRecovery(1);
                }
            }
            case RECOVERING -> {
                if (age <= lastResetTick) return;
                if (holdSprintSuppressed) {
                    phase = Phase.ARMED;
                    phaseTicks = 2;
                    return;
                }
                if ((groundJumpStarting && isForwardHeld()) || --phaseTicks <= 0) {
                    restoreNow();
                }
            }
            case IDLE -> restorePendingIntent();
        }
    }

    private void restorePendingIntent() {
        if (!restoreIntent && !latchedForwardIntent) return;
        if (mc.player == null || !isForwardHeld() || mc.player.getHungerManager().getFoodLevel() <= 6 || !canManipulateSprint()) return;
        if (!mc.player.isSprinting()) mc.player.setSprinting(true);
        restoreIntent = false;
        latchedForwardIntent = false;
    }

    boolean shouldDeferAttack(Mode mode, boolean resetRequired, boolean urgent, boolean forwardTap) {
        activeMode = effectiveMode(mode);
        if (!canManipulateSprint()) {
            reset();
            return false;
        }
        SprintGate.Action action = SprintGate.decide(mc.player.isSprinting(), EventListener.serverSprint, resetRequired);
        if (action == SprintGate.Action.STOP) {
            requestPreparation(activeMode, forwardTap && !urgent);
            stopSprint();
        } else if (action == SprintGate.Action.WAIT && !resetRequired && (urgent || desyncWaitTicks >= 1)) {
            EventListener.serverSprint = mc.player.isSprinting();
            desyncWaitTicks = 0;
            return false;
        }
        return action != SprintGate.Action.READY;
    }

    void applyInput(InputEvent event, Mode mode, boolean shouldPrepare, boolean allowForwardTap) {
        activeMode = effectiveMode(mode);
        if (event == null || event.getInput() == null || mc.player == null) return;
        if (!canManipulateSprint()) {
            reset();
            return;
        }
        if (shouldPrepare) {
            prearm(activeMode, allowForwardTap, true);
            if (phase == Phase.ARMED) phaseTicks = Math.max(phaseTicks, 3);
        }
        if (!blocksSprint() && !shouldPrepare) return;

        event.setSprinting(false);
        stopSprint();

        if (forwardTapPending && activeMode != Mode.PACKET
                && (phase == Phase.PREPARING || phase == Phase.RECOVERING)) {
            if (event.getInput().forward() && !event.getInput().backward()) {
                event.setDirectional(false, false, event.getInput().left(), event.getInput().right(),
                        event.getInput().sneak(), false, event.getInput().jump());
            }
            forwardTapPending = false;
            if (phase == Phase.PREPARING) {
                phase = Phase.ARMED;
                phaseTicks = Math.max(phaseTicks, 3);
            }
        } else if (activeMode == Mode.PACKET) {
            forwardTapPending = false;
        }
    }

    private void stopSprint() {
        if (mc.player != null && mc.player.isSprinting()) {
            mc.player.setSprinting(false);
        }
    }

    Snapshot beforeAttack(Mode mode, boolean resetRequired, boolean urgent, boolean critRequired) {
        activeMode = effectiveMode(mode);
        if (!resetRequired || mc.player == null || !canManipulateSprint()) {
            reset();
            return Snapshot.NONE;
        }
        boolean inFlight = phase == Phase.PREPARING || phase == Phase.ARMED;
        boolean wasActive = isSprintActive();
        boolean shouldRestore = restoreIntent || latchedForwardIntent || wasActive || isForwardHeld();
        if (!wasActive) {
            if (inFlight) {
                if (shouldRestore) latchedForwardIntent = true;
                restoreIntent = shouldRestore;
                return new Snapshot(true, shouldRestore, critRequired);
            }
            return Snapshot.NONE;
        }
        int currentTick = mc.player.age;
        if (!critRequired && !inFlight && currentTick - lastResetTick < getMinResetInterval(activeMode)) {
            return Snapshot.NONE;
        }
        if (shouldRestore) latchedForwardIntent = true;
        if (!critRequired && !urgent && ThreadLocalRandom.current().nextFloat() < skipChance) {
            phase = Phase.IDLE;
            phaseTicks = 0;
            restoreIntent = shouldRestore;
            return Snapshot.NONE;
        }
        if (urgent && !critRequired) {
            phase = Phase.IDLE;
            phaseTicks = 0;
            restoreIntent = shouldRestore;
            return Snapshot.NONE;
        }
        return forceCritReset(critRequired);
    }

    private Snapshot forceCritReset(boolean critRequired) {
        if (mc.player == null || !canManipulateSprint()) {
            reset();
            return Snapshot.NONE;
        }
        int currentTick = mc.player.age;
        boolean wasActive = isSprintActive();
        if (!wasActive && phase != Phase.PREPARING && phase != Phase.ARMED) {
            return Snapshot.NONE;
        }
        boolean shouldRestore = restoreIntent || latchedForwardIntent || wasActive || isForwardHeld();
        if (shouldRestore) latchedForwardIntent = true;
        restoreIntent = shouldRestore;
        stopSprint();
        phase = Phase.RECOVERING;
        phaseTicks = restoreDelay(critRequired);
        forwardTapPending = false;
        lastResetTick = currentTick;
        return new Snapshot(true, shouldRestore, critRequired);
    }

    void afterAttack(Snapshot snapshot) {
        if (snapshot == null || !snapshot.resetApplied()) return;
        restoreIntent = snapshot.restoreIntent() || latchedForwardIntent;
        if (mc.player != null) lastResetTick = mc.player.age;
        beginRecovery(restoreDelay(snapshot.critReset()));
    }

    void afterComboHit(Mode mode, boolean allowForwardTap) {
        activeMode = effectiveMode(mode);
        if (mc.player == null || !canManipulateSprint()) return;
        if (!mc.player.isOnGround() || (mc.options != null && mc.options.jumpKey.isPressed())) return;
        boolean hadForward = isForwardHeld() || isSprintActive();
        if (!hadForward) return;
        refreshProfile(activeMode);
        restoreIntent = true;
        latchedForwardIntent = true;
        forwardTapPending = allowForwardTap && activeMode != Mode.PACKET;
        stopSprint();
        phase = Phase.RECOVERING;
        phaseTicks = restoreDelay(false);
        lastResetTick = mc.player.age;
        lastPreparedTick = mc.player.age;
    }

    boolean blocksSprint() {
        if (!canManipulateSprint()) return false;
        return phase == Phase.PREPARING || phase == Phase.ARMED || phase == Phase.RECOVERING;
    }

    boolean isInFlight() {
        return phase == Phase.PREPARING || phase == Phase.ARMED;
    }

    void prearm(Mode mode, boolean forwardTap, boolean force) {
        activeMode = effectiveMode(mode);
        if (mc.player == null || !canManipulateSprint()) return;
        if (phase == Phase.ARMED) {
            phaseTicks = Math.max(phaseTicks, 3);
            return;
        }
        if (phase == Phase.PREPARING) {
            phaseTicks = Math.max(phaseTicks, 2);
            if (force) stopSprint();
            return;
        }
        if (!force && phase != Phase.IDLE && phase != Phase.COOLDOWN) return;
        if (!isSprintActive()) {
            if (force && phase == Phase.RECOVERING) {
                phase = Phase.ARMED;
                phaseTicks = 3;
                forwardTapPending = false;
            }
            return;
        }
        if (!force && mc.player.age - lastResetTick < getMinResetInterval(activeMode)) return;
        requestPreparation(activeMode, forwardTap);
        if (force) stopSprint();
    }

    private void requestPreparation(Mode mode, boolean forwardTap) {
        if (mc.player == null) return;
        refreshProfile(mode);
        restoreIntent |= isSprintActive() || hasForwardSprintIntent();
        latchIntent();
        boolean useForwardTap = mode != Mode.PACKET && forwardTap;
        if (useForwardTap && mode == Mode.FUNTIME) {
            useForwardTap = ThreadLocalRandom.current().nextFloat() < forwardTapChance;
        }
        if (phase == Phase.IDLE || phase == Phase.RECOVERING || phase == Phase.COOLDOWN) {
            phase = Phase.PREPARING;
            forwardTapPending = useForwardTap;
        } else if (phase == Phase.PREPARING) {
            forwardTapPending |= useForwardTap;
        }
        lastPreparedTick = mc.player.age;
        phaseTicks = Math.max(phaseTicks, prepDuration + 1);
    }

    private void refreshProfile(Mode mode) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        if (mode == Mode.PACKET) {
            prepDuration = 1;
            forwardTapChance = 0.0f;
            skipChance = 0.0f;
            return;
        }
        prepDuration = r.nextFloat() < 0.28f ? 2 : 1;
        int reseedAfter = mode == Mode.FUNTIME ? 3 : 5;
        if (++profileSeedCounter < reseedAfter && phase != Phase.IDLE && phase != Phase.COOLDOWN) return;
        profileSeedCounter = 0;
        if (mode == Mode.FUNTIME) {
            refreshFuntimeProfile(r);
        } else {
            forwardTapChance = 0.82f + r.nextFloat() * 0.16f;
            skipChance = 0.04f + r.nextFloat() * 0.06f;
        }
    }

    private void refreshFuntimeProfile(ThreadLocalRandom r) {
        if (personaTicks-- <= 0) {
            rhythmPersona = r.nextInt(3);
            personaTicks = 20 + r.nextInt(24);
        }
        prepDuration = r.nextFloat() < 0.25f ? 2 : 1;
        forwardTapChance = clamp01(0.68f + r.nextFloat() * 0.28f + (rhythmPersona == 0 ? 0.05f : -0.03f));
        skipChance = clamp01(0.05f + r.nextFloat() * 0.09f + (rhythmPersona == 1 ? 0.04f : 0f));
    }

    private static int jitterStep(ThreadLocalRandom r, int base, int min, int max, float chance) {
        float roll = r.nextFloat();
        int delta = 0;
        if (roll < chance * 0.55f) delta = 1;
        else if (roll < chance) delta = -1;
        return Math.max(min, Math.min(max, base + delta));
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private int getMinResetInterval(Mode mode) {
        return 1;
    }

    void setAttackCycleTicks(int ticks) {
        attackCycleTicks = Math.max(2, Math.min(40, ticks));
    }

    private int restoreDelay(boolean forCrit) {
        return 1;
    }

    private static Mode effectiveMode(Mode mode) {
        return mode;
    }

    private void beginRecovery(int delayTicks) {
        phase = Phase.RECOVERING;
        phaseTicks = Math.max(1, delayTicks);
        forwardTapPending = false;
    }

    private void restoreNow() {
        boolean shouldRestore = restoreIntent || latchedForwardIntent;
        if (!shouldRestore || mc.player == null || !canManipulateSprint()) {
            enterCooldown();
            return;
        }
        if (mc.player.isSprinting() || EventListener.serverSprint) {
            enterCooldown();
            return;
        }
        if (!isForwardHeld()) {
            enterCooldown();
            restoreIntent = true;
            latchedForwardIntent = true;
            return;
        }
        if (mc.player.getHungerManager().getFoodLevel() <= 6) {
            enterCooldown();
            return;
        }
        mc.player.setSprinting(true);
        enterCooldown();
    }

    private void enterCooldown() {
        phase = Phase.COOLDOWN;
        phaseTicks = getMinResetInterval(activeMode);
        restoreIntent = false;
        latchedForwardIntent = false;
    }

    boolean isSprintActive() {
        return mc.player != null
                && (EventListener.lastInputSprint || EventListener.serverSprint || mc.player.isSprinting());
    }

    boolean serverSeesSprint() {
        return mc.player != null && (EventListener.serverSprint || mc.player.isSprinting());
    }

    private boolean hasForwardSprintIntent() {
        if (mc.player == null || mc.player.input == null || mc.player.input.playerInput == null) return false;
        return mc.player.input.playerInput.forward()
                && !mc.player.input.playerInput.backward()
                && (mc.player.input.playerInput.sprint() || mc.player.isSprinting());
    }

    private boolean isForwardHeld() {
        if (mc.player == null || mc.player.input == null || mc.player.input.playerInput == null) return false;
        return mc.player.input.playerInput.forward() && !mc.player.input.playerInput.backward();
    }

    private void latchIntent() {
        if (isSprintActive() || hasForwardSprintIntent()) {
            latchedForwardIntent = true;
        }
    }

    private boolean canManipulateSprint() {
        return mc.player != null
                && !mc.player.hasStatusEffect(StatusEffects.BLINDNESS)
                && !mc.player.isTouchingWater()
                && !mc.player.isSubmergedInWater()
                && !mc.player.isSwimming()
                && !mc.player.isInLava()
                && !mc.player.isGliding()
                && !mc.player.hasVehicle()
                && !mc.player.getAbilities().flying;
    }

    String debugState() {
        boolean cSpr = mc.player != null && mc.player.isSprinting();
        return "mode=" + activeMode.name() + " ph=" + phase.name() + "(" + phaseTicks + ")"
                + " stuck=" + stuckTicks + " blk=" + blocksSprint()
                + " rst=" + restoreIntent + " latch=" + latchedForwardIntent
                + " ftap=" + forwardTapPending + " desync=" + desyncWaitTicks
                + " cSpr=" + cSpr + " sSpr=" + EventListener.serverSprint
                + " inSpr=" + EventListener.lastInputSprint;
    }
}
