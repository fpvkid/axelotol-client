package axelotol.util.config.impl.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import axelotol.cmd.CommandManager;
import axelotol.util.config.storage.JsonStore;
import axelotol.util.config.storage.AxelotolPaths;
import axelotol.util.config.unit.JsonConfigUnit;
import org.lwjgl.glfw.GLFW;

public final class ClientConfig extends JsonConfigUnit {

    public static final String DEFAULT_PREFIX = ".";
    public static final int DEFAULT_GUI_KEY = GLFW.GLFW_KEY_RIGHT_SHIFT;

    private static ClientConfig instance;

    private String prefix = DEFAULT_PREFIX;
    private int guiKey = DEFAULT_GUI_KEY;
    private boolean verboseStorage;
    private boolean extendedAccess;
    private boolean languageChosen;
    private boolean tutorialSeen;
    private boolean reducedMotion;
    private boolean guiBlur = true;
    private boolean hudBlur = true;
    private boolean shadows = true;
    private String activeProfile = "";
    private long lastLaunchTime;
    private int launchCount;
    private transient boolean firstLaunchSession;
    private transient boolean returnAfterWeekSession;
    private transient boolean launchSessionInitialized;

    private ClientConfig() {
        super("client", "Общие настройки клиента", AxelotolPaths.data("client.json"));
    }

    public static synchronized ClientConfig getInstance() {
        if (instance == null) {
            instance = new ClientConfig();
        }
        return instance;
    }

    public String getPrefix() {
        return prefix;
    }

    public boolean setPrefix(String value) {
        if (value == null) {
            return false;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty() || trimmed.length() > 4 || trimmed.contains(" ")) {
            return false;
        }
        if (trimmed.equals(prefix)) {
            return true;
        }
        prefix = trimmed;
        markDirty();
        CommandManager manager = CommandManager.getInstance();
        if (manager != null) {
            manager.setPrefix(trimmed);
        }
        return true;
    }

    public int getGuiKey() {
        return guiKey;
    }

    public void setGuiKey(int key) {
        if (guiKey != key) {
            guiKey = key;
            markDirty();
        }
    }

    public boolean isVerboseStorage() {
        return verboseStorage;
    }

    public void setVerboseStorage(boolean value) {
        if (verboseStorage != value) {
            verboseStorage = value;
            markDirty();
        }
    }

    public String getActiveProfile() {
        return activeProfile == null ? "" : activeProfile;
    }

    public void setActiveProfile(String value) {
        String next = value == null ? "" : value.trim();
        if (!next.equals(activeProfile)) {
            activeProfile = next;
            markDirty();
            save();
        }
    }

    public boolean isExtendedAccess() {
        return extendedAccess;
    }

    public String getLanguage() {
        return axelotol.util.lang.Language.active().label();
    }

    public void setLanguage(String value) {
        if (value == null || value.equalsIgnoreCase(getLanguage())) {
            return;
        }
        axelotol.util.lang.Language.select(value);
        markDirty();
        save();
    }

    public void setExtendedAccess(boolean value) {
        if (extendedAccess != value) {
            extendedAccess = value;
            markDirty();
            save();
        }
    }

    public boolean isLanguageChosen() {
        return languageChosen;
    }

    public boolean isTutorialSeen() {
        return tutorialSeen;
    }

    public void setTutorialSeen(boolean value) {
        if (tutorialSeen != value) {
            tutorialSeen = value;
            markDirty();
            save();
        }
    }

    public boolean isReducedMotion() {
        return reducedMotion;
    }

    public void setReducedMotion(boolean value) {
        if (reducedMotion == value) return;
        reducedMotion = value;
        markDirty();
        save();
        syncOptimizer();
    }

    public boolean isGuiBlur() {
        return guiBlur;
    }

    public void setGuiBlur(boolean value) {
        if (guiBlur == value) return;
        guiBlur = value;
        markDirty();
        save();
        syncOptimizer();
    }

    public boolean isHudBlur() {
        return hudBlur;
    }

    public void setHudBlur(boolean value) {
        if (hudBlur == value) return;
        hudBlur = value;
        markDirty();
        save();
        syncOptimizer();
    }

    public boolean isShadows() {
        return shadows;
    }

    public void setShadows(boolean value) {
        if (shadows == value) return;
        shadows = value;
        markDirty();
        save();
        syncOptimizer();
    }

    private void syncOptimizer() {
        axelotol.modules.impl.render.Optimizer opt = axelotol.modules.impl.render.Optimizer.getInstance();
        if (opt != null) opt.sync();
    }

    public void setLanguageChosen(boolean languageChosen) {
        if (this.languageChosen != languageChosen) {
            this.languageChosen = languageChosen;
            markDirty();
            save();
        }
    }

    public synchronized void recordLaunchSession() {
        if (launchSessionInitialized) return;
        launchSessionInitialized = true;
        long now = System.currentTimeMillis();
        if (lastLaunchTime <= 0L || launchCount == 0) {
            firstLaunchSession = true;
        } else if (now - lastLaunchTime > 7L * 24L * 60L * 60L * 1000L) {
            returnAfterWeekSession = true;
        }
        lastLaunchTime = now;
        launchCount++;
        markDirty();
        save();
    }

    public boolean isFirstLaunchSession() {
        if (!launchSessionInitialized) recordLaunchSession();
        return firstLaunchSession;
    }

    public boolean isReturnAfterWeekSession() {
        if (!launchSessionInitialized) recordLaunchSession();
        return returnAfterWeekSession;
    }

    @Override
    public JsonElement export() {
        JsonObject root = new JsonObject();
        root.addProperty("prefix", prefix);
        root.addProperty("guiKey", guiKey);
        root.addProperty("verboseStorage", verboseStorage);
        root.addProperty("extendedAccess", extendedAccess);
        root.addProperty("languageChosen", languageChosen);
        root.addProperty("tutorialSeen", tutorialSeen);
        root.addProperty("reducedMotion", reducedMotion);
        root.addProperty("guiBlur", guiBlur);
        root.addProperty("hudBlur", hudBlur);
        root.addProperty("shadows", shadows);
        root.addProperty("activeProfile", getActiveProfile());
        root.addProperty("language", getLanguage());
        root.addProperty("lastLaunchTime", lastLaunchTime);
        root.addProperty("launchCount", launchCount);
        return root;
    }

    @Override
    public void apply(JsonElement element) {
        if (element == null || !element.isJsonObject()) {
            return;
        }
        JsonObject root = element.getAsJsonObject();
        String loadedPrefix = JsonStore.optString(root, "prefix", prefix);
        if (loadedPrefix != null && !loadedPrefix.isBlank()) {
            prefix = loadedPrefix.trim();
        }
        guiKey = JsonStore.optInt(root, "guiKey", guiKey);
        verboseStorage = JsonStore.optBoolean(root, "verboseStorage", verboseStorage);
        extendedAccess = JsonStore.optBoolean(root, "extendedAccess", extendedAccess);
        languageChosen = JsonStore.optBoolean(root, "languageChosen", languageChosen);
        tutorialSeen = JsonStore.optBoolean(root, "tutorialSeen", tutorialSeen);
        reducedMotion = JsonStore.optBoolean(root, "reducedMotion", reducedMotion);
        guiBlur = JsonStore.optBoolean(root, "guiBlur", guiBlur);
        hudBlur = JsonStore.optBoolean(root, "hudBlur", hudBlur);
        shadows = JsonStore.optBoolean(root, "shadows", shadows);
        activeProfile = JsonStore.optString(root, "activeProfile", getActiveProfile());
        lastLaunchTime = JsonStore.optLong(root, "lastLaunchTime", 0L);
        launchCount = JsonStore.optInt(root, "launchCount", 0);
        axelotol.util.lang.Language.select(JsonStore.optString(root, "language", getLanguage()));
        CommandManager manager = CommandManager.getInstance();
        if (manager != null) {
            manager.setPrefix(prefix);
        }
    }

    @Override
    public void reset() {
        setPrefix(DEFAULT_PREFIX);
        setGuiKey(DEFAULT_GUI_KEY);
        setVerboseStorage(false);
        setReducedMotion(false);
        setGuiBlur(true);
        setHudBlur(true);
        setShadows(true);
        setActiveProfile("");
        markDirty();
    }

    @Override
    public boolean partOfProfile() {
        return false;
    }
}
