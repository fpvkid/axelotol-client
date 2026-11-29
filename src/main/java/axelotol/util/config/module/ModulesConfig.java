package axelotol.util.config.module;

import com.google.gson.JsonElement;
import axelotol.util.config.storage.AxelotolPaths;
import axelotol.util.config.unit.JsonConfigUnit;

public final class ModulesConfig extends JsonConfigUnit {

    private static ModulesConfig instance;

    private final ModuleSerializer serializer = new ModuleSerializer();

    private ModulesConfig() {
        super("modules", "Модули и настройки", AxelotolPaths.activeConfig());
    }

    public static synchronized ModulesConfig getInstance() {
        if (instance == null) {
            instance = new ModulesConfig();
        }
        return instance;
    }

    public ModuleSerializer serializer() {
        return serializer;
    }

    @Override
    public JsonElement export() {
        return serializer.serialize();
    }

    @Override
    public void apply(JsonElement element) {
        serializer.deserialize(element);
    }

    @Override
    public void reset() {
        withLoading(serializer::reset);
        markDirty();
    }
}
