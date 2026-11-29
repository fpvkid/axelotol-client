package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.util.player.PearlAim;
import axelotol.util.player.PlayerSimulation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ScriptPredictApi {
    private static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    public Map<String, Object> player(int ticks) {
        MinecraftClient mc = mc();
        if (mc == null || mc.player == null || mc.world == null) return null;
        int steps = Math.max(1, Math.min(120, ticks));
        PlayerSimulation sim = PlayerSimulation.simulateLocalPlayer(steps);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("x", sim.pos.x);
        out.put("y", sim.pos.y);
        out.put("z", sim.pos.z);
        out.put("vx", sim.velocity.x);
        out.put("vy", sim.velocity.y);
        out.put("vz", sim.velocity.z);
        out.put("onGround", sim.onGround);
        out.put("fallDistance", sim.fallDistance);
        out.put("inWater", sim.touchingWater);
        out.put("horizontalCollision", sim.horizontalCollision);
        return out;
    }

    public List<ScriptVec> path(int ticks) {
        List<ScriptVec> pts = new ArrayList<>();
        MinecraftClient mc = mc();
        if (mc == null || mc.player == null || mc.world == null) return pts;
        int steps = Math.max(1, Math.min(120, ticks));
        PlayerSimulation sim = PlayerSimulation.fromClientPlayer(
                PlayerSimulation.SimulatedPlayerInput.fromClientPlayer(mc.player.input.playerInput));
        pts.add(ScriptVec.of(sim.pos));
        for (int i = 0; i < steps; i++) {
            sim.tick();
            pts.add(ScriptVec.of(sim.pos));
        }
        return pts;
    }

    public boolean willFall(int ticks, double minFall) {
        MinecraftClient mc = mc();
        if (mc == null || mc.player == null || mc.world == null) return false;
        int steps = Math.max(1, Math.min(80, ticks));
        PlayerSimulation sim = PlayerSimulation.fromClientPlayer(
                PlayerSimulation.SimulatedPlayerInput.fromClientPlayer(mc.player.input.playerInput));
        double maxFall = sim.fallDistance;
        for (int i = 0; i < steps; i++) {
            sim.tick();
            if (sim.fallDistance > maxFall) maxFall = sim.fallDistance;
            if (maxFall >= minFall) return true;
        }
        return false;
    }

    public ScriptVec entity(Entity entity, int ticks) {
        if (entity == null) return new ScriptVec(0, 0, 0);
        int steps = Math.max(0, Math.min(120, ticks));
        Vec3d pos = entity.getEntityPos();
        Vec3d vel = entity.getVelocity();
        double x = pos.x, y = pos.y, z = pos.z;
        double vx = vel.x, vy = vel.y, vz = vel.z;
        boolean ground = entity.isOnGround();
        for (int i = 0; i < steps; i++) {
            x += vx;
            y += vy;
            z += vz;
            if (!ground) vy = (vy - 0.08) * 0.98;
            vx *= 0.91;
            vz *= 0.91;
        }
        return new ScriptVec(x, y, z);
    }

    public Map<String, Object> pearlTo(double x, double y, double z) {
        MinecraftClient mc = mc();
        if (mc == null || mc.player == null) return null;
        Vec3d start = mc.player.getEyePos();
        Vec3d inherited = mc.player.getVelocity();
        PearlAim.Shot shot = PearlAim.solve(start, inherited, new Vec3d(x, y, z), Vec3d.ZERO);
        return describeShot(shot);
    }

    public Map<String, Object> pearlAt(Entity entity) {
        MinecraftClient mc = mc();
        if (mc == null || mc.player == null || entity == null) return null;
        Vec3d start = mc.player.getEyePos();
        Vec3d inherited = mc.player.getVelocity();
        Vec3d target = entity.getEntityPos().add(0, entity.getHeight() * 0.5, 0);
        PearlAim.Shot shot = PearlAim.solve(start, inherited, target, entity.getVelocity());
        return describeShot(shot);
    }

    public List<ScriptVec> projectile(double x, double y, double z, double vx, double vy, double vz,
                                      double gravity, double drag, int maxTicks) {
        List<ScriptVec> pts = new ArrayList<>();
        int limit = Math.max(1, Math.min(200, maxTicks));
        double px = x, py = y, pz = z;
        double dx = vx, dy = vy, dz = vz;
        pts.add(new ScriptVec(px, py, pz));
        for (int i = 0; i < limit; i++) {
            px += dx;
            py += dy;
            pz += dz;
            pts.add(new ScriptVec(px, py, pz));
            dx *= drag;
            dy = (dy - gravity) * drag;
            dz *= drag;
        }
        return pts;
    }

    private static Map<String, Object> describeShot(PearlAim.Shot shot) {
        if (shot == null) return null;
        Vec3d v = shot.velocity();
        double flat = Math.hypot(v.x, v.z);
        double yaw = MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(v.z, v.x)) - 90.0);
        double pitch = MathHelper.clamp(-Math.toDegrees(Math.atan2(v.y, flat)), -90.0, 90.0);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("yaw", yaw);
        out.put("pitch", pitch);
        out.put("ticks", shot.ticks());
        out.put("error", Math.sqrt(Math.max(0.0, shot.error())));
        out.put("vx", v.x);
        out.put("vy", v.y);
        out.put("vz", v.z);
        return out;
    }
}
