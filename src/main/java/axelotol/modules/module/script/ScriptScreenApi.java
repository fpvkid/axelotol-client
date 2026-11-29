package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import axelotol.util.math.Projection;
import axelotol.util.render.Render2D;
import axelotol.util.render.Render3D;
import axelotol.util.ui.Ui;
import org.joml.Vector4d;

import java.util.ArrayList;
import java.util.List;

public final class ScriptScreenApi {
    private static final MinecraftClient MC = MinecraftClient.getInstance();

    public int width() {
        return MC.getWindow().getScaledWidth();
    }

    public int height() {
        return MC.getWindow().getScaledHeight();
    }

    public double centerX() {
        return width() / 2.0;
    }

    public double centerY() {
        return height() / 2.0;
    }

    public double scale() {
        return Render2D.getFixedGuiScale();
    }

    public double mouseX() {
        return MC.mouse.getScaledX(MC.getWindow());
    }

    public double mouseY() {
        return MC.mouse.getScaledY(MC.getWindow());
    }

    public String open() {
        return MC.currentScreen == null ? "" : MC.currentScreen.getClass().getSimpleName();
    }

    public boolean isGui() {
        return MC.currentScreen != null;
    }

    public boolean isChat() {
        return MC.currentScreen instanceof ChatScreen;
    }

    public boolean isInventory() {
        return MC.currentScreen instanceof HandledScreen<?>;
    }

    public void close() {
        MC.setScreen(null);
    }

    public ScriptVec project(double x, double y, double z) {
        Vec3d projected = Projection.worldSpaceToScreenSpace(new Vec3d(x, y, z));
        return ScriptVec.of(projected);
    }

    public boolean inFront(double x, double y, double z) {
        return Projection.isInFrontOfCamera(x, y, z);
    }

    public boolean inFrustum(double x, double y, double z, double radius) {
        return Projection.sphereInFrustum(x, y, z, (float) radius);
    }

    public List<Double> box(Entity entity) {
        if (entity == null) return null;
        Vector4d bounds = Projection.getVector4D(entity, Render3D.lastTickDelta, new Vector4d());
        if (bounds == null || Projection.cantSee(bounds)) return null;
        List<Double> result = new ArrayList<>(4);
        result.add(bounds.x);
        result.add(bounds.y);
        result.add(bounds.z - bounds.x);
        result.add(bounds.w - bounds.y);
        return result;
    }

    public void clip(double x, double y, double w, double h) {
        Ui.clipStart((float) x, (float) y, (float) w, (float) h);
    }

    public void clipEnd() {
        Ui.clipEnd();
    }

    public boolean hovered(double x, double y, double w, double h) {
        return Ui.hit((float) mouseX(), (float) mouseY(), (float) x, (float) y, (float) w, (float) h);
    }

    public boolean hit(double mouseX, double mouseY, double x, double y, double w, double h) {
        return Ui.hit((float) mouseX, (float) mouseY, (float) x, (float) y, (float) w, (float) h);
    }
}
