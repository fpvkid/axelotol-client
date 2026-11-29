package axelotol.modules.impl.misc;

import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.util.Instance;

@FunctionRegister(name = "DiscordRPC", category = ModuleCategory.MISC, description = "Показывает активность клиента в Discord", enabledByDefault = true)
public class DiscordPresence extends ModuleStructure {
    public static DiscordPresence getInstance() {
        return Instance.get(DiscordPresence.class);
    }

    public DiscordPresence() {
        super();
    }

    @Override
    public void setState(boolean state) {
        boolean changed = state != isState();
        super.setState(state);
        if (!changed) {
            return;
        }
        if (state) {
            startService();
        } else {
            axelotol.util.discord.DiscordRPC.getInstance().stop();
        }
    }

    @Override
    public void activate() {
        startService();
    }

    @Override
    public void deactivate() {
        axelotol.util.discord.DiscordRPC.getInstance().stop();
    }

    public void startService() {
        axelotol.util.discord.DiscordRPC.getInstance().start();
    }
}
