package axelotol.screens.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import axelotol.events.impl.PacketEvent;
import axelotol.modules.impl.render.Hud;
import axelotol.util.config.impl.drag.DragConfig;

import java.util.ArrayList;
import java.util.List;

public class HudManager {

    private final List<HudElement> elements = new ArrayList<>(16);
    private final List<HudElement> enabledElementsCache = new ArrayList<>(16);
    private final List<HudElement> disabledElementsCache = new ArrayList<>(16);
    private boolean initialized = false;
    private Hud cachedHud;
    private long lastHudCheck = 0;
    private Hud listHud;
    private int listRevision = -1;
    private int listElementCount = -1;
    private boolean listHolyTntState = false;

    private static boolean isChatEditMode() {
        return MinecraftClient.getInstance().currentScreen instanceof ChatScreen;
    }

    public void initElements() {
        if (initialized) return;

        register(new Watermark());
        register(new TargetHud());
        register(new HotKeys());
        register(new Potions());
        register(new Staff());
        register(new FriendOnline());
        register(new ArmorHud());
        register(new OffHand());
        register(new Hotbar());
        register(new EnchantsHud());
        register(new MediaPlayer());
        register(new Keystrokes());
        register(new CoolDowns());
        register(new Coords());
        register(new Compass());
        register(new SessionHud());
        register(new Inventory());
        register(new Notifications());
        register(new StatusBar());
        register(new HolyTntAlert());

        initialized = true;

        DragConfig.getInstance().load();
    }

    public void register(HudElement element) {
        elements.add(element);
    }

    public void onPacket(PacketEvent e) {
        for (int i = 0, size = elements.size(); i < size; i++) {
            elements.get(i).onPacket(e);
        }
    }

    public void render(DrawContext context, float tickDelta, int mouseX, int mouseY) {
        if (axelotol.util.panic.SelfDestructGuard.shouldSuppressHud()) {
            return;
        }

        Hud hud = getHudInstance();
        if (hud == null || !hud.isState()) return;

        List<HudElement> renderList = getRenderElements(hud);
        for (int i = 0, size = renderList.size(); i < size; i++) {
            renderList.get(i).render(context, tickDelta);
        }
    }

    public void tick() {
        Hud hud = getHudInstance();
        axelotol.util.desktop.DesktopMessages.get().tick(hud);
        if (hud == null) return;

        refreshLists(hud);

        for (int i = 0, size = disabledElementsCache.size(); i < size; i++) {
            if (disabledElementsCache.get(i) instanceof AbstractHudElement abs) {
                abs.stopAnimation();
            }
        }

        for (int i = 0, size = enabledElementsCache.size(); i < size; i++) {
            enabledElementsCache.get(i).tick();
        }
    }

    private List<HudElement> getRenderElements(Hud hud) {
        return getEnabledElements(hud);
    }

    private Hud getHudInstance() {
        long now = System.currentTimeMillis();
        if (cachedHud == null || now - lastHudCheck > 5000) {
            cachedHud = Hud.getInstance();
            lastHudCheck = now;
        }
        return cachedHud;
    }

    private void refreshLists(Hud hud) {
        int revision = hud.interfaceSettings.getRevision();
        int count = elements.size();
        boolean holyTntState = hud.holyTntAlert != null && hud.holyTntAlert.isValue();
        if (hud == listHud && revision == listRevision && count == listElementCount && holyTntState == listHolyTntState) return;

        listHud = hud;
        listRevision = revision;
        listElementCount = count;
        listHolyTntState = holyTntState;
        enabledElementsCache.clear();
        disabledElementsCache.clear();
        for (int i = 0; i < count; i++) {
            HudElement element = elements.get(i);
            if (element instanceof ScriptWidget) {
                if (element.isEnabled()) enabledElementsCache.add(element);
                else disabledElementsCache.add(element);
                continue;
            }
            if (element instanceof HolyTntAlert) {
                if (holyTntState) enabledElementsCache.add(element);
                else disabledElementsCache.add(element);
                continue;
            }
            if (hud.interfaceSettings.isSelected(element.getName())) {
                enabledElementsCache.add(element);
            } else {
                disabledElementsCache.add(element);
            }
        }
    }

    private List<HudElement> getEnabledElements(Hud hud) {
        refreshLists(hud);
        return enabledElementsCache;
    }

    public HudElement getElementAt(double mouseX, double mouseY) {
        Hud hud = getHudInstance();
        if (hud == null) return null;

        boolean chatEdit = isChatEditMode();
        List<HudElement> renderList = getRenderElements(hud);
        for (int i = renderList.size() - 1; i >= 0; i--) {
            HudElement element = renderList.get(i);
            if (!chatEdit && !element.visible()) continue;
            if (element.hitTest(mouseX, mouseY)) {
                return element;
            }
        }
        return null;
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        Hud hud = getHudInstance();
        if (hud == null) return false;

        List<HudElement> renderList = getRenderElements(hud);
        for (int i = 0, size = renderList.size(); i < size; i++) {
            if (renderList.get(i).mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
        }
        return false;
    }

    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        Hud hud = getHudInstance();
        if (hud == null) return false;

        List<HudElement> renderList = getRenderElements(hud);
        for (int i = 0, size = renderList.size(); i < size; i++) {
            if (renderList.get(i).mouseReleased(mouseX, mouseY, button)) {
                return true;
            }
        }
        return false;
    }

    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        Hud hud = getHudInstance();
        if (hud == null) return false;

        List<HudElement> renderList = getRenderElements(hud);
        for (int i = 0, size = renderList.size(); i < size; i++) {
            if (renderList.get(i).mouseDragged(mouseX, mouseY, button, deltaX, deltaY)) {
                return true;
            }
        }
        return false;
    }

    public void saveConfig() {
        DragConfig.getInstance().markDirty();
    }

    public void loadConfig() {
        DragConfig.getInstance().load();
    }

    public List<HudElement> getElements() {
        return elements;
    }

    public List<HudElement> getEnabledElements() {
        Hud hud = getHudInstance();
        if (hud == null) return List.of();
        return getEnabledElements(hud);
    }

    public List<HudElement> getInteractionElements() {
        Hud hud = getHudInstance();
        if (hud == null) return List.of();
        return getRenderElements(hud);
    }

    public boolean isInitialized() {
        return initialized;
    }
}
