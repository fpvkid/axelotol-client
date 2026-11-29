package axelotol.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import axelotol.modules.impl.player.ItemScroller;
import axelotol.screens.clickgui.ClickGui;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import axelotol.events.api.EventManager;
import axelotol.events.impl.HandledScreenEvent;
import axelotol.events.impl.ScreenMouseScrollEvent;

@Mixin(HandledScreen.class)
public abstract class HandledScreenMixin implements axelotol.util.auction.HandledScreenAccessor {
    @Shadow
    public int backgroundWidth;
    @Shadow
    public int backgroundHeight;
    @Shadow
    protected int x;
    @Shadow
    protected int y;

    @Shadow
    @Nullable
    protected Slot focusedSlot;

    @Unique
    private boolean axelotol$animPushed;

    @Invoker("getSlotAt")
    protected abstract Slot axelotol$slotAt(double mouseX, double mouseY);

    @Invoker("drawMouseoverTooltip")
    @Override
    public abstract void axelotol$drawMouseoverTooltip(DrawContext context, int x, int y);

    @Override
    public Slot axelotol$getFocusedSlot() {
        return focusedSlot;
    }

    @Inject(method = "renderMain", at = @At("HEAD"))
    public void renderHead(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        axelotol$animPushed = axelotol.modules.impl.render.ScreenAnimations.begin(context, (net.minecraft.client.gui.screen.Screen) (Object) this);
    }

    @Inject(method = "renderMain", at = @At("RETURN"))
    public void render(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!axelotol.util.panic.SelfDestructGuard.isActive()) {
            EventManager.callEvent(new HandledScreenEvent(context, focusedSlot, x, y, backgroundWidth, backgroundHeight));
        }
        axelotol.modules.impl.render.ScreenAnimations.end(context, axelotol$animPushed);
        axelotol$animPushed = false;
    }

    @Inject(method = "removed", at = @At("HEAD"), cancellable = true)
    private void onRemoved(CallbackInfo ci) {
        if (ClickGui.isOpen()) {
            ci.cancel();
        }
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"))
    private void axelotol$updateHover(double mouseX, double mouseY, double horizontal, double vertical, CallbackInfoReturnable<Boolean> cir) {
        focusedSlot = axelotol$slotAt(mouseX, mouseY);
    }

    @Inject(method = "mouseScrolled", at = @At("RETURN"), cancellable = true)
    private void onMouseScrolled(double mouseX, double mouseY, double horizontal, double vertical, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) return;
        ScreenMouseScrollEvent event = new ScreenMouseScrollEvent(mouseX, mouseY, horizontal, vertical, focusedSlot);
        EventManager.callEvent(event);
        if (event.isCancelled()) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "keyPressed", at = @At("HEAD"))
    private void axelotol$keyHover(KeyInput input, CallbackInfoReturnable<Boolean> cir) {
        ItemScroller scroller = ItemScroller.getInstance();
        if (scroller == null || !scroller.isState()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        focusedSlot = axelotol$slotAt(client.mouse.getScaledX(client.getWindow()), client.mouse.getScaledY(client.getWindow()));
    }

    @WrapOperation(method = "keyPressed", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screen/ingame/HandledScreen;onMouseClick(Lnet/minecraft/screen/slot/Slot;IILnet/minecraft/screen/slot/SlotActionType;)V"))
    private void axelotol$scrollerDrop(HandledScreen<?> screen, Slot slot, int slotId, int button, SlotActionType action,
                                    Operation<Void> original, @Local(argsOnly = true) KeyInput input) {
        ItemScroller scroller = ItemScroller.getInstance();
        if (action == SlotActionType.THROW && scroller != null && scroller.isState() && scroller.drop(input, slot)) return;
        original.call(screen, slot, slotId, button, action);
    }

    @WrapMethod(method = "mouseClicked")
    private boolean axelotol$scrollerPress(Click click, boolean doubled, Operation<Boolean> original) {
        ItemScroller scroller = ItemScroller.getInstance();
        if (scroller != null && scroller.isState()
                && scroller.press(click, axelotol$slotAt(click.x(), click.y()), () -> original.call(click, doubled))) return true;
        return original.call(click, doubled);
    }

    @WrapMethod(method = "mouseDragged")
    private boolean axelotol$scrollerDrag(Click click, double offsetX, double offsetY, Operation<Boolean> original) {
        ItemScroller scroller = ItemScroller.getInstance();
        if (scroller != null && scroller.isState() && scroller.drag(click, axelotol$slotAt(click.x(), click.y()))) return true;
        return original.call(click, offsetX, offsetY);
    }

    @WrapMethod(method = "mouseReleased")
    private boolean axelotol$scrollerRelease(Click click, Operation<Boolean> original) {
        ItemScroller scroller = ItemScroller.getInstance();
        if (scroller != null && scroller.isState() && scroller.release(click, axelotol$slotAt(click.x(), click.y()))) return true;
        return original.call(click);
    }
}
