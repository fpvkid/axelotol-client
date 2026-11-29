package axelotol.modules.impl.combat.kkkshkea;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import axelotol.AxelotolClient;
import axelotol.modules.impl.combat.CombatLock;
import axelotol.modules.impl.combat.kkkkk;
import axelotol.util.IMinecraft;

public final class UseAim implements IMinecraft {
    private static Hand hand;
    private static Item item;
    private static Angle aim;
    private static int since;

    private UseAim() {}

    public static boolean projectile(ItemStack stack) {
        return stack.isOf(Items.WIND_CHARGE) || stack.isOf(Items.ENDER_PEARL)
                || stack.isOf(Items.SNOWBALL) || stack.isOf(Items.EGG)
                || stack.isOf(Items.SPLASH_POTION) || stack.isOf(Items.LINGERING_POTION)
                || stack.isOf(Items.EXPERIENCE_BOTTLE);
    }

    public static boolean request(Hand requested) {
        if (mc.player == null) return false;
        ItemStack stack = mc.player.getStackInHand(requested);
        if (!projectile(stack) || mc.player.getItemCooldownManager().isCoolingDown(stack)) return false;
        if (hand == null) {
            hand = requested;
            item = stack.getItem();
            aim = MathAngle.cameraAngle();
            since = mc.player.age;
        }
        kkkkk.getInstance().triggerPearlPause(2);
        return true;
    }

    public static boolean pending() { return hand != null; }
    public static Angle angle() { return aim; }

    public static void cancel() {
        hand = null;
        item = null;
        aim = null;
    }

    public static void beforeInput() {
        if (!pending()) return;
        if (mc.player == null || mc.interactionManager == null || mc.currentScreen != null
                || mc.player.age - since > 30 || mc.player.age < since || !mc.player.getStackInHand(hand).isOf(item)) {
            cancel();
            return;
        }
        kkkkk aura = kkkkk.getInstance();
        aura.triggerPearlPause(2);
        var strike = AxelotolClient.getInstance().getCore().getAttackPerpetrator().getAttackHandler();
        if (strike.shouldBlockRightClickInCombat() || CombatLock.isActionLocked()) return;
        AngleConnection connection = AngleConnection.INSTANCE;
        Angle sent = connection.getServerAngle();
        Angle outgoing = connection.getCurrentAngle();
        if (!aligned(sent, aim) || !aligned(outgoing, aim)) return;
        Hand useHand = hand;
        float yaw = mc.player.getYaw(), pitch = mc.player.getPitch();
        boolean override = connection.isUseOverride();
        try {
            connection.setUseOverride(true);
            mc.player.setYaw(outgoing.getYaw());
            mc.player.setPitch(outgoing.getPitch());
            ActionResult result = mc.interactionManager.interactItem(mc.player, useHand);
            if (result.isAccepted()) mc.itemUseCooldown = Math.max(mc.itemUseCooldown, 4);
            if (result instanceof ActionResult.Success success && success.swingSource() == ActionResult.SwingSource.CLIENT) {
                mc.player.swingHand(useHand);
                mc.gameRenderer.firstPersonRenderer.resetEquipProgress(useHand);
            }
        } finally {
            mc.player.setYaw(yaw);
            mc.player.setPitch(pitch);
            connection.setUseOverride(override);
            cancel();
        }
    }

    static boolean aligned(Angle a, Angle b) {
        return a != null && b != null && AngleConnection.computeRotationDifference(a, b) <= 0.75;
    }
}
