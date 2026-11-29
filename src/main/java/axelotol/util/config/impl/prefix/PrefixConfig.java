package axelotol.util.config.impl.prefix;

import axelotol.util.config.impl.client.ClientConfig;

public final class PrefixConfig {

    private static PrefixConfig instance;

    private PrefixConfig() {
    }

    public static synchronized PrefixConfig getInstance() {
        if (instance == null) {
            instance = new PrefixConfig();
        }
        return instance;
    }

    public String getPrefix() {
        return ClientConfig.getInstance().getPrefix();
    }

    public boolean setPrefix(String prefix) {
        return ClientConfig.getInstance().setPrefix(prefix);
    }

    public boolean setPrefixAndSave(String prefix) {
        if (!ClientConfig.getInstance().setPrefix(prefix)) {
            return false;
        }
        return ClientConfig.getInstance().save();
    }

    public void save() {
        ClientConfig.getInstance().save();
    }

    public void load() {
        ClientConfig.getInstance().load();
    }
}
