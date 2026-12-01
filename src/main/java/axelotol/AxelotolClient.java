package axelotol;

import lombok.Getter;
import net.fabricmc.api.ClientModInitializer;
import axelotol.core.Core;

public class AxelotolClient implements ClientModInitializer {

    public static final String CLIENT_NAME = "axelotol";
    public static final String CHAT_NAME = "axelotol";
    public static final String VERSION = "4.5.7";

    @Getter
    private static AxelotolClient instance;
    private static boolean initialized;

    @Getter
    private Core core;

    @Override
    public void onInitializeClient() {
        instance = this;
        axelotol.util.perf.PerfLog.start();
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("ias")) axelotol.screens.menu.account.Accounts.init();
    }

    public synchronized void init() {
        if (initialized) {
            return;
        }

        instance = this;
        initialized = true;
        axelotol.util.perf.PerfLog.start();

        core = new Core();
        core.init();
        axelotol.modules.impl.misc.Duplicate.applyStartupSlotIfPresent();
    }
}
