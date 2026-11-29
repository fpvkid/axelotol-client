package axelotol.modules.module.script;

import axelotol.util.ui.Spring;

public final class ScriptSpring {
    private final Spring spring;
    private long last = System.nanoTime();

    public ScriptSpring(double initial, double stiffness) {
        this.spring = new Spring((float) initial, (float) Math.max(0.5, stiffness));
    }

    public double get() {
        long now = System.nanoTime();
        float delta = (float) Math.min(0.1, (now - last) / 1.0E9);
        last = now;
        return spring.update(delta);
    }

    public void to(double target) {
        spring.set((float) target);
    }

    public void toward(boolean on) {
        spring.toward(on);
    }

    public void snap(double value) {
        spring.snap((float) value);
        last = System.nanoTime();
    }

    public double target() {
        return spring.target();
    }

    public boolean idle() {
        return spring.idle();
    }

    public double pop() {
        return spring.pop();
    }
}
