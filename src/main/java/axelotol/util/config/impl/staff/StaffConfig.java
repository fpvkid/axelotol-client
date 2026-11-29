package axelotol.util.config.impl.staff;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import axelotol.util.config.storage.AxelotolPaths;
import axelotol.util.config.unit.JsonConfigUnit;
import axelotol.util.repository.staff.StaffUtils;

import java.util.ArrayList;
import java.util.List;

public final class StaffConfig extends JsonConfigUnit {

    private static StaffConfig instance;

    private StaffConfig() {
        super("staff", "Персонал", AxelotolPaths.data("staff.json"));
    }

    public static synchronized StaffConfig getInstance() {
        if (instance == null) {
            instance = new StaffConfig();
        }
        return instance;
    }

    @Override
    public JsonElement export() {
        JsonArray array = new JsonArray();
        for (String name : StaffUtils.getStaffNames()) {
            if (name != null && !name.isBlank()) {
                array.add(name);
            }
        }
        return array;
    }

    @Override
    public void apply(JsonElement element) {
        if (element == null || !element.isJsonArray()) {
            return;
        }
        List<String> names = new ArrayList<>();
        for (JsonElement entry : element.getAsJsonArray()) {
            if (entry.isJsonPrimitive()) {
                String name = entry.getAsString();
                if (!name.isBlank() && !names.contains(name)) {
                    names.add(name);
                }
            }
        }
        StaffUtils.setStaff(names);
    }

    @Override
    public boolean partOfProfile() {
        return false;
    }
}
