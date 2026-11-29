package axelotol.modules.impl.movement.noslow;

public final class ReallyWorldMode {
    private int slot = -1, time = -1, count;
    private boolean blocked, pending;

    public void update(int slot, int time, int count) {
        if (this.slot != slot || count < this.count) pending = false;
        else if (this.time >= 0 && time < this.time) pending = true;
        if (pending && time >= 6) blocked = true;
        this.slot = slot;
        this.time = time;
        this.count = count;
    }

    public boolean cancel(int time) {
        return !blocked && !pending && (time == 10 || time == 22);
    }

    public void setback() {
        blocked = true;
    }

    public void reset() {
        slot = time = -1;
        count = 0;
        blocked = false;
        pending = false;
    }
}
