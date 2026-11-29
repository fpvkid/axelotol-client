package axelotol.mixin;

import net.minecraft.client.gui.hud.ChatHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import axelotol.modules.impl.misc.BetterChat;

@Mixin(ChatHud.class)
public class BetterChatHudMixin {

    @ModifyConstant(method = {"addVisibleMessage", "addMessage(Lnet/minecraft/client/gui/hud/ChatHudLine;)V"}, constant = @Constant(intValue = 100), require = 0)
    private int axelotol$unlimitHistory(int original) {
        BetterChat mod = BetterChat.getInstance();
        if (mod != null && mod.isUnlimitedHistoryEnabled()) {
            return 16384;
        }
        return original;
    }
}
