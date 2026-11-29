package axelotol.util;

import lombok.experimental.UtilityClass;
import axelotol.AxelotolClient;
import axelotol.modules.module.ModuleStructure;
import axelotol.util.modules.ModuleProvider;

@UtilityClass
public class Instance {
    private static volatile ModuleProvider cachedProvider;

    public <T extends ModuleStructure> T get(Class<T> clazz) {
        ModuleProvider provider = cachedProvider;
        if (provider != null) return provider.get(clazz);
        AxelotolClient client = AxelotolClient.getInstance();
        if (client == null) return null;
        var core = client.getCore();
        if (core == null) return null;
        cachedProvider = provider = core.getModuleProvider();
        if (provider == null) return null;
        return provider.get(clazz);
    }

    public <T extends ModuleStructure> T get(String module) {
        ModuleProvider provider = cachedProvider;
        if (provider != null) return provider.get(module);
        AxelotolClient client = AxelotolClient.getInstance();
        if (client == null) return null;
        var core = client.getCore();
        if (core == null) return null;
        cachedProvider = provider = core.getModuleProvider();
        if (provider == null) return null;
        return provider.get(module);
    }
}
