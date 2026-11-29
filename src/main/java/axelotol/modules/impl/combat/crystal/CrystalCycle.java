package axelotol.modules.impl.combat.crystal;

public final class CrystalCycle {
    private int burst;
    private int until = -1;
    private int melee = Integer.MIN_VALUE;

    public void attacked() {
        burst++;
    }

    public boolean yield(int tick, boolean reachable, float cooldown, int lastMelee) {
        return this.yield(tick, reachable, cooldown, lastMelee, false);
    }

    public boolean yield(int tick, boolean reachable, float cooldown, int lastMelee, boolean finisherPressure) {
        return this.yield(tick, reachable, cooldown, lastMelee, finisherPressure, false);
    }

    public boolean yield(int tick, boolean reachable, float cooldown, int lastMelee, boolean finisherPressure, boolean popOverdrive) {
        if (lastMelee != melee) {
            clear();
            melee = lastMelee;
        }
        if (!reachable || popOverdrive) {
            until = -1;
            return false;
        }
        int limit = finisherPressure ? 5 : 3;
        if (burst < limit) return false;
        if (until < 0) until = tick + Math.clamp((int) Math.ceil(cooldown) + 3, 4, 24);
        if (tick < until) return true;
        burst = 0;
        until = -1;
        return false;
    }

    public void clear() {
        burst = 0;
        until = -1;
        melee = Integer.MIN_VALUE;
    }
}
