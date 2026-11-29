package axelotol.modules.impl.combat.kkkshkea.attack;

final class RecritGate {
    static final int RECRIT_GRACE_TICKS = 7;
    static final int KNOCKBACK_CRIT_WAIT_TICKS = 5;
    static final float NEURO_AIR_CRIT_MAX_FLOOR = 0.93f;
    static final int MAX_CRIT_RESTORE_DELAY_TICKS = 2;

    private RecritGate() {
    }

    static boolean resolveJumpPressed(boolean screenClosed, boolean liveJumpKeyPressed, boolean inputJump) {
        if (inputJump) return true;
        return screenClosed && liveJumpKeyPressed;
    }

    static int updateGraceTicks(boolean onGround, boolean naturalCritEnv, int currentGraceTicks, int airborneTicks) {
        if (!naturalCritEnv) return 0;
        if (!onGround) {
            return airborneTicks >= 2 ? RECRIT_GRACE_TICKS : Math.max(0, currentGraceTicks);
        }
        return currentGraceTicks > 0 ? currentGraceTicks - 1 : 0;
    }

    static boolean isJumpCritIntended(boolean onGround, boolean jumpPressed, int recritGraceTicks,
                                        boolean externalCritActive, boolean cannotCrit) {
        if (externalCritActive) return true;
        if (cannotCrit) return false;
        if (!onGround) return true;
        return jumpPressed || recritGraceTicks > 0;
    }

    static boolean canKnockbackCounterHit(boolean airborne, boolean jumpPressed, boolean hurtRecently,
                                          boolean smartCrits, boolean critNow,
                                          boolean canRecoverFall, int ticksUntilCrit) {
        if (!airborne || jumpPressed || !hurtRecently || !smartCrits || critNow) {
            return false;
        }
        if (canRecoverFall && ticksUntilCrit >= 0 && ticksUntilCrit <= KNOCKBACK_CRIT_WAIT_TICKS) {
            return false;
        }
        return true;
    }

    static boolean canCritStarveBypass(boolean onlyCrits, boolean cannotCrit, boolean maceOrShieldActive,
                                       boolean jumpCritIntended, boolean critReachable, boolean onGround,
                                       boolean smartCrits, boolean risingPhase, boolean chargeReady,
                                       long elapsedMs, float fullCooldownMs, long extraStarveMs) {
        if (!onlyCrits || cannotCrit || maceOrShieldActive || jumpCritIntended || critReachable) {
            return false;
        }
        if (onGround && !smartCrits) {
            return false;
        }
        if (!onGround && risingPhase) {
            return false;
        }
        return chargeReady && elapsedMs >= fullCooldownMs + extraStarveMs;
    }

    static boolean canStallStarveBypass(boolean onlyCrits, boolean cannotCrit, boolean maceOrShieldActive,
                                        boolean smartCrits, boolean risingPhase, boolean onGround,
                                        boolean chargeReady, long elapsedMs, float fullCooldownMs) {
        if (!onlyCrits || cannotCrit || maceOrShieldActive || !smartCrits || !chargeReady) {
            return false;
        }
        long stallFloorMs = Math.max(1250L, Math.round(fullCooldownMs * 2.0f));
        if (onGround || !risingPhase) {
            return elapsedMs >= stallFloorMs;
        }
        long airFloorMs = Math.max(1650L, Math.round(fullCooldownMs * 2.6f));
        return elapsedMs >= airFloorMs;
    }

    static boolean isLowDamageHurtSpike(int hurtTime, int prevHurtTime, float totalHp, float prevTotalHp,
                                        boolean sameTargetRecentlyHit) {
        if (hurtTime < 6 || hurtTime <= prevHurtTime + 1) {
            return false;
        }
        return !sameTargetRecentlyHit && (prevTotalHp - totalHp) < 2.2f;
    }

    static boolean shouldAllowThroughHurtLock(int hurtTime, int hurtLockTicks, boolean lowDamageHurt,
                                              float attackProgress, boolean urgent, boolean leaving,
                                              boolean comboOrDebuffed, boolean landingCrit) {
        if (hurtTime <= hurtLockTicks) {
            return true;
        }
        if (lowDamageHurt && attackProgress >= Pressing.CRIT_CHARGE_FLOOR) {
            return true;
        }
        return hurtTime <= 3
                && (leaving || urgent || comboOrDebuffed || landingCrit)
                && attackProgress >= 0.88f;
    }

    static boolean allowSmartLandingBypass(boolean smartCrits, boolean onlyCrits, boolean landingNextTick,
                                           boolean serverSeesSprint, boolean targetLeaving) {
        return smartCrits && !onlyCrits && landingNextTick && serverSeesSprint && targetLeaving;
    }

    static boolean shouldDelayNeuroInterval(boolean neuroMode, boolean requiresFullCharge, boolean critNow,
                                            boolean landingNextTick, boolean targetLeaving, boolean targetEscaping,
                                            float cooldownTicks, float recordedTicks, int ticksSinceLastAttack) {
        if (!neuroMode || requiresFullCharge || critNow || landingNextTick || targetLeaving || targetEscaping) {
            return false;
        }
        if (ticksSinceLastAttack == Integer.MIN_VALUE || recordedTicks <= cooldownTicks) {
            return false;
        }
        return ticksSinceLastAttack < Math.round(recordedTicks);
    }

    static float resolveNeuroCritFloor(float currentRequired, float critFloor, boolean requiresFullCharge,
                                       boolean critNow, boolean landingNextTick, boolean targetLeaving) {
        if (requiresFullCharge || !critNow) {
            return currentRequired;
        }
        if (landingNextTick || targetLeaving) {
            return critFloor;
        }
        return Math.max(critFloor, Math.min(currentRequired, NEURO_AIR_CRIT_MAX_FLOOR));
    }

    static int clampCritRestoreDelay(int rawDelayTicks) {
        return Math.max(1, Math.min(MAX_CRIT_RESTORE_DELAY_TICKS, rawDelayTicks));
    }
}
