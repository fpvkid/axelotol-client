package axelotol.mixin;

import net.minecraft.client.gui.hud.ChatHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChatHud.class)
public class ChatHudMixin {

    @org.spongepowered.asm.mixin.injection.Inject(method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V", at = @At("RETURN"))
    private void trackPrivateMessage(net.minecraft.text.Text message,
                                     net.minecraft.network.message.MessageSignatureData signature,
                                     net.minecraft.client.gui.hud.MessageIndicator indicator,
                                     org.spongepowered.asm.mixin.injection.callback.CallbackInfo info) {
        var lines = ((ChatHudAccessor) (Object) this).getMessages();
        if (signature == null && !lines.isEmpty()) axelotol.util.media.PrivateChat.added(lines.getFirst());
    }

    @org.spongepowered.asm.mixin.injection.Inject(method = "addMessage(Lnet/minecraft/text/Text;)V", at = @At("HEAD"), cancellable = true)
    private void onAddMessage(net.minecraft.text.Text message, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (message != null) {
            if (axelotol.util.panic.SelfDestructGuard.isActive() && axelotol.util.panic.SelfDestructController.isClientChatMessage(message.getString())) {
                ci.cancel();
                return;
            }
            axelotol.events.impl.ChatReceivedEvent event = new axelotol.events.impl.ChatReceivedEvent(message.getString());
            axelotol.events.api.EventManager.callEvent(event);
            if (event.isCancelled()) {
                ci.cancel();
            }
        }
    }
}
