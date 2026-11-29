package axelotol.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import axelotol.events.api.EventManager;
import axelotol.events.api.types.EventType;
import axelotol.events.impl.BlockBreakingEvent;
import axelotol.events.impl.ClickSlotEvent;
import axelotol.events.impl.UsingItemEvent;
import axelotol.modules.impl.player.NoDelay;

@Mixin(ClientPlayerInteractionManager.class)
public class ClientPlayerInteractionManagerMixin {

    @Inject(method = "syncSelectedSlot", at = @At("HEAD"), cancellable = true)
    private void appleSlot(CallbackInfo ci) {
        var apple = axelotol.modules.impl.combat.AutoGApple.getInstance();
        if (apple != null && apple.silent() || axelotol.modules.impl.combat.CombatLock.holdsSilentSlot()) ci.cancel();
    }

    @WrapMethod(method = "interactItem")
    private ActionResult useBottle(PlayerEntity player, Hand hand, Operation<ActionResult> original) {
        boolean bottle = player.getStackInHand(hand).isOf(Items.EXPERIENCE_BOTTLE);
        ActionResult result = original.call(player, hand);
        if (bottle && result.isAccepted()) NoDelay.onBottleUse();
        return result;
    }

    @Inject(method = "interactItem", at = @At(value = "RETURN"))
    public void interactItemHook(PlayerEntity player, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        if (cir.getReturnValue() instanceof ActionResult.Success success && !success.swingSource().equals(ActionResult.SwingSource.CLIENT)) {
            UsingItemEvent event = new UsingItemEvent(EventType.PRE);
            EventManager.callEvent(event);
        }
    }

    @Inject(method = "stopUsingItem", at = @At("HEAD"),cancellable = true)
    public void stopUsingItemHook(CallbackInfo ci) {
        var apple = axelotol.modules.impl.combat.AutoGApple.getInstance();
        if (apple != null && apple.holdsUse()) {
            ci.cancel();
            return;
        }
        UsingItemEvent event = new UsingItemEvent(EventType.POST);
        EventManager.callEvent(event);
    }

    @Inject(method = "interactItem", at = @At(value = "HEAD"), cancellable = true)
    private void gameModeHook(PlayerEntity player, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        UsingItemEvent event = new UsingItemEvent(EventType.START);
        EventManager.callEvent(event);
        if (event.isCancelled()) cir.setReturnValue(ActionResult.PASS);
    }

    @Inject(method = "attackBlock", at = @At(value = "HEAD"))
    private void injectAttackBlock(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        shortenMiningCooldown(pos);
        EventManager.callEvent(new BlockBreakingEvent(pos, direction));
    }

    @Inject(method = "updateBlockBreakingProgress", at = @At(value = "HEAD"))
    private void injectBlockBreaking(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        shortenMiningCooldown(pos);
        EventManager.callEvent(new BlockBreakingEvent(pos, direction));
    }

    private void shortenMiningCooldown(BlockPos pos) {
        var fastBreak = axelotol.modules.impl.player.FastBreak.getInstance();
        if (fastBreak != null) fastBreak.shortenCooldown(pos);
    }

    @Inject(method = "clickSlot", at = @At("HEAD"), cancellable = true)
    public void clickSlotHook(int syncId, int slotId, int button, SlotActionType actionType, PlayerEntity player, CallbackInfo info) {
        var gui = axelotol.modules.impl.movement.GuiMove.getInstance();
        if (syncId != player.currentScreenHandler.syncId || gui != null && !gui.allowClick(actionType)
                || actionType == SlotActionType.SWAP && !axelotol.util.inventory.InventoryUtils.canSwap(player.currentScreenHandler, slotId, button)) {
            info.cancel();
            return;
        }
        ClickSlotEvent event = new ClickSlotEvent(syncId,slotId,button,actionType);
        EventManager.callEvent(event);
        if (event.isCancelled()) info.cancel();
    }

}
