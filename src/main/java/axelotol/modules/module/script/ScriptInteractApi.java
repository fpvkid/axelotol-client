package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.network.Interact;
import axelotol.util.string.PlayerInteractionHelper;

import java.util.Locale;

public final class ScriptInteractApi {
    private static final MinecraftClient MC = MinecraftClient.getInstance();

    public void attack(Entity entity) {
        if (entity == null || MC.player == null || MC.interactionManager == null) return;
        MC.interactionManager.attackEntity(MC.player, entity);
        MC.player.swingHand(Hand.MAIN_HAND);
    }

    public void attackSafe(Entity entity, boolean swing) {
        if (entity != null) Interact.attack(entity, swing);
    }

    public void attackTarget() {
        attack(target());
    }

    public void use() {
        PlayerInteractionHelper.interactItem(Hand.MAIN_HAND);
    }

    public void useOffhand() {
        PlayerInteractionHelper.interactItem(Hand.OFF_HAND);
    }

    public void useEntity(Entity entity) {
        if (entity != null && MC.player != null) PlayerInteractionHelper.interactEntity(entity);
    }

    public void swing() {
        if (MC.player != null) MC.player.swingHand(Hand.MAIN_HAND);
    }

    public void swingOffhand() {
        if (MC.player != null) MC.player.swingHand(Hand.OFF_HAND);
    }

    public void jump() {
        PlayerInteractionHelper.jump();
    }

    public void place(double x, double y, double z, String face, int hotbar, boolean silent, boolean swing) {
        BlockPos pos = BlockPos.ofFloored(x, y, z);
        Direction side = direction(face);
        Vec3d hit = Vec3d.ofCenter(pos).add(Vec3d.of(side.getVector()).multiply(0.5));
        Interact.place(pos, side, hit, Hand.MAIN_HAND, hotbar, silent, swing);
    }

    public void placeHeld(double x, double y, double z) {
        place(x, y, z, "up", -1, false, true);
    }

    public boolean mine(double x, double y, double z, String face) {
        if (MC.interactionManager == null) return false;
        return MC.interactionManager.updateBlockBreakingProgress(BlockPos.ofFloored(x, y, z), direction(face));
    }

    public void stopMining() {
        if (MC.interactionManager != null) MC.interactionManager.cancelBlockBreaking();
    }

    public boolean busy() {
        return Interact.userBusy();
    }

    public boolean inReach(double x, double y, double z) {
        return Interact.inBlockReach(new Vec3d(x, y, z));
    }

    public boolean aimedAt(double x, double y, double z) {
        return MC.player != null && Interact.aimedAtBlock(BlockPos.ofFloored(x, y, z));
    }

    public boolean aimedAtEntity(Entity entity) {
        return entity != null && MC.player != null && Interact.aimedAtEntity(entity);
    }

    public Entity target() {
        return MC.crosshairTarget instanceof EntityHitResult hit ? hit.getEntity() : null;
    }

    public ScriptVec targetBlock() {
        if (MC.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            return ScriptVec.of(hit.getBlockPos());
        }
        return null;
    }

    public void drop(boolean wholeStack) {
        if (MC.player != null) MC.player.dropSelectedItem(wholeStack);
    }

    public void slot(int hotbar) {
        if (hotbar >= 0 && hotbar <= 8) InventoryUtils.selectSlot(hotbar);
    }

    public void slotSilent(int hotbar) {
        if (hotbar >= 0 && hotbar <= 8) PlayerInteractionHelper.silentSlot(hotbar);
    }

    public int slot() {
        return InventoryUtils.currentSlot();
    }

    public void sprint(boolean value) {
        if (MC.player != null) MC.player.setSprinting(value);
    }

    public void sneak(boolean value) {
        if (MC.player != null) MC.player.setSneaking(value);
    }

    public void elytra() {
        PlayerInteractionHelper.startFallFlying();
    }

    static Direction direction(String name) {
        if (name == null) return Direction.UP;
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "down", "bottom", "-y" -> Direction.DOWN;
            case "north", "-z" -> Direction.NORTH;
            case "south", "+z", "z" -> Direction.SOUTH;
            case "west", "-x" -> Direction.WEST;
            case "east", "+x", "x" -> Direction.EAST;
            default -> Direction.UP;
        };
    }
}
