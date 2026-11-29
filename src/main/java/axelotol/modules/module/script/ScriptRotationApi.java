package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;

public final class ScriptRotationApi {
    private static final MinecraftClient MC = MinecraftClient.getInstance();

    public float gcd() {
        return MathAngle.gcd();
    }

    public float sens() {
        return MathAngle.liveSens();
    }

    public float yaw() {
        return MC.player == null ? 0f : MC.player.getYaw();
    }

    public float pitch() {
        return MC.player == null ? 0f : MC.player.getPitch();
    }

    public float serverYaw() {
        Angle angle = AngleConnection.INSTANCE.getServerAngle();
        return angle == null ? yaw() : angle.getYaw();
    }

    public float serverPitch() {
        Angle angle = AngleConnection.INSTANCE.getServerAngle();
        return angle == null ? pitch() : angle.getPitch();
    }

    public float outgoingYaw() {
        Angle angle = AngleConnection.INSTANCE.getOutgoingAngle();
        return angle == null ? yaw() : angle.getYaw();
    }

    public float outgoingPitch() {
        Angle angle = AngleConnection.INSTANCE.getOutgoingAngle();
        return angle == null ? pitch() : angle.getPitch();
    }

    public void look(double yaw, double pitch) {
        if (MC.player == null) return;
        Angle snapped = snap(yaw, pitch);
        MC.player.setYaw(snapped.getYaw());
        MC.player.setPitch(snapped.getPitch());
    }

    public void silent(double yaw, double pitch) {
        Angle snapped = snap(yaw, pitch);
        AngleConnection.INSTANCE.setRotation(snapped);
        AngleConnection.INSTANCE.setOutgoing(snapped.getYaw(), snapped.getPitch());
    }

    public void at(Entity entity) {
        if (entity == null || MC.player == null) return;
        Angle angle = Angle.fromTargetHead(MC.player.getEyePos(), entity.getEntityPos(), entity.getHeight());
        silent(angle.getYaw(), angle.getPitch());
    }

    public void atPoint(double x, double y, double z) {
        if (MC.player == null) return;
        silent(yawTo(x, y, z), pitchTo(x, y, z));
    }

    public void atBlock(double x, double y, double z) {
        atPoint(Math.floor(x) + 0.5, Math.floor(y) + 0.5, Math.floor(z) + 0.5);
    }

    public double yawTo(double x, double y, double z) {
        if (MC.player == null) return 0;
        Vec3d eye = MC.player.getEyePos();
        return MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(z - eye.z, x - eye.x)) - 90.0);
    }

    public double pitchTo(double x, double y, double z) {
        if (MC.player == null) return 0;
        Vec3d eye = MC.player.getEyePos();
        double flat = Math.hypot(x - eye.x, z - eye.z);
        return MathHelper.clamp(-Math.toDegrees(Math.atan2(y - eye.y, flat)), -90, 90);
    }

    public double diff(double from, double to) {
        return MathHelper.wrapDegrees(to - from);
    }

    public double distance(double yaw, double pitch) {
        return Math.hypot(diff(yaw(), yaw), pitch() - pitch);
    }

    public boolean facing(Entity entity, double fovDegrees) {
        if (entity == null || MC.player == null) return false;
        Vec3d center = entity.getBoundingBox().getCenter();
        return Math.abs(diff(yaw(), yawTo(center.x, center.y, center.z))) <= fovDegrees;
    }

    public double step(double from, double to, double maxStep) {
        double delta = diff(from, to);
        return from + MathHelper.clamp(delta, -maxStep, maxStep);
    }

    public ScriptVec vector(double yaw, double pitch) {
        return ScriptVec.of(new Angle((float) yaw, (float) pitch).toVector());
    }

    public ScriptVec snapped(double yaw, double pitch) {
        Angle angle = snap(yaw, pitch);
        return new ScriptVec(angle.getYaw(), angle.getPitch(), 0);
    }

    public boolean onGrid(double yaw, double pitch) {
        return new Angle((float) yaw, (float) pitch).isOnGcdGrid();
    }

    private static Angle snap(double yaw, double pitch) {
        float gcd = MathAngle.gcd();
        Angle base = AngleConnection.INSTANCE.getServerAngle();
        double fromYaw = base != null ? base.getYaw() : (MC.player == null ? yaw : MC.player.getYaw());
        double fromPitch = base != null ? base.getPitch() : (MC.player == null ? pitch : MC.player.getPitch());
        float y = MathAngle.snapYaw(fromYaw, yaw, gcd);
        float p = MathAngle.snapPitch(fromPitch, MathHelper.clamp(pitch, -90, 90), gcd);
        return new Angle(y, p);
    }
}
