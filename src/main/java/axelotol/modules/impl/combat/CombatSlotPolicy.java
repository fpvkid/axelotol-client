package axelotol.modules.impl.combat;

public final class CombatSlotPolicy {
    public static final int LEASE_IDLE_TICKS = 20;
    public static final int LEASE_EXPIRE_TICKS = 100;
    public static final int SPRINT_DROP_COOLDOWN_TICKS = 6;

    private CombatSlotPolicy() {}

    public static int scoreBridgeSlot(boolean empty, boolean sameLease, boolean selected,
                                      boolean critical, boolean secondaryTool) {
        if (sameLease) return 2000;
        if (empty) return selected ? 900 : 1200;
        int score = 400;
        if (secondaryTool) score -= 120;
        if (critical) score -= 900;
        if (selected) score -= 700;
        return score;
    }

    public static int scoreHotbarMatch(boolean serverHeld, boolean clientHeld, int count) {
        int score = Math.min(64, Math.max(0, count));
        if (serverHeld) score += 500;
        if (clientHeld) score += 250;
        return score;
    }

    public static boolean shouldReleaseLease(int idleTicks, boolean stackDepleted, boolean moduleActive) {
        if (!moduleActive) return true;
        if (stackDepleted) return true;
        return idleTicks >= LEASE_IDLE_TICKS;
    }

    public static boolean canDropSprintForInv(boolean hardAc, boolean usingItem, boolean screenOpen,
                                              boolean mining, int ticksSinceLastDrop) {
        if (hardAc || usingItem || screenOpen || mining) return false;
        return ticksSinceLastDrop >= SPRINT_DROP_COOLDOWN_TICKS;
    }
}
