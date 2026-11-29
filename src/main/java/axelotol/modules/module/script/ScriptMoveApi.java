package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;
import axelotol.util.move.MoveUtil;
import axelotol.util.string.PlayerInteractionHelper;

public final class ScriptMoveApi {
    private static final MinecraftClient MC = MinecraftClient.getInstance();

    public double speed() {
        if (MC.player == null) return 0;
        Vec3d velocity = MC.player.getVelocity();
        return Math.hypot(velocity.x, velocity.z) * 20.0;
    }

    public double perTick() {
        if (MC.player == null) return 0;
        Vec3d velocity = MC.player.getVelocity();
        return Math.hypot(velocity.x, velocity.z);
    }

    public ScriptVec velocity() {
        return MC.player == null ? ScriptVec.of(Vec3d.ZERO) : ScriptVec.of(MC.player.getVelocity());
    }

    public void setVelocity(double x, double y, double z) {
        if (MC.player != null) MC.player.setVelocity(x, y, z);
    }

    public void push(double x, double y, double z) {
        if (MC.player == null) return;
        Vec3d velocity = MC.player.getVelocity();
        MC.player.setVelocity(velocity.x + x, velocity.y + y, velocity.z + z);
    }

    public void stop() {
        if (MC.player == null) return;
        MC.player.setVelocity(0, MC.player.getVelocity().y, 0);
    }

    public void boost(double blocksPerTick) {
        if (MC.player == null) return;
        MoveUtil.setVelocity(blocksPerTick);
    }

    public ScriptVec direction(double blocksPerTick) {
        if (MC.player == null) return new ScriptVec(0, 0, 0);
        double[] dir = MoveUtil.calculateDirection(blocksPerTick);
        return new ScriptVec(dir[0], 0, dir[1]);
    }

    public ScriptVec strafe(double forward, double sideways, double blocksPerTick) {
        if (MC.player == null) return new ScriptVec(0, 0, 0);
        double[] dir = MoveUtil.calculateDirection((float) forward, (float) sideways, blocksPerTick);
        return new ScriptVec(dir[0], 0, dir[1]);
    }

    public boolean moving() {
        return MC.player != null && MoveUtil.hasPlayerMovement();
    }

    public double moveYaw() {
        return MC.player == null ? 0 : MoveUtil.moveYaw(MC.player.getYaw());
    }

    public double groundDistance() {
        return MC.player == null || MC.world == null ? 0 : MoveUtil.getDistanceToGround();
    }

    public boolean onGround() {
        return MC.player != null && MC.player.isOnGround();
    }

    public boolean inWater() {
        return MC.player != null && MC.player.isTouchingWater();
    }

    public boolean inLava() {
        return MC.player != null && MC.player.isInLava();
    }

    public boolean flying() {
        return MC.player != null && MC.player.getAbilities().flying;
    }

    public boolean elytra() {
        return MC.player != null && MC.player.isGliding();
    }

    public boolean sprinting() {
        return MC.player != null && MC.player.isSprinting();
    }

    public boolean sneaking() {
        return MC.player != null && MC.player.isSneaking();
    }

    public double fallDistance() {
        return MC.player == null ? 0 : MC.player.fallDistance;
    }

    public void jump() {
        if (MC.player != null) PlayerInteractionHelper.jump();
    }

    public boolean pressed(String key) {
        var binding = binding(key);
        return binding != null && binding.isPressed();
    }

    public void press(String key, boolean down) {
        var binding = binding(key);
        if (binding != null) binding.setPressed(down);
    }

    public ScriptVec input() {
        if (MC.player == null) return new ScriptVec(0, 0, 0);
        var input = MC.player.input.getMovementInput();
        return new ScriptVec(input.x, 0, input.y);
    }

    public boolean w() {
        return MoveUtil.w();
    }

    public boolean a() {
        return MoveUtil.a();
    }

    public boolean s() {
        return MoveUtil.s();
    }

    public boolean d() {
        return MoveUtil.d();
    }

    private static net.minecraft.client.option.KeyBinding binding(String key) {
        return ScriptKeysApi.binding(key);
    }
}
