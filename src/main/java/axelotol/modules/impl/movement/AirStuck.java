package axelotol.modules.impl.movement;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.util.Instance;
import axelotol.util.inventory.InventoryUtils;

@FunctionRegister(name = "AirStuck", category = ModuleCategory.MOVEMENT, description = "Замораживает вас в воздухе")
public class AirStuck extends ModuleStructure {

    public static AirStuck getInstance() {
        return Instance.get(AirStuck.class);
    }

    private boolean savedFlying;
    private float savedYaw;
    private float savedPitch;
    private float savedYawOff;
    private boolean restoreElytraOnDisable;

    public AirStuck() {
        super();
    }

    @Override
    public void activate() {
        if (mc.player == null) return;
        savedFlying = mc.player.getAbilities().flying;
        savedYaw = mc.player.getYaw();
        savedPitch = mc.player.getPitch();
        savedYawOff = mc.player.bodyYaw;
        restoreElytraOnDisable = swapElytraToChestplate();
    }

    @Override
    public void deactivate() {
        if (mc.player == null) return;
        mc.player.getAbilities().flying = savedFlying;
        mc.player.noClip = false;
        if (restoreElytraOnDisable) {
            swapToElytra();
            restoreElytraOnDisable = false;
        }
    }

    @EventHandler
    public void onInput(InputEvent event) {
        event.inputNone();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null) return;
        mc.player.noClip = true;
        mc.player.setOnGround(false);
        mc.player.setVelocity(0, 0, 0);
        mc.player.getAbilities().flying = true;
        mc.player.headYaw = savedYaw;
        mc.player.bodyYaw = savedYawOff;
        if (mc.player.isSprinting()) mc.player.setSprinting(false);
    }

    @EventHandler
    public void onRotation(RotationUpdateEvent event) {
        if (mc.player == null) return;
        mc.player.headYaw = savedYaw;
        mc.player.bodyYaw = savedYawOff;
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (mc.player == null) return;
        if (event.getType() == PacketEvent.Type.RECEIVE && event.getPacket() instanceof GameJoinS2CPacket) {
            setState(false);
            return;
        }

        if (event.getType() == PacketEvent.Type.SEND) {
            if (event.getPacket() instanceof PlayerMoveC2SPacket) {
                event.cancel();
            }
        }
    }

    private boolean swapElytraToChestplate() {
        if (mc.player == null || !isWearingElytra()) {
            return false;
        }

        int chestSlot = findChestplateSlot();
        if (chestSlot == -1) {
            return false;
        }

        InventoryUtils.swap(InventoryUtils.wrapSlot(chestSlot), 6);
        return true;
    }

    private void swapToElytra() {
        if (mc.player == null || isWearingElytra()) {
            return;
        }

        int elytraSlot = findElytraSlot();
        if (elytraSlot != -1) {
            InventoryUtils.swap(InventoryUtils.wrapSlot(elytraSlot), 6);
        }
    }

    private boolean isWearingElytra() {
        ItemStack chest = mc.player.getEquippedStack(EquipmentSlot.CHEST);
        return !chest.isEmpty() && chest.isOf(Items.ELYTRA);
    }

    private int findElytraSlot() {
        for (int i = 0; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isOf(Items.ELYTRA)) {
                return i;
            }
        }
        return -1;
    }

    private int findChestplateSlot() {
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            EquippableComponent component = stack.get(DataComponentTypes.EQUIPPABLE);
            if (component != null && component.slot() == EquipmentSlot.CHEST && !stack.isOf(Items.ELYTRA)) {
                return i;
            }
        }
        return -1;
    }
}
