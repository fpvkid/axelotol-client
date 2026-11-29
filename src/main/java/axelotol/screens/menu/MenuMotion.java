package axelotol.screens.menu;

import axelotol.util.ui.Ease;

public final class MenuMotion {
    private float age, out;
    private boolean closing, back;
    private Runnable next;

    public void open() {
        age = out = 0f;
        closing = back = false;
        next = null;
    }

    public void update(float dt, boolean motion) {
        if (!motion) {
            age = 1f;
            if (closing) out = 1f;
        } else if (closing) out = Math.min(1f, out + Math.max(0f, dt) / 0.18f);
        else age = Math.min(1f, age + Math.max(0f, dt));
    }

    public void leave(Runnable action, boolean back) {
        if (closing) return;
        next = action;
        this.back = back;
        closing = true;
        out = 0f;
    }

    public void finish() {
        if (!closing || out < 1f || next == null) return;
        Runnable action = next;
        next = null;
        action.run();
    }

    public boolean closing() {
        return closing;
    }

    public boolean ready() {
        return !closing && age >= 0.12f;
    }

    public float part(float delay) {
        return Ease.outCubic((age - delay) / 0.34f) * (1f - Ease.smoothStep(out));
    }

    public int alpha(float delay) {
        return Math.round(255f * part(delay));
    }

    public float scale() {
        return 0.97f + 0.03f * Ease.outCubic(age / 0.4f) - 0.015f * Ease.smoothStep(out);
    }

    public float shift() {
        return 16f * (1f - Ease.outCubic(age / 0.4f)) + (back ? 10f : -7f) * Ease.smoothStep(out);
    }

    public float x(float value, float center) {
        return center + (value - center) / scale();
    }

    public float y(float value, float center, float unit) {
        return center + (value - center - shift() * unit) / scale();
    }
}
