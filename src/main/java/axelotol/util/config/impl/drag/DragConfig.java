package axelotol.util.config.impl.drag;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import axelotol.AxelotolClient;
import axelotol.screens.hud.Anchor;
import axelotol.screens.hud.HudElement;
import axelotol.screens.hud.HudManager;
import axelotol.screens.hud.Hotbar;
import axelotol.util.config.storage.JsonStore;
import axelotol.util.config.storage.AxelotolPaths;
import axelotol.util.config.storage.StorageLog;
import axelotol.util.config.unit.JsonConfigUnit;
import java.util.Map;

public final class DragConfig extends JsonConfigUnit {

    private static DragConfig instance;
    private static final Map<String, Position> LOWER = Map.of(
            "ArmorHud", new Position(Anchor.BOTTOM, 0f, 48f),
            "OffHand", new Position(Anchor.BOTTOM, -85f, 48f));
    private static final Map<String, Position> OLD = Map.of(
            "Coords", new Position(Anchor.TOP_LEFT, 16f, 34f),
            "Staff", new Position(Anchor.TOP_LEFT, 16f, 40f),
            "FriendOnline", new Position(Anchor.TOP_LEFT, 16f, 100f),
            "Party", new Position(Anchor.TOP_LEFT, 16f, 160f),
            "CoolDowns", new Position(Anchor.BOTTOM_RIGHT, 20f, 80f),
            "OffHand", new Position(Anchor.BOTTOM, -85f, 48f));
    private static final Map<String, Position> LARGE = Map.of(
            "Coords", new Position(Anchor.TOP_LEFT, 16f, 68f),
            "Staff", new Position(Anchor.TOP_LEFT, 16f, 134f),
            "FriendOnline", new Position(Anchor.TOP_LEFT, 16f, 194f),
            "Party", new Position(Anchor.TOP_LEFT, 16f, 254f),
            "CoolDowns", new Position(Anchor.BOTTOM_RIGHT, 20f, 112f),
            "OffHand", new Position(Anchor.BOTTOM, -112f, 48f));
    private static final Map<String, Position> PREVIOUS = Map.of(
            "MediaPlayer", new Position(Anchor.BOTTOM_LEFT, 20, 90),
            "CoolDowns", new Position(Anchor.BOTTOM_RIGHT, 20, 105),
            "HotKeys", new Position(Anchor.TOP_RIGHT, 20, 20),
            "Potions", new Position(Anchor.TOP_RIGHT, 20, 110),
            "Staff", new Position(Anchor.TOP_LEFT, 16, 82),
            "TargetHud", new Position(Anchor.CENTER, 0, 70));
    private record Position(Anchor anchor, float offX, float offY) {}

    private DragConfig() {
        super("hud", "Позиции HUD", AxelotolPaths.data("hud.json"));
    }

    public static synchronized DragConfig getInstance() {
        if (instance == null) {
            instance = new DragConfig();
        }
        return instance;
    }

    @Override
    public JsonElement export() {
        HudManager manager = hudManager();
        if (manager == null || !manager.isInitialized()) {
            return null;
        }
        JsonObject root = new JsonObject();
        root.addProperty("layoutVersion", 5);
        for (HudElement element : manager.getElements()) {
            if (element == null || element.getName() == null) {
                continue;
            }
            JsonObject entry = new JsonObject();
            entry.addProperty("anchor", element.anchor().name());
            entry.addProperty("offX", element.offsetX());
            entry.addProperty("offY", element.offsetY());
            entry.addProperty("x", element.getX());
            entry.addProperty("y", element.getY());
            entry.addProperty("height", element.getHeight());
            entry.addProperty("scale", element.scale());
            entry.addProperty("opacity", element.opacity());
            root.add(element.getName(), entry);
        }
        return root;
    }

    @Override
    public void apply(JsonElement element) {
        if (element == null || !element.isJsonObject()) {
            return;
        }
        HudManager manager = hudManager();
        if (manager == null) {
            StorageLog.warn("hud: HudManager недоступен, позиции не применены");
            return;
        }
        JsonObject root = element.getAsJsonObject();
        int version = JsonStore.optInt(root, "layoutVersion", 1);
        for (HudElement hudElement : manager.getElements()) {
            if (hudElement == null || hudElement.getName() == null) {
                continue;
            }
            JsonObject entry = JsonStore.optObject(root, hudElement.getName());
            if (entry == null) {
                continue;
            }
            restore(hudElement, entry, version);
        }
    }

    static void restore(HudElement element, JsonObject entry, int version) {
        boolean reset = legacy(element.getName(), entry, version);
        if (reset) element.resetLayout();
        element.scale(JsonStore.optFloat(entry, "scale", 1f));
        if (!reset) {
            element.anchor(Anchor.byName(JsonStore.optString(entry, "anchor", null), element.anchor()));
            if (entry.has("offX") && entry.has("offY")) {
                float offY = JsonStore.optFloat(entry, "offY", element.offsetY());
                if (!(element instanceof Hotbar)) offY = element.anchor().resizeY(offY,
                        JsonStore.optInt(entry, "height", element.getHeight()), element.getHeight());
                element.setOffset(JsonStore.optFloat(entry, "offX", element.offsetX()), offY);
            } else {
                element.setX(JsonStore.optInt(entry, "x", element.getX()));
                element.setY(JsonStore.optInt(entry, "y", element.getY()));
            }
        }
        element.opacity(JsonStore.optFloat(entry, "opacity", 1f));
    }

    @Override
    public void reset() {
        HudManager manager = hudManager();
        if (manager != null) {
            for (HudElement element : manager.getElements()) {
                if (element != null) {
                    element.resetLayout();
                }
            }
        }
        markDirty();
    }

    static boolean legacy(String name, JsonObject entry, int version) {
        if (version >= 5) return false;
        Position position = (version == 4 ? PREVIOUS : version == 3 ? LOWER : version == 2 ? LARGE : OLD).get(name);
        float offY = JsonStore.optFloat(entry, "offY", Float.NaN);
        if (version == 3 && "ArmorHud".equals(name) && entry.has("height")) {
            offY += JsonStore.optInt(entry, "height", 15) - 15f;
        }
        return position != null && position.anchor().name().equals(JsonStore.optString(entry, "anchor", ""))
                && JsonStore.optFloat(entry, "offX", Float.NaN) == position.offX()
                && offY == position.offY();
    }

    private static HudManager hudManager() {
        AxelotolClient client = AxelotolClient.getInstance();
        if (client == null || client.getCore() == null) {
            return null;
        }
        return client.getCore().getHudManager();
    }
}
