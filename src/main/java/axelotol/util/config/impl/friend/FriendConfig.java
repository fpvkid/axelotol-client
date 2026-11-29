package axelotol.util.config.impl.friend;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import axelotol.util.config.storage.AxelotolPaths;
import axelotol.util.config.unit.JsonConfigUnit;
import axelotol.util.repository.friend.FriendUtils;

import java.util.ArrayList;
import java.util.List;

public final class FriendConfig extends JsonConfigUnit {

    private static FriendConfig instance;

    private FriendConfig() {
        super("friends", "Друзья", AxelotolPaths.data("friends.json"));
    }

    public static synchronized FriendConfig getInstance() {
        if (instance == null) {
            instance = new FriendConfig();
        }
        return instance;
    }

    @Override
    public JsonElement export() {
        JsonArray array = new JsonArray();
        for (String name : FriendUtils.getFriendNames()) {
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
        FriendUtils.setFriends(names);
    }

    @Override
    public boolean partOfProfile() {
        return false;
    }
}
