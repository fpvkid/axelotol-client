package axelotol.screens.clickgui.impl.preview;

import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

public abstract class TurnTable implements SettingPreview {
    private final float baseYaw;
    private final Spring yaw;
    private final Spring pitch = new Spring(0f, 24f);
    private float yawScale;
    private float pitchScale;
    private boolean dragging;
    private float rest;
    private long lastUpdate = System.nanoTime(), touched;

    protected TurnTable(float baseYaw) {
        this.baseYaw = rest = baseYaw;
        yaw = new Spring(baseYaw, 24f);
    }

    protected float yaw() {
        return yaw.get();
    }

    protected float pitch() {
        return pitch.get();
    }

    protected void update() {
        long now = System.nanoTime();
        float delta = Math.min(0.08f, (now - lastUpdate) / 1_000_000_000f);
        lastUpdate = now;
        if (Ui.motion()) {
            long idle = System.currentTimeMillis() - touched;
            if (!dragging && idle > 2200L) yaw.set(rest + (float) Math.sin((idle - 2200L) / 1600.0) * 16f);
            yaw.update(delta);
            pitch.update(delta);
        } else {
            yaw.snap(yaw.target());
            pitch.snap(pitch.target());
        }
    }

    @Override
    public boolean click(float mouseX, float mouseY, int button, float w, float h, GuiLayout g) {
        if (button == 1 || button == 0 && overReset(mouseX, mouseY, w, g)) {
            dragging = false;
            rest = baseYaw + Math.round((yaw.get() - baseYaw) / 360f) * 360f;
            yaw.set(rest);
            pitch.set(0f);
            touched = System.currentTimeMillis();
            return true;
        }
        if (button != 0) return false;
        dragging = true;
        touched = System.currentTimeMillis();
        yawScale = 360f / w;
        pitchScale = 50f / h;
        yaw.snap(yaw.get());
        pitch.snap(pitch.get());
        return true;
    }

    @Override
    public void drag(float deltaX, float deltaY) {
        if (!dragging) return;
        yaw.snap(yaw.get() + deltaX * yawScale);
        pitch.snap(Math.max(-25f, Math.min(25f, pitch.get() + deltaY * pitchScale)));
    }

    @Override
    public void release() {
        if (dragging) rest = yaw.get();
        dragging = false;
        touched = System.currentTimeMillis();
    }

    @Override
    public void controls(float x, float y, float w, float h, float mouseX, float mouseY, int alpha, GuiLayout g) {
        float size = g.scaled(13f);
        float bx = x + w - g.scaled(16f), by = y + g.scaled(3f);
        boolean reset = overReset(mouseX - x, mouseY - y, w, g);
        Ui.inset(bx, by, size, size, g.radiusControl, (int) (alpha * 0.88f));
        Ui.hover(bx, by, size, size, g.radiusControl, alpha, reset ? 1f : 0f);
        Icon.SYNC.drawInBox(bx, by, size, size, g.iconSm, reset ? UiTheme.text(alpha) : UiTheme.textFaint(alpha));
    }

    private boolean overReset(float mouseX, float mouseY, float w, GuiLayout g) {
        return mouseX >= w - g.scaled(16f) && mouseX <= w - g.scaled(3f)
                && mouseY >= g.scaled(3f) && mouseY <= g.scaled(16f);
    }
}
