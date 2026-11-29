package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import axelotol.util.render.Render3D;
import org.mozilla.javascript.NativeArray;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.Wrapper;

import java.util.List;

public final class ScriptRender3dApi {
    private static int rgb(double value) {
        return Double.isNaN(value) ? 0xFFFFFFFF : (int) (((long) value) & 0xFFFFFFFFL);
    }

    public void box(double x, double y, double z, double w, double h, double d, double color, double lineWidth, boolean fill) {
        Render3D.drawBox(x, y, z, w, h, d, rgb(color), (float) lineWidth, true, fill);
    }

    public void block(double x, double y, double z, double color, boolean fill) {
        Render3D.drawBox(Math.floor(x), Math.floor(y), Math.floor(z), 1, 1, 1, rgb(color), 1.4f, true, fill);
    }

    public void entity(Entity entity, double color, double lineWidth, boolean fill) {
        if (entity != null) Render3D.drawEntityESP(entity, rgb(color), (float) lineWidth, true, fill);
    }

    public void line(double x1, double y1, double z1, double x2, double y2, double z2, double color, double width) {
        Render3D.drawLine(x1, y1, z1, x2, y2, z2, (float) width, rgb(color));
    }

    public void path(Object points, double color, double width) {
        if (points instanceof Wrapper w) points = w.unwrap();
        if (points == null) return;
        int len = points instanceof NativeArray arr ? (int) arr.getLength()
                : points instanceof List<?> list ? list.size() : 0;
        if (len < 2) return;
        int packed = rgb(color);
        float w = (float) Math.max(0.5, width);
        double[] prev = extractPoint(elementAt(points, 0));
        for (int i = 1; i < len; i++) {
            double[] next = extractPoint(elementAt(points, i));
            if (prev != null && next != null) {
                Render3D.drawLine(prev[0], prev[1], prev[2], next[0], next[1], next[2], w, packed);
            }
            prev = next;
        }
    }

    private static Object elementAt(Object points, int i) {
        if (points instanceof NativeArray arr) return arr.get(i);
        if (points instanceof List<?> list) return list.get(i);
        return null;
    }

    public void circle(double x, double y, double z, double radius, int segments, double color) {
        Render3D.drawCircle(x, y, z, radius, Math.max(6, segments), rgb(color));
    }

    public void ring(double x, double y, double z, double radius, double yOffset, double color) {
        Render3D.drawCircle(x, y + yOffset, z, radius, 40, rgb(color));
    }

    public void sphere(double x, double y, double z, double radius, double color) {
        int packed = rgb(color);
        int segs = 28;
        Render3D.drawCircle(x, y, z, radius, segs, packed);
        double step = (Math.PI * 2.0) / segs;
        for (int i = 0; i < segs; i++) {
            double a0 = i * step;
            double a1 = (i + 1) * step;
            double c0 = Math.cos(a0) * radius, s0 = Math.sin(a0) * radius;
            double c1 = Math.cos(a1) * radius, s1 = Math.sin(a1) * radius;
            Render3D.drawLine(x + c0, y + s0, z, x + c1, y + s1, z, 1.2f, packed);
            Render3D.drawLine(x, y + s0, z + c0, x, y + s1, z + c1, 1.2f, packed);
        }
    }

    public void beam(double x, double y, double z, double height, double color) {
        int packed = rgb(color);
        double h = Math.max(1.0, height);
        Render3D.drawLine(x, y, z, x, y + h, z, 2.0f, packed);
        Render3D.drawCircle(x, y + 0.05, z, 0.45, 20, packed);
    }

    public void tracer(Entity entity, double color, double width) {
        if (entity == null) return;
        Vec3d end = entity.getBoundingBox().getCenter();
        tracerTo(end.x, end.y, end.z, color, width);
    }

    public void tracerTo(double x, double y, double z, double color, double width) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.player == null) return;
        Vec3d start = mc.player.getEyePos().add(mc.player.getRotationVec(Render3D.lastTickDelta).multiply(0.4));
        Render3D.drawLine(start.x, start.y, start.z, x, y, z, (float) width, rgb(color));
    }

    public void label(String text, double x, double y, double z, double size, double color) {
        if (text != null) Render3D.drawText(text, x, y, z, size, rgb(color));
    }

    public void tag(String text, Entity entity, double yOffset, double size, double color) {
        if (entity == null || text == null) return;
        Vec3d pos = entity.getEntityPos();
        Render3D.drawText(text, pos.x, pos.y + entity.getHeight() + yOffset, pos.z, size, rgb(color));
    }

    public ScriptVec cameraPos() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.gameRenderer == null || mc.gameRenderer.getCamera() == null) {
            return new ScriptVec(0, 0, 0);
        }
        return ScriptVec.of(mc.gameRenderer.getCamera().getCameraPos());
    }

    public double cameraYaw() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc != null && mc.gameRenderer != null && mc.gameRenderer.getCamera() != null
                ? mc.gameRenderer.getCamera().getYaw() : 0;
    }

    public double cameraPitch() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc != null && mc.gameRenderer != null && mc.gameRenderer.getCamera() != null
                ? mc.gameRenderer.getCamera().getPitch() : 0;
    }

    public double distanceFromCamera(double x, double y, double z) {
        ScriptVec cam = cameraPos();
        return Math.sqrt(Math.pow(x - cam.x, 2) + Math.pow(y - cam.y, 2) + Math.pow(z - cam.z, 2));
    }

    private static double[] extractPoint(Object raw) {
        if (raw instanceof Wrapper w) raw = w.unwrap();
        if (raw instanceof ScriptVec v) return new double[]{v.x, v.y, v.z};
        if (raw instanceof NativeArray arr && arr.getLength() >= 3) {
            return new double[]{toDouble(arr.get(0)), toDouble(arr.get(1)), toDouble(arr.get(2))};
        }
        if (raw instanceof Scriptable s) {
            return new double[]{toDouble(s.get("x", s)), toDouble(s.get("y", s)), toDouble(s.get("z", s))};
        }
        return null;
    }

    private static double toDouble(Object v) {
        return v instanceof Number n ? n.doubleValue() : 0;
    }
}
