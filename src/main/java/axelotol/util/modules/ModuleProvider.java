package axelotol.util.modules;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import axelotol.modules.module.ModuleStructure;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ModuleProvider {
    List<ModuleStructure> moduleStructures;
    Map<Class<? extends ModuleStructure>, ModuleStructure> moduleMap;
    Map<String, ModuleStructure> nameMap;

    public ModuleProvider(List<ModuleStructure> moduleStructures) {
        this.moduleStructures = moduleStructures;
        this.moduleMap = new HashMap<>(moduleStructures.size() * 2);
        this.nameMap = new HashMap<>(moduleStructures.size() * 2);
        for (ModuleStructure module : moduleStructures) {
            moduleMap.put(module.getClass(), module);
            nameMap.put(module.getName().toLowerCase(Locale.ROOT), module);
            if (module.getRawName() != null) {
                nameMap.put(module.getRawName().toLowerCase(Locale.ROOT), module);
            }
        }
    }

    @SuppressWarnings("unchecked")
    public <T extends ModuleStructure> T get(final String name) {
        if (name == null) return null;
        return (T) nameMap.get(name.toLowerCase(Locale.ROOT));
    }

    @SuppressWarnings("unchecked")
    public <T extends ModuleStructure> T get(final Class<T> clazz) {
        return (T) moduleMap.get(clazz);
    }
}
