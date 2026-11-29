package axelotol.util.network;

import net.minecraft.entity.Entity;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.util.IMinecraft;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.string.PlayerInteractionHelper;

public final class Interact implements IMinecraft {
    private Interact() {}

    public static void place(BlockPos pos, Direction face, Vec3d hit, Hand hand, int hotbar, boolean silent, boolean swing) {
        Outbox.post(() -> {
            if (mc.player == null || mc.world == null) return;
            if (!aimedAtBlock(pos)) return;
            if (!inBlockReach(hit)) return;
            int old = InventoryUtils.currentSlot();
            if (hotbar >= 0 && hotbar != old) {
                if (silent) PlayerInteractionHelper.silentSlot(hotbar);
                else InventoryUtils.selectSlot(hotbar);
            }
            PlayerInteractionHelper.sendSequencedPacket(i -> new PlayerInteractBlockC2SPacket(hand, new BlockHitResult(hit, face, pos, false), i));
            if (swing) mc.player.swingHand(hand);
            if (hotbar >= 0 && hotbar != old) {
                if (silent) PlayerInteractionHelper.silentSlot(old);
                else InventoryUtils.selectSlot(old);
            }
        });
    }

    public static void attack(Entity entity, boolean swing) {
        Outbox.post(() -> {
            if (mc.player == null || mc.interactionManager == null || !entity.isAlive()) return;
            if (!aimedAtEntity(entity)) return;
            if (mc.player.getEyePos().distanceTo(entity.getBoundingBox().getCenter()) > mc.player.getEntityInteractionRange()) return;
            PlayerInteractionHelper.sendPacketWithOutEvent(PlayerInteractEntityC2SPacket.attack(entity, mc.player.isSneaking()));
            if (swing) mc.player.swingHand(Hand.MAIN_HAND);
        });
    }

    public static boolean userBusy() {
        return mc.player != null && (mc.options.useKey.isPressed() || mc.options.attackKey.isPressed() || mc.player.isUsingItem());
    }

    public static boolean inBlockReach(Vec3d hit) {
        return mc.player != null && mc.player.getEyePos().distanceTo(hit) <= mc.player.getBlockInteractionRange();
    }

    public static boolean aimedAtBlock(BlockPos pos) {
        HitResult hit = trace(mc.player.getBlockInteractionRange());
        return hit instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK && block.getBlockPos().equals(pos);
    }

    public static boolean aimedAtEntity(Entity entity) {
        Angle sent = outgoing();
        if (sent == null) return false;
        Vec3d eye = mc.player.getEyePos();
        Vec3d dir = sent.toVector();
        double range = mc.player.getEntityInteractionRange();
        return entity.getBoundingBox().expand(0.1).raycast(eye, eye.add(dir.multiply(range))).isPresent();
    }

    private static HitResult trace(double range) {
        Angle sent = outgoing();
        if (sent == null || mc.player == null || mc.world == null) return null;
        Vec3d eye = mc.player.getEyePos();
        Vec3d end = eye.add(sent.toVector().multiply(range));
        return mc.world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
    }

    private static Angle outgoing() {
        return AngleConnection.INSTANCE.getOutgoingAngle();
    }
}
