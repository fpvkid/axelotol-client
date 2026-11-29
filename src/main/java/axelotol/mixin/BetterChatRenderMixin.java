package axelotol.mixin;

import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.text.OrderedText;
import axelotol.modules.impl.misc.BetterChat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = {
        "net.minecraft.client.gui.hud.ChatHud$Hud",
        "net.minecraft.client.gui.hud.ChatHud$Interactable"
})
public class BetterChatRenderMixin {

    @Inject(method = "text(IFLnet/minecraft/text/OrderedText;)Z", at = @At("HEAD"), require = 0)
    private void axelotol$captureLine(int y, float opacity, OrderedText text,
                                    CallbackInfoReturnable<Boolean> info) {
        BetterChat mod = BetterChat.getInstance();
        if (mod == null) return;
        if (this instanceof ChatHud.Backend backend) {
            mod.beginLine(backend, y, opacity);
        }
    }

    @ModifyArg(
            method = "text",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/font/DrawnTextConsumer;text(Lnet/minecraft/client/font/Alignment;IILnet/minecraft/client/font/DrawnTextConsumer$Transformation;Lnet/minecraft/text/OrderedText;)V"
            ),
            index = 4,
            require = 0
    )
    private OrderedText axelotol$applyBetterChat(OrderedText text) {
        BetterChat mod = BetterChat.getInstance();
        if (mod == null) return text;
        return mod.decorate(text);
    }
}
