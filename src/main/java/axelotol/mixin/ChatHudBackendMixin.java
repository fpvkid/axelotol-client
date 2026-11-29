package axelotol.mixin;

import net.minecraft.text.OrderedText;
import axelotol.cmd.ChatPrefixAnimator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(targets = {
        "net.minecraft.client.gui.hud.ChatHud$Hud",
        "net.minecraft.client.gui.hud.ChatHud$Interactable"
})
public class ChatHudBackendMixin {

    @ModifyArg(
            method = "text",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/font/DrawnTextConsumer;text(Lnet/minecraft/client/font/Alignment;IILnet/minecraft/client/font/DrawnTextConsumer$Transformation;Lnet/minecraft/text/OrderedText;)V"
            ),
            index = 4
    )
    private OrderedText axelotol$animatePrefixAtDraw(OrderedText text) {
        return ChatPrefixAnimator.apply(text);
    }
}
