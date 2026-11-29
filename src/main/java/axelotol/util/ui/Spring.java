package axelotol.util.ui;

public final class Spring {

    private static final float MAX_STEP = 0.04f;

    private final float stiffness;
    private float current;
    private float target;
    private float velocity;

    public Spring(float initial, float stiffness) {
        this.current = initial;
        this.target = initial;
        this.stiffness = Math.max(1f, stiffness);
    }

    public Spring set(float target) {
        this.target = target;
        return this;
    }

    public Spring snap(float value) {
        this.current = value;
        this.target = value;
        this.velocity = 0f;
        return this;
    }

    public Spring toward(boolean on) {
        this.target = on ? 1f : 0f;
        return this;
    }

    public float get() {
        return current;
    }

    public float target() {
        return target;
    }

    public boolean idle() {
        return current == target && velocity == 0f;
    }

    public float update(float delta) {
        if (current == target && velocity == 0f) return current;

        float remaining = Math.max(0f, Math.min(0.2f, delta));
        while (remaining > 0f) {
            float step = Math.min(MAX_STEP, remaining);
            remaining -= step;
            integrate(step);
        }
        return current;
    }

    private void integrate(float dt) {
        float offset = current - target;
        float decay = (float) Math.exp(-stiffness * dt);
        float temp = (velocity + stiffness * offset) * dt;
        velocity = (velocity - stiffness * temp) * decay;
        current = target + (offset + temp) * decay;
        if (Math.abs(target - current) < 0.0015f && Math.abs(velocity) < 0.01f) {
            current = target;
            velocity = 0f;
        }
    }

    public float pop() {
        snap(1f);
        set(0f);
        return current;
    }
}
