package axelotol.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.MouseInput;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import axelotol.events.api.EventManager;
import axelotol.events.impl.FovEvent;
import axelotol.events.impl.HotBarScrollEvent;
import axelotol.events.impl.KeyEvent;
import axelotol.events.impl.MouseRotationEvent;
import axelotol.screens.clickgui.ClickGui;
import axelotol.screens.hud.NotificationCenter;
import axelotol.util.render.Render2D;

@Mixin(Mouse.class)
public abstract class MouseMixin {
    @Final
    @Shadow
    private MinecraftClient client;

    @Shadow
    private double cursorDeltaX;

    @Shadow
    private double cursorDeltaY;

    @Unique
    private MouseInput guiButton;
    @Unique
    private double guiMouseX, guiMouseY;

    @Inject(method = "onMouseButton", at = @At("HEAD"), cancellable = true)
    private void clickGuiNoScreenButton(long window, MouseInput input, int action, CallbackInfo ci) {
        if (input.button() == GLFW.GLFW_KEY_UNKNOWN || window != client.getWindow().getHandle()) return;

        if (!ClickGui.INSTANCE.shouldBlockModuleBinds()) {
            EventManager.callEvent(new KeyEvent(client.currentScreen, InputUtil.Type.MOUSE, input.button(), action));
        }

        if (input.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && action == 1) {
            double mx = client.mouse.getScaledX(client.getWindow());
            double my = client.mouse.getScaledY(client.getWindow());
            try {
                float scale = Render2D.getScaleMultiplier();
                if (NotificationCenter.get().mouseClicked(mx / scale, my / scale)) {
                    ci.cancel();
                    return;
                }
            } catch (Throwable ignored) {}
        }

        if (client.currentScreen != null || !ClickGui.INSTANCE.capturesInput()) return;

        double mx = client.mouse.getScaledX(client.getWindow());
        double my = client.mouse.getScaledY(client.getWindow());
        Click click = new Click(mx, my, input);
        if (action == GLFW.GLFW_PRESS) {
            guiButton = input;
            guiMouseX = mx;
            guiMouseY = my;
            if (ClickGui.INSTANCE.onMouseClicked(click, false)) {
                ci.cancel();
            }
        } else if (action == GLFW.GLFW_RELEASE) {
            if (guiButton != null && guiButton.button() == input.button()) guiButton = null;
            ClickGui.INSTANCE.onMouseReleased(click);
            ci.cancel();
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void clickGuiNoScreenDrag(CallbackInfo ci) {
        if (client.currentScreen != null || !ClickGui.INSTANCE.capturesInput()) {
            guiButton = null;
            return;
        }
        if (guiButton == null) return;
        double mx = client.mouse.getScaledX(client.getWindow()), my = client.mouse.getScaledY(client.getWindow());
        double dx = mx - guiMouseX, dy = my - guiMouseY;
        guiMouseX = mx;
        guiMouseY = my;
        if (dx != 0d || dy != 0d) ClickGui.INSTANCE.onMouseDragged(new Click(mx, my, guiButton), dx, dy);
    }

    @WrapOperation(
            method = "onMouseButton",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/Screen;mouseClicked(Lnet/minecraft/client/gui/Click;Z)Z")
    )
    private boolean clickGuiWrapMouseClicked(Screen screen, Click click, boolean doubled, Operation<Boolean> original) {
        if (ClickGui.INSTANCE.capturesInput()) {
            if (ClickGui.INSTANCE.onMouseClicked(click, doubled)) {
                return true;
            }
        }
        return original.call(screen, click, doubled);
    }

    @WrapOperation(
            method = "onMouseButton",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/Screen;mouseReleased(Lnet/minecraft/client/gui/Click;)Z")
    )
    private boolean clickGuiWrapMouseReleased(Screen screen, Click click, Operation<Boolean> original) {
        if (ClickGui.INSTANCE.capturesInput()) {
            if (ClickGui.INSTANCE.onMouseReleased(click)) {
                return true;
            }
        }
        return original.call(screen, click);
    }

    @WrapOperation(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/Screen;mouseDragged(Lnet/minecraft/client/gui/Click;DD)Z")
    )
    private boolean clickGuiWrapMouseDragged(Screen screen, Click click, double deltaX, double deltaY, Operation<Boolean> original) {
        if (ClickGui.INSTANCE.capturesInput()) {
            if (ClickGui.INSTANCE.onMouseDragged(click, deltaX, deltaY)) {
                return true;
            }
        }
        return original.call(screen, click, deltaX, deltaY);
    }

    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void clickGuiScrollHook(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (window != client.getWindow().getHandle()) return;
        if (!ClickGui.INSTANCE.capturesInput()) return;

        double mx = client.mouse.getScaledX(client.getWindow());
        double my = client.mouse.getScaledY(client.getWindow());
        if (ClickGui.INSTANCE.onMouseScrolled(mx, my, horizontal, vertical)) {
            ci.cancel();
        }
    }

    @WrapOperation(
            method = "onMouseScroll",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/Screen;mouseScrolled(DDDD)Z")
    )
    private boolean clickGuiWrapMouseScrolled(Screen screen, double mouseX, double mouseY,
                                            double horizontal, double vertical, Operation<Boolean> original) {
        if (ClickGui.INSTANCE.capturesInput()) {
            if (ClickGui.INSTANCE.onMouseScrolled(mouseX, mouseY, horizontal, vertical)) {
                return true;
            }
        }
        return original.call(screen, mouseX, mouseY, horizontal, vertical);
    }

    @Inject(method = "onMouseScroll", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;getInventory()Lnet/minecraft/entity/player/PlayerInventory;"), cancellable = true)
    private void onMouseScrollHook(long window, double horizontal, double vertical, CallbackInfo ci) {
        HotBarScrollEvent event = new HotBarScrollEvent(horizontal, vertical);
        EventManager.callEvent(event);
        if (event.isCancelled()) ci.cancel();
    }

    @Inject(method = "lockCursor", at = @At("HEAD"), cancellable = true)
    private void onLockCursor(CallbackInfo ci) {
        if (axelotol.util.panic.SelfDestructGuard.isActive()) {
            return;
        }
        if (ClickGui.INSTANCE.capturesInput()) {
            ci.cancel();
        }
    }

    @Inject(method = "unlockCursor", at = @At("RETURN"))
    private void selfmediaCursorUnlocked(CallbackInfo ci) {
        axelotol.util.media.SelfmediaCursor.update(client);
    }

    @Inject(method = "updateMouse", at = @At(value = "HEAD"))
    private void onUpdateMouse(double timeDelta, CallbackInfo ci) {
        FovEvent event = new FovEvent();
        EventManager.callEvent(event);
        if (event.isCancelled()) {
            double slowdown = (double) event.getFov() / client.options.getFov().getValue();
            this.cursorDeltaX *= slowdown;
            this.cursorDeltaY *= slowdown;
        }
    }

    @WrapWithCondition(method = "updateMouse", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V"), require = 1, allow = 1)
    private boolean modifyMouseRotationInput(ClientPlayerEntity instance, double cursorDeltaX, double cursorDeltaY) {
        MouseRotationEvent event = new MouseRotationEvent((float) cursorDeltaX, (float) cursorDeltaY);
        EventManager.callEvent(event);
        if (event.isCancelled()) return false;
        instance.changeLookDirection(event.getCursorDeltaX(), event.getCursorDeltaY());
        return false;
    }
}
