package axelotol.util.config.impl.bind;

import axelotol.util.config.impl.client.ClientConfig;

public final class BindConfig {

    private static BindConfig instance;

    private BindConfig() {
    }

    public static synchronized BindConfig getInstance() {
        if (instance == null) {
            instance = new BindConfig();
        }
        return instance;
    }

    public int getBindKey() {
        return ClientConfig.getInstance().getGuiKey();
    }

    public void setKey(int key) {
        ClientConfig.getInstance().setGuiKey(key);
    }

    public void setKeyAndSave(int key) {
        ClientConfig.getInstance().setGuiKey(key);
        ClientConfig.getInstance().save();
    }

    public void save() {
        ClientConfig.getInstance().save();
    }

    public void load() {
        ClientConfig.getInstance().load();
    }
}
