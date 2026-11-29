package axelotol.modules.impl.combat.backtrack;

import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.util.ColorUtil;
import axelotol.util.IMinecraft;
import axelotol.util.math.Projection;
import axelotol.util.render.Render2D;
import axelotol.util.render.Render3D;
import axelotol.util.render.font.Fonts;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

public final class BacktrackVisual implements IMinecraft {
    private Box box;
    private Vec3d real;
    private Vec3d shown;
    private long frame, started, released, remaining, duration;
    private float opacity;
    private boolean held;

    public void hold(Box bounds, Vec3d received, long left, long total) {
        if (!held) {
            started = System.nanoTime();
            duration = Math.max(1, total);
            shown = received;
            opacity = 0f;
        }
        box = bounds;
        real = received;
        remaining = left;
        held = true;
        released = 0;
    }

    public void release() {
        if (!held) return;
        held = false;
        remaining = 0;
        released = System.nanoTime();
    }

    public void clear() {
        box = null;
        real = shown = null;
        opacity = 0f;
        held = false;
        frame = started = released = remaining = duration = 0;
    }

    public void render(int tint) {
        if (box == null || real == null || mc.world == null || mc.player == null) return;
        long now = System.nanoTime();
        float dt = frame == 0 ? 0.016f : MathHelper.clamp((now - frame) / 1_000_000_000f, 0f, 0.1f);
        frame = now;
        float goal = held ? MathHelper.clamp((now - started) / 110_000_000f, 0f, 1f)
                : MathHelper.clamp(1f - (now - released) / 220_000_000f, 0f, 1f);
        opacity = goal * (tint >>> 24) / 255f;
        if (opacity <= 0.001f) {
            if (!held) clear();
            return;
        }
        shown = shown.lerp(real, 1f - (float) Math.exp(-dt * 22f));
        Render3D.drawBox(box, alpha(tint, 0.2f), 1f, false, true, false);
        corners(box, alpha(tint, 0.95f));
        Vec3d origin = new Vec3d((box.minX + box.maxX) * 0.5, box.minY, (box.minZ + box.maxZ) * 0.5);
        if (origin.squaredDistanceTo(shown) > 0.01) {
            Box received = box.offset(shown.subtract(origin));
            Render3D.drawBox(received, alpha(0xFFFFFFFF, 0.3f), 1f, true, false, false);
            Render3D.drawLineGradient(origin.add(0, 0.025, 0), shown.add(0, 0.025, 0),
                    alpha(tint, 0.5f), alpha(0xFFFFFFFF, 0.15f), 1f, false);
        }
        double radius = Math.max(box.getLengthX(), box.getLengthZ()) * 0.78;
        float progress = MathHelper.clamp(remaining / (float) duration, 0f, 1f);
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI / 24, b = (i + 1) * Math.PI / 24;
            int color = alpha(tint, i / 48f < progress ? 0.8f : 0.12f);
            Render3D.drawLine(origin.x + Math.cos(a) * radius, origin.y + 0.012, origin.z + Math.sin(a) * radius,
                    origin.x + Math.cos(b) * radius, origin.y + 0.012, origin.z + Math.sin(b) * radius,
                    color, color, 1.3f, false);
        }
    }

    public void label(int tint) {
        if (box == null || opacity < 0.01f || mc.world == null || mc.player == null) return;
        Vec3d point = new Vec3d((box.minX + box.maxX) * 0.5, box.minY - 0.15, (box.minZ + box.maxZ) * 0.5);
        if (!Projection.isInFrontOfCamera(point)) return;
        Vec3d screen = Projection.worldSpaceToScreenSpace(point);
        if (screen.z < 0 || screen.z > 1 || screen.x < 0 || screen.x > Render2D.getFixedScaledWidth()
                || screen.y < 0 || screen.y > Render2D.getFixedScaledHeight()) return;
        double gap = point.add(0, 0.15, 0).distanceTo(real);
        String text = ((remaining + 9) / 10 * 10) + " мс  /  " + Math.round(gap * 10) / 10.0 + " м";
        float w = Fonts.CODE.getWidth(text, 7f) + 12f;
        float x = (float) screen.x - w * 0.5f, y = (float) screen.y;
        int a = Math.round(opacity * 255);
        Ui.fill(x, y, w, 17f, 6f, UiTheme.bg(Math.round(a * 0.94f)));
        Ui.hairline(x, y, w, 17f, 6f, UiTheme.lineSoft(a));
        Fonts.CODE.draw(text, x + 6f, y + 4.5f, 7f, UiTheme.text(a));
        float fill = (w - 12f) * MathHelper.clamp(remaining / (float) duration, 0f, 1f);
        Ui.fill(x + 6f, y + 14f, w - 12f, 1f, 0.5f, UiTheme.lineSoft(a));
        Ui.fill(x + 6f, y + 14f, fill, 1f, 0.5f, alpha(tint, 0.85f));
    }

    private int alpha(int color, float scale) {
        return ColorUtil.applyAlpha(color, Math.round(255 * opacity * scale));
    }

    private void corners(Box bounds, int color) {
        double edge = Math.min(bounds.getLengthX(), bounds.getLengthZ()) * 0.28;
        for (int i = 0; i < 8; i++) {
            double x = (i & 1) == 0 ? bounds.minX : bounds.maxX;
            double y = (i & 2) == 0 ? bounds.minY : bounds.maxY;
            double z = (i & 4) == 0 ? bounds.minZ : bounds.maxZ;
            double sx = (i & 1) == 0 ? edge : -edge;
            double sy = (i & 2) == 0 ? edge : -edge;
            double sz = (i & 4) == 0 ? edge : -edge;
            Render3D.drawLine(x, y, z, x + sx, y, z, color, color, 1.6f, false);
            Render3D.drawLine(x, y, z, x, y + sy, z, color, color, 1.6f, false);
            Render3D.drawLine(x, y, z, x, y, z + sz, color, color, 1.6f, false);
        }
    }
}
