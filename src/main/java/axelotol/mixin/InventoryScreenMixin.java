package axelotol.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {

    @Inject(method = "init", at = @At("TAIL"))
    private void addDropAllButton(CallbackInfo ci) {
        if (axelotol.util.panic.SelfDestructGuard.isActive()) {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        InventoryScreen screen = (InventoryScreen) (Object) this;

        int x = screen.width / 2 - 40;
        int y = screen.height / 2 - 120;

        ButtonWidget dropAllButton = ButtonWidget.builder(
                Text.literal("Выбросить всё"),
                button -> dropAllItems(mc)
        ).position(x, y).size(80, 20).build();

        screen.addDrawableChild(axelotol.util.media.CaptureWidgets.mark(dropAllButton));
    }

    private void dropAllItems(MinecraftClient mc) {
        ClientPlayerEntity player = mc.player;
        if (player == null || player.currentScreenHandler == null) return;

        int syncId = player.currentScreenHandler.syncId;

        for (int i = 9; i < 36; i++) {
            dropSlotIfNotEmpty(mc, player, syncId, i);
        }

        for (int i = 36; i < 45; i++) {
            dropSlotIfNotEmpty(mc, player, syncId, i);
        }

        for (int i = 5; i <= 8; i++) {
            dropSlotIfNotEmpty(mc, player, syncId, i);
        }

        dropSlotIfNotEmpty(mc, player, syncId, 45);

        for (int i = 1; i <= 4; i++) {
            dropSlotIfNotEmpty(mc, player, syncId, i);
        }
    }

    private void dropSlotIfNotEmpty(MinecraftClient mc, ClientPlayerEntity player, int syncId, int slotId) {
        if (slotId < 0 || slotId >= player.currentScreenHandler.slots.size()) return;
        Slot slot = player.currentScreenHandler.slots.get(slotId);
        if (slot != null && slot.hasStack()) {
            mc.interactionManager.clickSlot(
                    syncId,
                    slotId,
                    1,
                    SlotActionType.THROW,
                    player
            );
        }
    }
}
