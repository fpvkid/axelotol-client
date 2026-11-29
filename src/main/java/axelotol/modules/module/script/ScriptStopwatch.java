package axelotol.modules.module.script;

public final class ScriptStopwatch {
    private long mark = System.currentTimeMillis();

    public void reset() {
        mark = System.currentTimeMillis();
    }

    public long elapsed() {
        return System.currentTimeMillis() - mark;
    }

    public double seconds() {
        return elapsed() / 1000.0;
    }

    public boolean passed(double millis) {
        return elapsed() >= millis;
    }

    public boolean cycle(double millis) {
        if (elapsed() < millis) return false;
        reset();
        return true;
    }
}
