package axelotol.util.config.impl.bind;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import axelotol.util.config.storage.JsonStore;
import axelotol.util.config.storage.AxelotolPaths;
import axelotol.util.config.unit.JsonConfigUnit;

import java.util.HashSet;
import java.util.Set;

public final class GuiConfig extends JsonConfigUnit {

    private static GuiConfig instance;

    private final Set<String> favorites = new HashSet<>();

    private String category = "";
    private String selectedModule = "";
    private String view = "MODULES";
    private boolean favoritesOnly;

    private GuiConfig() {
        super("clickgui", "Состояние ClickGUI", AxelotolPaths.data("clickgui.json"));
        load();
    }

    public static synchronized GuiConfig getInstance() {
        if (instance == null) {
            instance = new GuiConfig();
        }
        return instance;
    }

    public boolean isFavorite(String moduleName) {
        return moduleName != null && favorites.contains(moduleName);
    }

    public void setFavorite(String moduleName, boolean favorite) {
        if (moduleName == null) {
            return;
        }
        boolean changed = favorite ? favorites.add(moduleName) : favorites.remove(moduleName);
        if (changed) {
            markDirty();
        }
    }

    public Set<String> favorites() {
        return favorites;
    }

    public String category() {
        return category;
    }

    public void setCategory(String category) {
        String value = category == null ? "" : category;
        if (!value.equals(this.category)) {
            this.category = value;
            markDirty();
        }
    }

    public String selectedModule() {
        return selectedModule;
    }

    public void setSelectedModule(String selectedModule) {
        String value = selectedModule == null ? "" : selectedModule;
        if (!value.equals(this.selectedModule)) {
            this.selectedModule = value;
            markDirty();
        }
    }

    public String view() {
        return view;
    }

    public void setView(String view) {
        String value = view == null ? "MODULES" : view;
        if (!value.equals(this.view)) {
            this.view = value;
            markDirty();
        }
    }

    public boolean isFavoritesOnly() {
        return favoritesOnly;
    }

    public void setFavoritesOnly(boolean favoritesOnly) {
        if (this.favoritesOnly != favoritesOnly) {
            this.favoritesOnly = favoritesOnly;
            markDirty();
        }
    }

    @Override
    public JsonElement export() {
        JsonObject root = new JsonObject();
        JsonArray favoriteArray = new JsonArray();
        for (String favorite : favorites) {
            favoriteArray.add(favorite);
        }
        root.add("favorites", favoriteArray);
        root.addProperty("category", category);
        root.addProperty("selectedModule", selectedModule);
        root.addProperty("view", view);
        root.addProperty("favoritesOnly", favoritesOnly);
        return root;
    }

    @Override
    public void apply(JsonElement element) {
        if (element == null || !element.isJsonObject()) {
            return;
        }
        JsonObject root = element.getAsJsonObject();
        favorites.clear();
        JsonArray favoriteArray = JsonStore.optArray(root, "favorites");
        if (favoriteArray != null) {
            for (JsonElement entry : favoriteArray) {
                if (entry.isJsonPrimitive()) {
                    favorites.add(entry.getAsString());
                }
            }
        }
        category = JsonStore.optString(root, "category", "");
        selectedModule = JsonStore.optString(root, "selectedModule", "");
        view = JsonStore.optString(root, "view", "MODULES");
        favoritesOnly = JsonStore.optBoolean(root, "favoritesOnly", false);
    }

    @Override
    public void reset() {
        favorites.clear();
        category = "";
        selectedModule = "";
        view = "MODULES";
        favoritesOnly = false;
        markDirty();
    }
}
