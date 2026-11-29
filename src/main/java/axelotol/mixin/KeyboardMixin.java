package axelotol.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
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
import axelotol.events.impl.KeyEvent;
import axelotol.screens.clickgui.ClickGui;
import axelotol.util.config.impl.bind.BindConfig;

import java.util.HashSet;
import java.util.Set;

@Mixin(Keyboard.class)
public class KeyboardMixin {

    @Final
    @Shadow
    private MinecraftClient client;

    @Shadow
    private boolean switchF3State;

    @Unique
    private final Set<Integer> consumedKeys = new HashSet<>();

    @Inject(method = "onKey", at = @At("HEAD"), cancellable = true)
    private void onKeyPress(long window, int action, KeyInput input, CallbackInfo ci) {
        if (input.key() == GLFW.GLFW_KEY_UNKNOWN || window != client.getWindow().getHandle()) return;
        boolean consumedRelease = action == GLFW.GLFW_RELEASE && consumedKeys.contains(input.key());
        if (action != GLFW.GLFW_REPEAT) consumedKeys.remove(input.key());

        if (axelotol.util.panic.SelfDestructGuard.isActive() && action == 1) {
            axelotol.modules.impl.misc.SelfDestruct selfDestruct = axelotol.modules.impl.misc.SelfDestruct.getInstance();
            int unlockKey = selfDestruct != null ? selfDestruct.unlockKey.getKey() : GLFW.GLFW_KEY_F8;
            if (input.key() == unlockKey) {
                axelotol.util.panic.SelfDestructController.getInstance().restore();
                ci.cancel();
                return;
            }
            return;
        }

        if (action == 1 && input.key() == BindConfig.getInstance().getBindKey() && canToggleClickGui()) {
            if (ClickGui.isOpen()) {
                if (ClickGui.INSTANCE.isClosing()) {
                    ClickGui.INSTANCE.openGui();
                } else {
                    ClickGui.INSTANCE.close();
                }
            } else {
                ClickGui.INSTANCE.openGui();
            }
            ci.cancel();
            return;
        } else if (ClickGui.INSTANCE.capturesInput() && client.currentScreen == null) {
            if (ClickGui.INSTANCE.onKeyPressed(action, input)) {
                ci.cancel();
            }
        }

        if (!ClickGui.INSTANCE.shouldBlockModuleBinds()) {
            KeyEvent event = new KeyEvent(client.currentScreen, InputUtil.Type.KEYSYM, input.key(), action, input.modifiers());
            EventManager.callEvent(event);
            if (action == GLFW.GLFW_PRESS && event.isCancelled()) consumedKeys.add(input.key());
        }
        if (consumedRelease || consumedKeys.contains(input.key())) {
            if (consumedRelease) KeyBinding.setKeyPressed(InputUtil.fromKeyCode(input), false);
            ci.cancel();
        }
    }

    @WrapOperation(
            method = "onKey",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/Screen;keyPressed(Lnet/minecraft/client/input/KeyInput;)Z")
    )
    private boolean clickGuiWrapKeyPressed(Screen screen, KeyInput input, Operation<Boolean> original) {
        if (ClickGui.INSTANCE.capturesInput()) {
            if (ClickGui.INSTANCE.onKeyPressed(GLFW.GLFW_PRESS, input)) {
                return true;
            }
        }
        return original.call(screen, input);
    }

    @Inject(method = "onChar", at = @At("HEAD"), cancellable = true)
    private void clickGuiCharTyped(long window, CharInput input, CallbackInfo ci) {
        if (window != client.getWindow().getHandle()) return;
        if (ClickGui.INSTANCE.capturesInput() && client.currentScreen == null) {
            if (ClickGui.INSTANCE.onCharTyped(input)) {
                ci.cancel();
            }
        }
    }

    @WrapOperation(
            method = "onChar",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/Screen;charTyped(Lnet/minecraft/client/input/CharInput;)Z")
    )
    private boolean clickGuiWrapCharTyped(Screen screen, CharInput input, Operation<Boolean> original) {
        if (ClickGui.INSTANCE.capturesInput()) {
            if (ClickGui.INSTANCE.onCharTyped(input)) {
                return true;
            }
        }
        return original.call(screen, input);
    }

    private boolean canToggleClickGui() {
        if (client.world == null || client.player == null) return false;
        return !ClickGui.isOpen() || !ClickGui.INSTANCE.isBinding();
    }
}
