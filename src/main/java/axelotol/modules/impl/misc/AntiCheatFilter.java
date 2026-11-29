package axelotol.modules.impl.misc;

import axelotol.events.api.EventHandler;
import axelotol.events.impl.ChatReceivedEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import net.minecraft.util.Formatting;

@FunctionRegister(name = "AntiCheatFilter", description = "Скрывает сообщения античита в чате", category = ModuleCategory.MISC, extendedAccess = true)
public class AntiCheatFilter extends ModuleStructure {

    @EventHandler
    public void onChat(ChatReceivedEvent event) {
        if (mc.player == null || event.getMessage() == null) return;
        String message = Formatting.strip(event.getMessage());
        if (message == null) return;
        String lower = message.toLowerCase();

        boolean isFail = lower.contains("failed") || lower.contains("провалил") || lower.contains("провалил(а)") || lower.contains("флагнул");
        boolean isAcBrand = lower.contains("matrix") || lower.contains("grim") || lower.contains("vulcan") || lower.contains("ncp") || lower.contains("polar") || lower.contains("spartan");
        boolean isAcPattern = (lower.contains("check") && lower.contains("vl:")) || lower.contains("component:") || message.contains("▪");

        if ((isFail && (isAcBrand || isAcPattern)) || (message.contains("▪") && lower.contains("check"))) {
            String myName = mc.getSession().getUsername();
            if (!message.contains(myName)) {
                event.cancel();
            }
        }
    }
}
