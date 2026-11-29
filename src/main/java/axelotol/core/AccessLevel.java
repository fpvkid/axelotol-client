package axelotol.core;

import axelotol.AxelotolClient;
import axelotol.modules.module.ModuleRepository;
import axelotol.modules.module.ModuleStructure;
import axelotol.util.config.impl.client.ClientConfig;

import java.util.Locale;

public final class AccessLevel {
    private static final String UNLOCK_KEYWORD = "root";

    private AccessLevel() {
    }

    public static boolean isExtended() {
        ClientConfig config = config();
        return config != null && config.isExtendedAccess();
    }

    public static boolean matchesKeyword(String query) {
        return query != null && UNLOCK_KEYWORD.equals(query.trim().toLowerCase(Locale.ROOT));
    }

    public static boolean grant() {
        ClientConfig config = config();
        if (config == null || config.isExtendedAccess()) return false;
        config.setExtendedAccess(true);
        return true;
    }

    public static boolean revoke() {
        ClientConfig config = config();
        if (config == null || !config.isExtendedAccess()) return false;
        config.setExtendedAccess(false);
        disableRestrictedModules();
        axelotol.modules.impl.misc.SelfDestruct sd = axelotol.modules.impl.misc.SelfDestruct.getInstance();
        if (sd != null && sd.freeIdea.isValue()) {
            sd.freeIdea.setValue(false);
        }
        return true;
    }

    public static boolean isVisible(ModuleStructure module) {
        return module != null && (!module.isExtendedAccess() || isExtended());
    }

    private static ClientConfig config() {
        try {
            return ClientConfig.getInstance();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void disableRestrictedModules() {
        ModuleRepository repository = repository();
        if (repository == null) return;
        for (ModuleStructure module : repository.allModules()) {
            if (module.isExtendedAccess() && module.isState()) {
                module.setState(false);
            }
        }
    }

    private static ModuleRepository repository() {
        AxelotolClient client = AxelotolClient.getInstance();
        if (client == null || client.getCore() == null) return null;
        return client.getCore().getModuleRepository();
    }
}
