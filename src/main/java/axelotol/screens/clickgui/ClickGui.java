package axelotol.screens.clickgui;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import axelotol.AxelotolClient;
import axelotol.modules.impl.render.Hud;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.screens.clickgui.impl.preview.SettingPreview;
import axelotol.screens.clickgui.impl.preview.SettingPreviews;
import axelotol.screens.clickgui.impl.v2.CategoryStyle;
import axelotol.screens.clickgui.impl.v2.ClientManagerPanel;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.screens.clickgui.impl.v2.ModuleBindOverlay;
import axelotol.screens.clickgui.impl.v2.ModuleRow;
import axelotol.screens.clickgui.impl.v2.SearchField;
import axelotol.screens.clickgui.impl.v2.MacrosPage;
import axelotol.screens.clickgui.impl.v2.ThemePage;
import axelotol.screens.clickgui.impl.v2.WaypointsPage;
import axelotol.screens.hud.NotificationCenter;
import axelotol.screens.menu.Brand;
import axelotol.util.IMinecraft;
import axelotol.util.animations.Direction;
import axelotol.util.animations.GuiAnimation;
import axelotol.util.config.ConfigSystem;
import axelotol.util.config.impl.bind.GuiConfig;
import axelotol.util.lang.Lang;
import axelotol.util.render.Render2D;
import axelotol.util.render.icon.Icon;
import axelotol.util.render.item.ItemRender;
import net.minecraft.item.ItemStack;
import axelotol.util.theme.Palette;
import axelotol.util.theme.ThemePresets;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ClickGui extends Screen implements IMinecraft {

    private static final int FIXED_GUI_SCALE = 2;
    private static final int DIM_ALPHA = 96;
    private static final long TOOLTIP_DELAY_MS = 240L;

    private static final ModuleCategory[] CATEGORIES = {
            ModuleCategory.COMBAT, ModuleCategory.PVE, ModuleCategory.MOVEMENT, ModuleCategory.RENDER,
            ModuleCategory.PLAYER, ModuleCategory.MISC
    };
    private static final ModuleCategory[] COSMETIC_CATEGORIES = {
            ModuleCategory.CAPES, ModuleCategory.KNIVES, ModuleCategory.ACCESSORIES, ModuleCategory.PETS
    };
    private static final ModuleCategory[] UTILS = {ModuleCategory.THEME, ModuleCategory.MACROS, ModuleCategory.WAYPOINTS};
    private static final int TAB_COUNT = CATEGORIES.length;
    private static final int FAV_ROW = TAB_COUNT;
    private static final int HEAD_ROW = FAV_ROW + 1;
    private static final int UTIL_ROW = HEAD_ROW + 1;
    private static final int COSMETICS_HEAD_ROW = UTIL_ROW + UTILS.length;
    private static final int COSMETIC_ROW = COSMETICS_HEAD_ROW + 1;
    private static final int RAIL_COUNT = COSMETIC_ROW + COSMETIC_CATEGORIES.length;
    private static final float HEAD_SCALE = 0.72f;

    private static final String[] VIEW_KEYS = {"view.modules", "view.manager"};
    private static final Icon[] VIEW_ICONS = {Icon.GRID, Icon.DASHBOARD};

    private enum View {
        MODULES, MANAGER
    }

    public static ClickGui INSTANCE = new ClickGui();
    public static boolean preservingRemoved = false;

    private final Map<ModuleStructure, ModuleRow> rows = new LinkedHashMap<>();
    private final List<ModuleRow> visible = new ArrayList<>();

    private final SearchField search = new SearchField();
    private final ClientManagerPanel manager;
    private final boolean demo;
    private GuiLayout demoLayout;
    private int demoPage = -1;
    private int demoTip = -1;
    private final Spring demoX = new Spring(300f, 10f), demoY = new Spring(160f, 10f), demoZoom = new Spring(0f, 10f);
    private final ModuleBindOverlay bindOverlay = new ModuleBindOverlay();
    private final ThemePage themePage = new ThemePage();
    private final MacrosPage macrosPage = new MacrosPage();
    private final WaypointsPage waypointsPage = new WaypointsPage();
    private final GuiAnimation openAnim = new GuiAnimation();

    private final Spring viewSwap = new Spring(1f, 24f);
    private final Spring tooltipAnim = new Spring(0f, 20f);
    private final Spring gridReveal = new Spring(1f, 24f);
    private final Spring[] viewHover = new Spring[VIEW_ICONS.length];
    private final Spring viewLead = new Spring(0f, 26f);
    private final Spring viewTail = new Spring(0f, 12f);
    private final Spring viewPillW = new Spring(0f, 15f);
    private final Spring[] railHover = new Spring[RAIL_COUNT];
    private final Spring railLead = new Spring(0f, 28f);
    private final Spring railTail = new Spring(0f, 12f);
    private final Spring focusDim = new Spring(0f, 14f);
    private final Spring headIn = new Spring(0f, 18f);
    private final Spring panelSwap = new Spring(1f, 13f);
    private final Spring bindChip = new Spring(0f, 19f);
    private final Spring starChip = new Spring(0f, 19f);
    private final Spring resetChip = new Spring(0f, 19f);
    private final Spring listScroll = new Spring(0f, 16f);
    private final Spring panelScroll = new Spring(0f, 16f);
    private final Spring studioDockAnim = new Spring(0f, 18f);

    private boolean overlayOpen;
    private boolean closing;
    private boolean finalized;

    private View activeView = View.MODULES;

    private int railRow;
    private int homeRow;
    private ModuleRow bindingRow;
    private Screen parentScreen;

    private float listTargetScroll;
    private float listContentH;
    private float pageContentH;
    private float gridDirection = 1f;
    private View outgoingView;
    private float swapDir = 1f;

    private String activeTooltip = "";
    private String pendingTooltip = "";
    private String tooltipTarget = "";
    private SelectSetting.ItemPreview activeItemPreview;
    private SelectSetting.ItemPreview pendingItemPreview;
    private String itemPreviewTarget = "";
    private final Spring itemPreviewAnim = new Spring(0f, 22f);
    private String listQuery = "";
    private long tooltipSince;
    private long itemPreviewSince;

    private float windowX;
    private float windowY;
    private float windowW;
    private float windowH;
    private float bodyY;
    private float bodyH;

    private float chipY;
    private float chipH;
    private float viewX;
    private float viewW;
    private float viewTabW;
    private float viewY;
    private final float[] viewTabX = new float[VIEW_ICONS.length];
    private final float[] viewTabWs = new float[VIEW_ICONS.length];
    private float searchX;
    private float searchW;

    private float railX;
    private float railY;
    private float railH;
    private float railRowH;

    private float listX;
    private float listBodyY;
    private float listW;
    private float listH;
    private int listColumns;
    private float listColW;

    private float panelX;
    private float panelW;
    private float panelTop;
    private float panelH;
    private float panelRowY;
    private float panelRowH;
    private float panelBindX;
    private float panelBindW;
    private float panelStarX;
    private float panelStarW;
    private float panelResetX;
    private float panelResetW;
    private float panelStateX;
    private float panelStateY;
    private float panelStateH;
    private float panelPreviewY;
    private float panelPreviewH;
    private float panelBodyY;
    private float panelBodyH;
    private float panelContentH;
    private float panelTargetScroll;
    private String panelDescription = "";
    private float panelDescriptionW = -1f;
    private float panelDescriptionSize;
    private List<String> panelLines = List.of();
    private SettingPreview activePreview;
    private SettingPreview pressedPreview;
    private int previewButton;

    private float lastMouseX;
    private float lastMouseY;
    private float lastDelta;
    private float open;
    private long starAt;
    private long lastUpdate = System.currentTimeMillis();

    public ClickGui() {
        this(false);
    }

    public ClickGui(boolean demo) {
        super(Text.of("MenuScreen"));
        this.demo = demo;
        manager = new ClientManagerPanel(demo);
        for (int i = 0; i < railHover.length; i++) railHover[i] = new Spring(0f, 18f);
        for (int i = 0; i < viewHover.length; i++) viewHover[i] = new Spring(0f, 19f);
    }

    public boolean capturesInput() {
        if (mc.world == null || mc.player == null) return false;
        return isOpen() && !closing;
    }

    public static boolean isOpen() {
        if (axelotol.util.panic.SelfDestructGuard.shouldSuppressClickGui()) return false;
        return INSTANCE.overlayOpen && !INSTANCE.finalized
                && INSTANCE.openAnim.getOutput().floatValue() > 0.001f;
    }

    public boolean isOverlayOpen() {
        return overlayOpen && !finalized;
    }

    public boolean blocksGameplayActions() {
        return capturesInput() && shouldRenderOverlay();
    }

    public boolean isClosing() {
        return closing;
    }

    public boolean isSearchActive() {
        return activeView == View.MANAGER ? manager.isEditing() : search.isFocused();
    }

    public boolean isBinding() {
        return bindingRow != null;
    }

    private boolean previewsVisible() {
        if (demo) return activePreview instanceof axelotol.screens.clickgui.impl.preview.HudPreview
                || activePreview instanceof axelotol.screens.clickgui.impl.preview.CapePreview
                || activePreview instanceof axelotol.screens.clickgui.impl.preview.ArmorShaderPreview
                || activePreview instanceof axelotol.screens.clickgui.impl.preview.EspPreview;
        return !closing && !finalized && overlayOpen
                && openAnim.getOutput().floatValue() > 0.97f;
    }

    public boolean shouldBlockModuleBinds() {
        return capturesInput();
    }

    public boolean shouldRenderOverlay() {
        if (axelotol.util.panic.SelfDestructGuard.shouldSuppressClickGui()) return false;
        return overlayOpen && openAnim.getOutput().floatValue() > 0.001f;
    }

    private int mcGuiScale() {
        return mc.getWindow().calculateScaleFactor(mc.options.getGuiScale().getValue(), mc.forcesUnicodeFont());
    }

    private float renderScale() {
        return (float) FIXED_GUI_SCALE / mcGuiScale();
    }

    private float viewportW() {
        return Render2D.getFixedScaledWidth();
    }

    private float viewportH() {
        return Render2D.getFixedScaledHeight();
    }

    private float toGuiX(double x) {
        return (float) Render2D.toFixedX(x);
    }

    private float toGuiY(double y) {
        return (float) Render2D.toFixedY(y);
    }

    @Override
    protected void init() {
        super.init();
        closing = false;
        finalized = false;
        rebuildRows();
        restoreState();
        refreshVisible();
        layout(GuiLayout.INSTANCE);
        unlockCursor();
    }

    public void openGui() {
        if (axelotol.util.panic.SelfDestructGuard.isActive()) return;
        if (mc.world == null || mc.player == null) return;
        if (isOpen() && !closing && openAnim.getOutput().floatValue() > 0.01f) return;
        closing = false;
        finalized = false;
        overlayOpen = true;

        parentScreen = mc.currentScreen;

        openAnim.setMs(260).setValue(1.0).setDirection(Direction.FORWARDS).reset();
        init();
        unlockCursor();
    }

    private void rebuildRows() {
        try {
            var repository = AxelotolClient.getInstance().getCore().getModuleRepository();
            if (repository == null) return;
            GuiConfig config = GuiConfig.getInstance();
            for (ModuleStructure module : repository.modules()) {
                module.setFavorite(config.isFavorite(module.getName()));
                rows.computeIfAbsent(module, ModuleRow::new);
            }
            rows.keySet().removeIf(module -> !repository.modules().contains(module));
        } catch (Exception ignored) {
        }
    }

    private int railCount() {
        return RAIL_COUNT;
    }

    private static boolean isHeaderRow(int row) {
        return row == HEAD_ROW || row == COSMETICS_HEAD_ROW;
    }

    private ModuleCategory railCategory(int row) {
        if (row < TAB_COUNT) return CATEGORIES[row];
        if (row >= UTIL_ROW && row - UTIL_ROW < UTILS.length) return UTILS[row - UTIL_ROW];
        if (row >= COSMETIC_ROW && row - COSMETIC_ROW < COSMETIC_CATEGORIES.length) {
            return COSMETIC_CATEGORIES[row - COSMETIC_ROW];
        }
        return null;
    }

    private int railRowFor(ModuleCategory category) {
        int count = railCount();
        for (int i = 0; i < count; i++) {
            if (railCategory(i) == category) return i;
        }
        return 0;
    }

    private static boolean utility(ModuleCategory category) {
        return category == ModuleCategory.THEME;
    }

    private boolean favorites() {
        return activeView == View.MODULES && railRow == FAV_ROW;
    }

    private ModuleCategory page() {
        if (searching() || railRow < UTIL_ROW || railRow >= UTIL_ROW + UTILS.length) return null;
        ModuleCategory cat = UTILS[railRow - UTIL_ROW];
        return (cat == ModuleCategory.THEME || cat == ModuleCategory.MACROS || cat == ModuleCategory.WAYPOINTS) ? cat : null;
    }

    private void restoreState() {
        GuiConfig config = GuiConfig.getInstance();
        String savedView = config.view();
        if ("MANAGER".equals(savedView)) activeView = View.MANAGER;
        else activeView = View.MODULES;

        railRow = 0;
        String storedCategory = config.category();
        if (storedCategory != null && !storedCategory.isEmpty()) {
            for (int i = 0; i < RAIL_COUNT; i++) {
                ModuleCategory category = railCategory(i);
                if (category != null && CategoryStyle.available(category) && category.name().equals(storedCategory)) {
                    railRow = i;
                    break;
                }
            }
        }

        String storedModule = config.selectedModule();
        if (storedModule != null && !storedModule.isEmpty()) {
            for (Map.Entry<ModuleStructure, ModuleRow> entry : rows.entrySet()) {
                if (CategoryStyle.available(entry.getKey().getCategory()) && entry.getKey().getName().equals(storedModule)) {
                    entry.getValue().setSelected(true);
                    if (railRow < TAB_COUNT) railRow = railRowFor(entry.getKey().getCategory());
                    break;
                }
            }
        }
        homeRow = railRow;
        if (config.isFavoritesOnly()) railRow = FAV_ROW;
        railLead.snap(railRow);
        railTail.snap(railRow);
        panelSwap.snap(0f);
        panelSwap.set(1f);
        gridReveal.snap(0f);
        gridReveal.set(1f);
    }

    private void persist() {
        if (demo) return;
        GuiConfig config = GuiConfig.getInstance();
        config.setFavoritesOnly(favorites());
        config.setView(activeView.name());
        ModuleCategory cat = railCategory(favorites() ? homeRow : railRow);
        config.setCategory(cat != null ? cat.name() : "");
        ModuleRow current = selectedRow();
        config.setSelectedModule(current == null ? "" : current.module().getName());
    }

    private String searchQuery() {
        return search.query();
    }

    private boolean matchesFilters(ModuleStructure module, String query) {
        if (axelotol.core.AccessLevel.matchesKeyword(query)) {
            return module.isExtendedAccess();
        }
        if (!axelotol.core.AccessLevel.isVisible(module)) return false;
        if (utility(module.getCategory())) return false;
        return !favorites() || searching() || module.isFavorite();
    }

    private static boolean running(String query) {
        return query.equals("on") || query.equals("вкл") || query.equals("увімк");
    }

    private boolean searching() {
        return !searchQuery().isEmpty();
    }

    private void focusSearch(boolean focused) {
        search.setFocused(focused);
        if (focused) {
            releasePreview();
            for (ModuleRow row : rows.values()) row.releaseFocus();
        }
        refreshVisible();
    }

    private void editSearch(int key, int modifiers) {
        String before = searchQuery();
        search.keyPressed(key, modifiers);
        if (!before.equals(searchQuery())) refreshVisible();
    }

    public void syncAll() {
        for (ModuleRow row : rows.values()) row.syncState();
        refreshVisible();
        autoSelect();
        manager.refreshSnapshots(true);
    }

    private void refreshVisible() {
        String query = searchQuery();
        boolean queryChanged = !query.equals(listQuery);
        listQuery = query;
        if (queryChanged) {
            listTargetScroll = 0f;
            listScroll.snap(0f);
        }
        if (axelotol.core.AccessLevel.matchesKeyword(query) && axelotol.core.AccessLevel.grant()) {
            NotificationCenter.get().accessGranted();
        }
        visible.clear();
        for (ModuleRow row : rows.values()) row.clearSearchMatch();
        Map<ModuleRow, Integer> scores = new LinkedHashMap<>();

        for (Map.Entry<ModuleStructure, ModuleRow> entry : rows.entrySet()) {
            ModuleStructure module = entry.getKey();
            if (!CategoryStyle.available(module.getCategory())) continue;
            if (!matchesFilters(module, query)) continue;
            if (!searching() && !favorites() && module.getCategory() != railCategory(railRow)) continue;
            if (running(query)) {
                if (!module.isState()) continue;
                visible.add(entry.getValue());
                scores.put(entry.getValue(), 0);
                continue;
            }
            int baseScore = axelotol.core.AccessLevel.matchesKeyword(query) ? 0
                    : search.score(module.getName(), module.getDescription() + " " + CategoryStyle.label(module.getCategory()));
            int settingScore = searching() ? entry.getValue().matchSettings(search, query) : -1;
            int score = baseScore >= 0 && settingScore >= 0 ? Math.min(baseScore, settingScore) : Math.max(baseScore, settingScore);
            if (score < 0) continue;
            visible.add(entry.getValue());
            scores.put(entry.getValue(), score);
        }

        visible.sort((first, second) -> {
            ModuleStructure a = first.module();
            ModuleStructure b = second.module();
            if (searching() && !scores.get(first).equals(scores.get(second))) {
                return Integer.compare(scores.get(first), scores.get(second));
            }
            if (!searching() && favorites() && a.getCategory() != b.getCategory()) {
                return Integer.compare(railRowFor(a.getCategory()), railRowFor(b.getCategory()));
            }
            if (a.isFavorite() != b.isFavorite()) return a.isFavorite() ? -1 : 1;
            return a.getName().compareToIgnoreCase(b.getName());
        });

        for (ModuleRow row : rows.values()) {
            if (row.isSelected() && !visible.contains(row)) {
                row.releaseFocus();
                row.setSelected(false);
            }
        }
        if (queryChanged && searching() && !visible.isEmpty()) selectRow(visible.get(0));
        else autoSelect();
    }

    private void toggleFavoritesOnly() {
        selectRail(favorites() ? homeRow : FAV_ROW);
    }

    private void switchView(View next) {
        if (activeView == next) return;
        releasePreview();
        outgoingView = activeView;
        activeView = next;
        swapDir = next.ordinal() > outgoingView.ordinal() ? 1f : -1f;
        viewSwap.snap(0f);
        viewSwap.set(1f);
        if (next == View.MANAGER) {
            search.setFocused(false);
            refreshVisible();
        } else {
            manager.resetInput();
            gridDirection = -1f;
            gridReveal.snap(0.1f);
            gridReveal.set(1f);
            selectRail(0);
            refreshVisible();
        }
        persist();
    }

    private void selectRow(ModuleRow target) {
        releasePreview();
        if (target != null && !target.isSelected()) {
            panelSwap.snap(0f);
            panelSwap.set(1f);
        }
        for (ModuleRow row : rows.values()) {
            if (row != target) {
                row.releaseFocus();
                row.setSelected(false);
            }
        }
        if (target != null) {
            target.setSelected(true);
            ensureVisible(target);
        }
        panelTargetScroll = 0f;
        panelScroll.snap(0f);
        if (!search.isFocused()) persist();
    }

    private void autoSelect() {
        if (selectedRow() != null) return;
        if (searching() && !visible.isEmpty()) {
            selectRow(visible.get(0));
            return;
        }
        for (ModuleRow row : visible) {
            if (row.hasVisibleSettings()) {
                selectRow(row);
                return;
            }
        }
        if (!visible.isEmpty()) selectRow(visible.get(0));
    }

    private float rowStep(GuiLayout g) {
        return g.moduleRowH + g.moduleRowGap;
    }

    private void ensureVisible(ModuleRow target) {
        GuiLayout g = GuiLayout.INSTANCE;
        int index = visible.indexOf(target);
        if (index < 0) return;
        int columns = Math.max(1, listColumns);
        float top = (index / columns) * rowStep(g);
        float max = Math.max(0f, listContentH - listH);
        if (top < listTargetScroll) {
            listTargetScroll = top;
        } else if (top + g.moduleRowH > listTargetScroll + listH) {
            listTargetScroll = Math.min(max, top + g.moduleRowH - listH);
        }
        listTargetScroll = Math.max(0f, listTargetScroll);
    }

    private void toggleModule(ModuleRow row) {
        row.module().switchState();
    }

    private void toggleFavorite(ModuleStructure module) {
        boolean next = !module.isFavorite();
        module.setFavorite(next);
        GuiConfig.getInstance().setFavorite(module.getName(), next);
        refreshVisible();
        persist();
    }

    private void startBinding(ModuleRow row) {
        releasePreview();
        if (bindingRow != null) bindingRow.setBindMode(false);
        bindingRow = row;
        row.setBindMode(true);
        bindOverlay.setActive(true);
    }

    public void startBinding(ModuleStructure module) {
        ModuleRow row = rows.get(module);
        if (row != null) startBinding(row);
    }

    private void stopBinding() {
        if (bindingRow != null) {
            bindingRow.setBindMode(false);
            bindingRow = null;
        }
        bindOverlay.setActive(false);
        try {
            ConfigSystem.getInstance().saveSoon();
        } catch (Exception ignored) {
        }
        persist();
    }

    public void focusAndShowModule(ModuleStructure module) {
        if (!CategoryStyle.available(module.getCategory())) return;
        switchView(View.MODULES);
        search.reset();
        railRow = railRowFor(module.getCategory());
        homeRow = railRow;
        refreshVisible();
        ModuleRow row = rows.get(module);
        if (row != null) {
            selectRow(row);
            listScroll.snap(listTargetScroll);
        }
    }

    private void unlockCursor() {
        mc.mouse.unlockCursor();
    }

    private void lockGameCursor() {
        if (mc.player != null && mc.world != null && mc.currentScreen == null && mc.getNetworkHandler() != null) {
            mc.mouse.lockCursor();
        }
    }

    private void finalizeClose() {
        releasePreview();
        overlayOpen = false;
        finalized = true;
        closing = false;
        bindingRow = null;
        bindOverlay.setActive(false);
        search.setFocused(false);
        manager.resetInput();
        for (ModuleRow row : rows.values()) row.releaseFocus();
        Screen restore = parentScreen;
        parentScreen = null;
        if (mc.currentScreen == this) {
            mc.setScreen(restore);
        }
        if (restore == null) {
            lockGameCursor();
        } else {
            unlockCursor();
        }
    }

    public void forceClose() {
        if (!overlayOpen && finalized) return;
        releasePreview();
        overlayOpen = false;
        finalized = true;
        closing = false;
        bindingRow = null;
        bindOverlay.setActive(false);
        search.setFocused(false);
        manager.resetInput();
        for (ModuleRow row : rows.values()) row.releaseFocus();
        parentScreen = null;
        openAnim.setDirection(Direction.BACKWARDS).reset();
        unlockCursor();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        lastDelta = delta;
    }

    public void renderOverlay(DrawContext context, RenderTickCounter tickCounter) {
        lastMouseX = (int) mc.mouse.getScaledX(mc.getWindow());
        lastMouseY = (int) mc.mouse.getScaledY(mc.getWindow());

        if (isSearchActive()) blockMovement();

        if (closing && !finalized && openAnim.isFinished(Direction.BACKWARDS)) {
            finalizeClose();
            return;
        }
        if (!closing && !finalized && overlayOpen
                && openAnim.getOutput().floatValue() <= 0.001f
                && openAnim.isFinished(Direction.BACKWARDS)) {
            finalizeClose();
            return;
        }
        draw(context);
    }

    private void blockMovement() {
        if (mc.player == null) return;
        mc.options.forwardKey.setPressed(false);
        mc.options.backKey.setPressed(false);
        mc.options.leftKey.setPressed(false);
        mc.options.rightKey.setPressed(false);
        mc.options.jumpKey.setPressed(false);
        mc.options.sprintKey.setPressed(false);
    }

    private float measureContentHeight(int columns, GuiLayout g) {
        if (wardrobe()) return visible.get(0).galleryHeight(listW, g);
        int lines = (visible.size() + columns - 1) / Math.max(1, columns);
        return lines <= 0 ? 0f : lines * rowStep(g) - g.moduleRowGap;
    }

    private void layout(GuiLayout g) {
        float dockExt = demo ? 0f : Ease.outCubic(Ease.clamp01(studioDockAnim.get()));
        if (dockExt > 0.001f) {
            float vw = viewportW();
            float dockW = manager.floatingDockWidth(vw, g);
            float dockGap = g.scaled(7f);
            float desiredMainW = Math.min(g.windowW, Math.max(g.scaled(360f), vw - dockW - dockGap - g.scaled(14f)));
            float pairW = desiredMainW + dockGap + dockW;
            float pairX = Math.max(g.scaled(7f), (vw - pairW) * 0.5f);
            windowW = g.windowW + (desiredMainW - g.windowW) * dockExt;
            windowX = g.windowX + (pairX - g.windowX) * dockExt;
        } else {
            windowX = g.windowX;
            windowW = g.windowW;
        }
        windowY = g.windowY;
        windowH = g.windowH;

        bodyY = g.bodyY();
        bodyH = g.bodyH();

        chipH = g.scaled(16f);
        chipY = windowY + (g.headerH - chipH) * 0.5f;
        viewY = windowY + windowH - g.pad - chipH;
        viewTabW = g.scaled(16f);
        viewX = windowX + g.pad;
        viewW = 0f;
        for (int i = 0; i < VIEW_ICONS.length; i++) {
            float label = Ui.titleWidth(Lang.t(VIEW_KEYS[i]), g.tabSize) + g.scaled(4f);
            viewTabX[i] = viewX + viewW;
            viewTabWs[i] = viewTabW + label;
            viewW += viewTabWs[i];
        }

        float right = windowX + windowW - g.pad;

        if (activeView == View.MANAGER) {
            float top = bodyY + g.scaled(3f);
            float managerX = viewX + g.railW + g.scaled(10f);
            manager.setBounds(managerX, top, right - managerX, bodyY + bodyH - top);
            return;
        }

        searchW = Math.min(g.scaled(176f + 64f * focusDim.get()), (right - viewX - g.railW) * 0.5f);
        searchX = right - searchW;

        float contentY = bodyY + g.scaled(3f);
        float contentH = Math.max(g.scaled(40f), bodyY + bodyH - contentY);

        railX = windowX + g.pad;
        railY = contentY;
        float slots = RAIL_COUNT - 2 + HEAD_SCALE * 2f;
        railRowH = Math.min(g.railRowH,
                (contentH - chipH - g.scaled(20f) - g.railPad * 2f - g.railGap * (RAIL_COUNT - 1)) / slots);
        railH = g.scaled(12f) + g.railPad * 2f + slots * railRowH + g.railGap * (RAIL_COUNT - 1);

        ModuleCategory activePage = page();
        boolean pageView = activePage != null;
        boolean full = activePage == ModuleCategory.THEME || (searching() && visible.isEmpty());
        panelW = full ? 0f : (right - railX - g.railW - g.scaled(16f)) * 0.5f;
        panelX = right - panelW;
        panelTop = contentY;
        panelH = contentH;

        layoutPanel(g);

        listX = railX + g.railW + g.scaled(10f);
        listW = full
                ? Math.max(g.scaled(80f), right - listX - g.scaled(6f))
                : Math.max(g.scaled(80f), panelX - listX - g.scaled(6f));
        listBodyY = contentY + (pageView ? 0f : g.scaled(18f) * headIn.get());
        listH = contentH - (listBodyY - contentY);

        listColumns = 1;
        listColW = g.columnWidth(listW, listColumns);
        listContentH = pageView ? pageContentH : measureContentHeight(listColumns, g);
    }

    private float railRowH(int index) {
        return isHeaderRow(index) ? railRowH * HEAD_SCALE : railRowH;
    }

    private float railRowY(int index, GuiLayout g) {
        float y = railY + g.railPad + g.scaled(12f);
        for (int i = 0; i < index; i++) y += railRowH(i) + g.railGap;
        return y;
    }

    private Icon railIcon(int index) {
        return index == FAV_ROW ? Icon.STAR : CategoryStyle.icon(railCategory(index));
    }

    private String railLabel(int index) {
        return index == FAV_ROW ? Lang.t("rail.favorites") : CategoryStyle.label(railCategory(index));
    }

    private int railHit(float mouseX, float mouseY, GuiLayout g) {
        if (!Ui.hit(mouseX, mouseY, railX, railY, g.railW, railH)) return -1;
        int count = railCount();
        for (int i = 0; i < count; i++) {
            if (isHeaderRow(i) || !CategoryStyle.available(railCategory(i))) continue;
            if (Ui.hit(mouseX, mouseY, railX, railRowY(i, g), g.railW, railRowH(i))) return i;
        }
        return -1;
    }

    private void selectRail(int index) {
        int count = railCount();
        int row = Math.max(0, Math.min(count - 1, index));
        if (!CategoryStyle.available(railCategory(row))) return;
        if (isHeaderRow(row)) row += row > railRow ? 1 : -1;
        if (isHeaderRow(row)) row = Math.max(0, Math.min(count - 1, row + (row > railRow ? 1 : -1)));
        if (row == railRow && !searching() && !search.isFocused()) return;
        int direction = row - railRow;
        railRow = row;
        if (row != FAV_ROW) homeRow = row;
        search.reset();
        onListChanged(direction);
    }

    private void onListChanged(int direction) {
        refreshVisible();
        listTargetScroll = 0f;
        listScroll.snap(0f);
        pageContentH = 0f;
        gridDirection = direction >= 0 ? 1f : -1f;
        gridReveal.snap(0.1f);
        gridReveal.set(1f);
        autoSelect();
        persist();
    }

    private void layoutPanel(GuiLayout g) {
        ModuleRow selected = selectedRow();
        panelRowY = panelTop + g.scaled(4f);
        String description = selected == null ? "" : selected.module().getDescription();
        if (description == null) description = "";
        float descriptionW = panelW - g.scaled(8f);
        if (!description.equals(panelDescription) || descriptionW != panelDescriptionW || g.metaSize != panelDescriptionSize) {
            panelDescription = description;
            panelDescriptionW = descriptionW;
            panelDescriptionSize = g.metaSize;
            panelLines = Ui.wrap(description, descriptionW, g.metaSize, 5);
        }
        float nameH = Math.max(g.scaled(12f), Ui.titleHeight(g.headSize));
        float lineH = Ui.textHeight(g.metaSize) + g.scaled(1.5f);
        float metaH = Math.max(g.scaled(10f), Ui.textHeight(g.metaSize));
        panelRowH = nameH + metaH + g.scaled(2f)
                + (panelLines.isEmpty() ? 0f : g.scaled(2f) + panelLines.size() * lineH);
        panelStateX = panelX + panelW - g.scaled(4f) - ModuleRow.stateWidth(g);
        panelStateY = panelRowY + panelRowH - metaH;
        panelStateH = metaH;
        float cluster = g.scaled(13.5f);
        panelStarW = cluster;
        panelStarX = panelX + panelW - g.scaled(5f) - panelStarW;

        String bind = selected == null ? "" : selected.bindLabel();
        panelBindW = bind.isEmpty()
                ? cluster
                : Math.max(cluster, Ui.titleWidth(bind, g.scaled(5.2f)) + g.scaled(9f));
        panelBindX = panelStarX - panelBindW;
        panelResetW = selected != null && selected.hasModifiedSettings() ? cluster : 0f;
        panelResetX = panelBindX - panelResetW;

        panelBodyY = panelRowY + panelRowH + g.scaled(4f);
        panelBodyH = Math.max(g.scaled(30f), panelTop + panelH - panelBodyY - g.scaled(3f));

        SettingPreview preview = selected == null ? null : SettingPreviews.of(selected.module());
        if (preview != activePreview) {
            releasePreview();
            activePreview = preview;
        }
        panelPreviewY = panelBodyY;
        panelPreviewH = 0f;
        if (activePreview != null) {
            panelPreviewH = Math.min(activePreview.height(g), panelBodyH * 0.58f);
            float consumed = panelPreviewH + g.scaled(4f);
            panelBodyY += consumed;
            panelBodyH = Math.max(g.scaled(24f), panelBodyH - consumed);
        }
        panelContentH = selected == null ? 0f : selected.settingsContentHeight(g);
    }

    private void draw(DrawContext context) {
        long now = System.currentTimeMillis();
        float delta = Math.min(0.1f, (now - lastUpdate) / 1000f);
        lastUpdate = now;
        lastDelta = delta;

        float anim = openAnim.getOutput().floatValue();
        if (anim <= 0.001f && !closing) return;

        boolean menuBackdrop = mc.world == null || mc.player == null;
        Render2D.setBlurEnabled(!menuBackdrop);

        float scale = renderScale();
        float mouseX = toGuiX(lastMouseX);
        float mouseY = toGuiY(lastMouseY);

        context.createNewRootLayer();
        context.getMatrices().pushMatrix();
        context.getMatrices().scale(scale, scale);

        float vw = viewportW();
        float vh = viewportH();
        GuiLayout g = GuiLayout.INSTANCE;
        g.update(vw, vh);
        layout(g);

        pendingTooltip = "";
        pendingItemPreview = null;
        int alpha = (int) (255 * anim);

        int dim = (int) (DIM_ALPHA * anim);
        if (dim > 0) {
            Ui.fill(-6f, -6f, vw + 12f, vh + 12f, 0f, UiTheme.shade(dim));
        }

        updateAnimations(delta, mouseX, mouseY, g);
        layout(g);

        open = Ease.clamp01(anim);
        float pop = !Ui.motion() ? 1f : Ease.outCubic(open);
        float lift = Ui.motion() ? (1f - pop) * g.scaled(closing ? 5f : 10f) : 0f;
        Render2D.pushTransform(0f, lift, windowX + windowW * 0.5f, windowY + windowH * 0.5f, 1f);

        Ui.softShadow(windowX, windowY, windowW, windowH, g.radiusWindow, alpha, 5f);
        Ui.glass(windowX, windowY, windowW, windowH, g.radiusWindow, alpha);
        renderHeader(mouseX, mouseY, (int) (alpha * stage(0.05f)), g);

        float swap = Ease.clamp01(viewSwap.get());
        float leave = Ease.outCubic(Ease.clamp01(swap / 0.52f));
        float enter = Ease.outCubic(Ease.clamp01((swap - 0.3f) / 0.7f));
        float travel = Ui.motion() ? g.scaled(10f) : 0f;

        if (outgoingView != null) {
            if (leave >= 0.999f) {
                outgoingView = null;
            } else {
                renderViewLayer(context, outgoingView, vw, vh, -9999f, -9999f, delta,
                        -swapDir * leave * travel, 1f,
                        (int) (alpha * (1f - leave) * (1f - leave)), g);
            }
        }

        renderViewLayer(context, activeView, vw, vh, mouseX, mouseY, delta,
                swapDir * (1f - enter) * travel, 1f,
                (int) (alpha * enter), g);

        float dockExt = demo ? 0f : Ease.outCubic(Ease.clamp01(studioDockAnim.get()));
        if (dockExt > 0.01f) {
            float dockW = manager.floatingDockWidth(vw, g);
            float dockGap = g.scaled(7f);
            float slide = Ui.motion() ? (1f - dockExt) * g.scaled(12f) : 0f;
            float dockX = windowX + windowW + dockGap + slide;
            boolean live = activeView == View.MANAGER && manager.wantsFloatingDock(vw, g);
            manager.renderFloatingDock(dockX, windowY, dockW, windowH,
                    live ? mouseX : -9999f, live ? mouseY : -9999f,
                    (int) (alpha * dockExt), g);
        }

        Render2D.flushBatches();
        Render2D.popTransform();

        updateTooltip(delta);
        if (bindingRow != null || bindOverlay.isVisible()) {
            bindOverlay.render(vw, vh, anim, bindingRow != null ? bindingRow.module() : null, g);
        }
        if (bindingRow == null && !bindOverlay.isVisible()) renderTooltip(context, vw, vh, mouseX, mouseY, anim, g);

        Render2D.setBlurEnabled(true);
        context.getMatrices().popMatrix();
    }

    private float stage(float delay) {
        return Ui.motion() ? Ease.outCubic(Ease.clamp01((open - delay) / (1f - delay))) : 1f;
    }

    public void renderPreview(DrawContext context, int page, float x, float y, float w, float h, int alpha, float dt) {
        renderPreview(context, page, 0, true, x, y, w, h, alpha, dt);
    }

    public void renderPreview(DrawContext context, int page, int tip, boolean overview, float x, float y, float w, float h, int alpha, float dt) {
        if (!demo) return;
        var core = AxelotolClient.getInstance().getCore();
        if (core == null || core.getModuleRepository() == null) return;
        if (demoLayout == null) demoLayout = GuiLayout.preview();
        GuiLayout g = demoLayout;
        if (rows.isEmpty()) {
            for (ModuleStructure module : core.getModuleRepository().modules()) rows.put(module, new ModuleRow(module));
        }
        if (demoPage != page || demoTip != tip) {
            demoPage = page;
            demoTip = tip;
            activeView = page >= 3 || page == 0 && tip == 2 ? View.MANAGER : View.MODULES;
            if (page == 6 && tip == 2) activeView = View.MODULES;
            if (activeView == View.MANAGER) {
                manager.showTab(switch (page) {
                    case 0 -> "CONFIGS";
                    case 3 -> tip < 2 ? "CONFIGS" : "SETTINGS";
                    case 4 -> "CLOUD";
                    case 5 -> "SCRIPTS";
                    default -> "SETTINGS";
                });
            } else {
                railRow = page == 2 ? 2 : page == 1 ? 1 : page == 6 ? UTIL_ROW : tip == 1 ? COSMETIC_ROW : 0;
                refreshVisible();
                if (page == 1 || page == 2) {
                    for (ModuleRow row : visible) {
                        if (page == 2 && row.module() instanceof Hud || page == 1 && row.module().getName().equalsIgnoreCase("Sprint")) {
                            selectRow(row);
                            break;
                        }
                    }
                }
                railLead.snap(railRow);
                railTail.snap(railRow);
            }
            viewPillW.snap(0f);
            panelSwap.snap(1f);
            gridReveal.snap(1f);
            listScroll.snap(0f);
            listTargetScroll = 0f;
        }
        lastDelta = dt;
        open = 1f;
        layout(g);
        updateAnimations(dt, -9999f, -9999f, g);
        layout(g);
        float[] focus = demoFocus(page, tip, g);
        float fit = Math.min(w / g.windowW, h / g.windowH);
        float target = overview ? fit : Math.min(1.3f, Math.min(w / Math.max(260f, focus[2] + 36f), h / Math.max(110f, focus[3] + 32f)));
        target = Math.max(fit, target);
        float cx = overview ? g.windowW * 0.5f : focus[0] + focus[2] * 0.5f;
        float cy = overview ? g.windowH * 0.5f : focus[1] + focus[3] * 0.5f;
        float halfW = Math.min(g.windowW * 0.5f, w / target * 0.5f), halfH = Math.min(g.windowH * 0.5f, h / target * 0.5f);
        cx = Math.clamp(cx, halfW, g.windowW - halfW);
        cy = Math.clamp(cy, halfH, g.windowH - halfH);
        if (demoZoom.get() == 0f || !Ui.motion()) {
            demoX.snap(cx);
            demoY.snap(cy);
            demoZoom.snap(target);
        }
        float scale = demoZoom.set(target).update(dt);
        float ox = x + w * 0.5f - demoX.set(cx).update(dt) * scale;
        float oy = y + h * 0.5f - demoY.set(cy).update(dt) * scale;
        float mul = Render2D.getScaleMultiplier();
        context.enableScissor((int) Math.floor(x * mul), (int) Math.floor(y * mul),
                (int) Math.ceil((x + w) * mul), (int) Math.ceil((y + h) * mul));
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(ox * mul, oy * mul);
        context.getMatrices().scale(scale * mul, scale * mul);
        Render2D.pushTransform(ox, oy, 0f, 0f, scale);
        try {
            Ui.glass(windowX, windowY, windowW, windowH, g.radiusWindow, alpha);
            renderHeader(-9999f, -9999f, alpha, g);
            renderViewLayer(context, activeView, g.windowW, g.windowH, -9999f, -9999f, dt, 0f, 1f, alpha, g);
            if (!overview) {
                Ui.hairline(focus[0] - 2f, focus[1] - 2f, focus[2] + 4f, focus[3] + 4f, g.radiusCard, UiTheme.textFaint(alpha / 2));
                float badge = 13f / scale;
                Ui.fill(focus[0] - badge * 0.35f, focus[1] - badge * 0.35f, badge, badge, badge * 0.5f, UiTheme.text(alpha));
                Ui.textCenteredRow(Integer.toString(tip + 1), focus[0] - badge * 0.35f, focus[1] - badge * 0.35f, badge, badge, 7f / scale, UiTheme.bg(alpha));
            }
        } finally {
            Render2D.flushBatches();
            Render2D.popTransform();
            context.getMatrices().popMatrix();
            context.disableScissor();
        }
    }

    private float[] demoFocus(int page, int tip, GuiLayout g) {
        if (activeView == View.MANAGER) return manager.previewFocus(page, tip, g);
        if (page == 0) {
            if (tip == 0) return new float[]{searchX, chipY, searchW, chipH};
            return new float[]{listX, listBodyY, panelX + panelW - listX, Math.min(listH, g.scaled(172f))};
        }
        if (page == 1 && tip == 2) return new float[]{panelBindX, panelRowY, panelStarX + panelStarW - panelBindX, g.scaled(12f)};
        if (page == 2 && tip == 0 && panelPreviewH > 0f) return new float[]{panelX + g.scaled(4f), panelPreviewY, panelW - g.scaled(8f), panelPreviewH};
        if (page == 1 && tip == 1 || page == 2 && tip == 1) return new float[]{panelX, panelTop, panelW, Math.min(panelH, g.scaled(172f))};
        if (page == 6) return new float[]{listX, listBodyY, listW, Math.min(listH, g.scaled(150f))};
        int index = Math.max(0, visible.indexOf(selectedRow()));
        float rowY = listBodyY + (index / Math.max(1, listColumns)) * rowStep(g) - listScroll.get();
        return new float[]{listX + index % Math.max(1, listColumns) * (listColW + g.moduleColGap), rowY, listColW, g.moduleRowH};
    }

    private void renderViewLayer(DrawContext context, View view, float vw, float vh,
                                 float mouseX, float mouseY, float delta,
                                 float shift, float depth, int alpha, GuiLayout g) {
        if (alpha <= 2) return;

        float centerX = windowX + windowW * 0.5f;
        float centerY = bodyY + bodyH * 0.5f;

        Ui.clipStart(windowX, bodyY - g.pad, windowW, bodyH + g.pad * 2f);
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(centerX + shift, centerY);
        context.getMatrices().scale(depth, depth);
        context.getMatrices().translate(-centerX, -centerY);
        Render2D.pushTransform(shift, 0f, centerX, centerY, depth);

        if (view == View.MODULES) {
            renderRail(mouseX, mouseY, (int) (alpha * stage(0.1f) * (1f - 0.5f * focusDim.get())), g);
            ModuleCategory page = page();
            if (page != null) {
                renderPage(page, mouseX, mouseY, alpha, g);
            } else {
                if (headIn.get() > 0.01f) renderModuleHead((int) (alpha * headIn.get()), g);
                renderModuleGrid(context, mouseX, mouseY, alpha, g);
            }
            if (panelW > 0f) {
                float in = stage(0.22f);
                Render2D.pushTransform(Ui.motion() ? (1f - in) * g.scaled(12f) : 0f, 0f, 0f, 0f, 1f);
                renderPanel(context, mouseX, mouseY, (int) (alpha * in), g);
                Render2D.popTransform();
            }
        } else {
            manager.render(context, vw, vh, mouseX, mouseY, lastDelta, mcGuiScale(), alpha / 255f, g);
        }

        Render2D.flushBatches();
        Render2D.popTransform();
        context.getMatrices().popMatrix();
        Ui.clipEnd();
    }

    private void updateAnimations(float delta, float mouseX, float mouseY, GuiLayout g) {
        viewSwap.update(delta);
        gridReveal.update(delta);
        bindOverlay.update(delta);
        search.update(delta);

        for (ModuleRow row : rows.values()) row.syncState();

        for (int i = 0; i < VIEW_ICONS.length; i++) {
            boolean over = Ui.hit(mouseX, mouseY, viewTabX[i], viewY, viewTabWs[i], chipH);
            viewHover[i].toward(over).update(delta);
        }

        int pill = activeView.ordinal();
        float center = viewTabX[pill] + viewTabWs[pill] * 0.5f;
        if (viewPillW.get() <= 0.5f) {
            viewLead.snap(center);
            viewTail.snap(center);
            viewPillW.snap(viewTabWs[pill]);
        }
        viewLead.set(center).update(delta);
        viewTail.set(center).update(delta);
        viewPillW.set(viewTabWs[pill]).update(delta);
        focusDim.toward(activeView == View.MODULES && (search.isFocused() || searching())).update(delta);
        headIn.toward(activeView == View.MODULES && searching()).update(delta);
        panelSwap.update(delta);
        boolean wantsDock = !demo && activeView == View.MANAGER && manager.wantsFloatingDock(viewportW(), g);
        if (!Ui.motion()) studioDockAnim.snap(wantsDock ? 1f : 0f);
        else studioDockAnim.toward(wantsDock).update(delta);

        if (activeView == View.MANAGER) {
            manager.update(delta, viewportW(), viewportH(), g);
            return;
        }

        railLead.set(railRow).update(delta);
        railTail.set(railRow).update(delta);
        int hoveredRail = railHit(mouseX, mouseY, g);
        int count = railCount();
        for (int i = 0; i < count; i++) {
            railHover[i].toward(i == hoveredRail).update(delta);
        }

        ModuleRow selected = selectedRow();
        bindChip.toward(selected != null && overBind(mouseX, mouseY, g)).update(delta);
        starChip.toward(selected != null && overStar(mouseX, mouseY, g)).update(delta);
        resetChip.toward(selected != null && overReset(mouseX, mouseY, g)).update(delta);

        float maxList = Math.max(0f, listContentH - listH);
        listTargetScroll = Math.max(0f, Math.min(maxList, listTargetScroll));
        listScroll.set(listTargetScroll).update(delta);

        float maxPanel = Math.max(0f, panelContentH - panelBodyH);
        panelTargetScroll = Math.max(0f, Math.min(maxPanel, panelTargetScroll));
        panelScroll.set(panelTargetScroll).update(delta);
    }

    private void renderHeader(float mouseX, float mouseY, int alpha, GuiLayout g) {
        float mark = g.scaled(22f);
        float brandX = windowX + g.pad;
        float textX = brandX + mark + g.scaled(4f);
        float availW = Math.max(g.scaled(20f), viewX + g.railW - g.scaled(5f) - textX);
        float wordSize = g.scaled(9.2f);
        float rawW = Ui.boldWidth(Brand.WORDMARK, wordSize);
        if (rawW > availW && rawW > 0f) {
            wordSize *= (availW / rawW);
        }
        Brand.mark(brandX, windowY + (g.headerH - mark) * 0.5f, mark, alpha / 255f);
        Ui.boldRow(Brand.WORDMARK, textX, windowY, g.headerH, wordSize, UiTheme.text(alpha));
        float contentX = viewX + g.railW + g.scaled(10f);
        String heading = activeView == View.MANAGER ? Lang.t(VIEW_KEYS[1]) : railLabel(railRow);
        float headingRight = activeView == View.MANAGER ? windowX + windowW - g.pad : searchX - g.pad;
        Ui.boldClipRow(heading, contentX, windowY, g.headerH, headingRight - contentX, g.headSize, UiTheme.text(alpha));
        Ui.fill(contentX - g.scaled(5f), windowY + g.pad, g.scaled(0.6f), windowH - 2f * g.pad, 0f, UiTheme.line(alpha));
        renderViewTabs(mouseX, mouseY, (int) (alpha * (1f - 0.45f * focusDim.get())), g);

        if (activeView != View.MANAGER) {
            search.render(searchX, chipY, searchW, chipH, mouseX, mouseY, alpha, g);
        }
        Ui.fill(windowX + g.pad, windowY + g.headerH - g.scaled(0.5f), windowW - g.pad * 2f, g.scaled(0.6f), 0f,
                UiTheme.textGhost((int) (alpha * 0.45f)));
    }

    private void renderViewTabs(float mouseX, float mouseY, int alpha, GuiLayout g) {
        Ui.inset(viewX, viewY, viewW, chipH, chipH * 0.5f, (int) (alpha * 0.8f));

        int index = activeView.ordinal();
        float bevel = g.scaled(0.9f);
        float half = viewPillW.get() * 0.5f;
        float pillX = Math.min(viewLead.get(), viewTail.get()) - half;
        float pillW = Math.abs(viewLead.get() - viewTail.get()) + half * 2f;
        if (pillW > bevel * 2f) {
            Ui.selection(pillX + bevel, viewY + bevel, pillW - bevel * 2f,
                    chipH - bevel * 2f, chipH * 0.5f - bevel, alpha);
        }

        for (int i = 0; i < VIEW_ICONS.length; i++) {
            float x = viewTabX[i];
            float w = viewTabWs[i];
            boolean active = index == i;
            float hover = viewHover[i].get();

            if (!active && hover > 0.01f) {
                Ui.hover(x + bevel, viewY + bevel, w - bevel * 2f, chipH - bevel * 2f,
                        g.radiusControl, alpha, hover * 0.8f);
            }

            float onPill = Ease.clamp01(1f - Math.abs(x + w * 0.5f - (pillX + pillW * 0.5f))
                    / Math.max(1f, w * 0.5f));
            int idle = UiTheme.mix(UiTheme.textFaint(alpha), UiTheme.text(alpha), Math.max(0.2f, hover));
            int color = UiTheme.mix(idle, UiTheme.text(alpha), onPill);

            VIEW_ICONS[i].drawInRow(x + g.scaled(5.2f), viewY, chipH, g.iconChip,
                    UiTheme.mix(idle, UiTheme.iconOn(alpha), onPill));

            float labelX = x + g.scaled(5.2f) + g.iconChip + g.scaled(3.2f);
            float room = x + w - g.scaled(3.4f) - labelX;
            if (room > g.scaled(2f)) {
                Ui.titleClipRow(Lang.t(VIEW_KEYS[i]), labelX, viewY, chipH, room, g.tabSize, color);
            }
        }
    }

    private void renderRail(float mouseX, float mouseY, int alpha, GuiLayout g) {
        boolean locked = searching();
        int tint = alpha;
        float sbX = railX - g.scaled(3f);
        float sbW = g.railW + g.scaled(6f);
        float sbH = Math.max(g.scaled(40f), viewY - railY - g.scaled(4f));
        Ui.fill(sbX, railY - g.scaled(2f), sbW, sbH, g.radiusCard, UiTheme.sink((int) (alpha * 0.34f)));
        Ui.hairline(sbX, railY - g.scaled(2f), sbW, sbH, g.radiusCard, UiTheme.textGhost((int) (alpha * 0.35f)));

        Ui.caps(Lang.t("rail.modules"), railX + g.scaled(6f), railY + g.railPad, g.scaled(10f),
                g.microSize, UiTheme.textGhost(tint));

        int count = railCount();
        if (!locked) {
            float lead = railSlot(railLead.get(), count, g), tail = railSlot(railTail.get(), count, g);
            float top = Math.min(lead, tail), stretch = Math.abs(lead - tail);
            float squeeze = Ui.motion() ? Math.min(g.scaled(3f), stretch * 0.04f) : 0f;
            Ui.fill(railX + squeeze, top, g.railW - squeeze * 2f, railRowH + stretch, g.radiusRow,
                    UiTheme.accentWash(alpha, 0.22f));
            Ui.hairline(railX + squeeze, top, g.railW - squeeze * 2f, railRowH + stretch, g.radiusRow,
                    UiTheme.accent((int) (alpha * 0.65f)));
            Ui.fill(railX + squeeze + g.scaled(1.5f), top + g.scaled(3.5f), g.scaled(2f),
                    Math.max(g.scaled(4f), railRowH + stretch - g.scaled(7f)), g.scaled(1f), UiTheme.accentLift(alpha));
        }

        for (int i = 0; i < count; i++) {
            float ry = railRowY(i, g);
            float rh = railRowH(i);

            if (i == HEAD_ROW) {
                Ui.caps(Lang.t("rail.tools"), railX + g.scaled(6f),
                        ry + g.scaled(1f), rh, g.microSize, UiTheme.textGhost(tint));
                continue;
            }
            if (i == COSMETICS_HEAD_ROW) {
                Ui.caps(Lang.t("rail.cosmetics"), railX + g.scaled(6f),
                        ry + g.scaled(1f), rh, g.microSize, UiTheme.textGhost(tint));
                continue;
            }

            boolean enabled = CategoryStyle.available(railCategory(i));
            boolean active = enabled && !locked && i == railRow;
            float hover = enabled ? railHover[i].get() : 0f;
            tint = enabled ? alpha : (int) (alpha * 0.65f);

            if (!active && hover > 0.01f) {
                Ui.hover(railX, ry, g.railW, rh, g.radiusRow, alpha, hover);
            }

            float near = locked || !enabled ? 0f : Ease.clamp01(1f - Math.abs(railLead.get() - i));
            int labelColor = UiTheme.mix(UiTheme.mix(UiTheme.textFaint(tint), UiTheme.text(tint), Math.max(0.2f, hover)),
                    UiTheme.text(tint), near);
            int iconColor = UiTheme.mix(labelColor, UiTheme.accentLift(tint), near);

            float iconX = railX + g.scaled(6f);
            railIcon(i).drawInRow(iconX, ry, rh, g.iconChip, iconColor);

            float labelX = iconX + g.iconChip + g.scaled(3.8f);
            float labelRight = railX + g.railW - g.scaled(4f);
            Ui.titleClipRow(railLabel(i), labelX, ry, rh,
                    Math.max(g.scaled(8f), labelRight - labelX), g.tabSize, labelColor);
            if (!enabled) {
                float width = Math.min(labelRight - labelX, Ui.titleWidth(railLabel(i), g.tabSize));
                Ui.fill(labelX, ry + rh * 0.5f, width, g.scaled(0.65f), 0f, UiTheme.textFaint(tint));
                if (Ui.hit(mouseX, mouseY, railX, ry, g.railW, rh)) setTooltip(Lang.t("cat.unavailable"));
            }

        }
    }

    private float railSlot(float pill, int count, GuiLayout g) {
        pill = Math.max(0f, Math.min(count - 1, pill));
        int low = (int) pill, high = Math.min(count - 1, low + 1);
        return railRowY(low, g) + (railRowY(high, g) - railRowY(low, g)) * (pill - low);
    }

    private void renderPage(ModuleCategory page, float mouseX, float mouseY, int alpha, GuiLayout g) {
        float scroll = listScroll.get();
        Ui.clipStart(listX - g.scaled(2f), listBodyY - g.scaled(2f), listW + g.scaled(8f), listH + g.scaled(4f));
        if (page == ModuleCategory.MACROS) {
            pageContentH = macrosPage.render(listX, listBodyY, listW, listH, scroll, mouseX, mouseY,
                    gridReveal.get(), alpha, g);
        } else if (page == ModuleCategory.WAYPOINTS) {
            pageContentH = waypointsPage.render(listX, listBodyY, listW, listH, scroll, mouseX, mouseY,
                    gridReveal.get(), alpha, g);
        } else {
            pageContentH = themePage.render(listX, listBodyY, listW, listH, scroll, mouseX, mouseY,
                    gridReveal.get(), alpha, lastDelta, g);
        }
        Ui.clipEnd();

        if (pageContentH > listH + 0.5f) {
            Ui.scrollbar(listX + listW + g.scaled(3.5f), listBodyY, listH,
                    pageContentH, scroll, g.scaled(1.6f), alpha);
        }
    }

    private void renderEmptyState(Icon icon, String title, String hint, int alpha, GuiLayout g) {
        float centerX = listX + listW * 0.5f;
        float centerY = listBodyY + Math.min(listH * 0.44f, g.scaled(96f));
        icon.drawCentered(centerX, centerY - g.scaled(11f), g.iconLg,
                UiTheme.icon(alpha));
        Ui.titleCentered(title, centerX, centerY, g.tabSize, UiTheme.text(alpha));
        float hintY = centerY + g.scaled(9f);
        for (String line : Ui.wrap(hint, listW - g.scaled(12f), g.metaSize, 3)) {
            Ui.textCentered(line, centerX, hintY, g.metaSize, UiTheme.textFaint(alpha));
            hintY += Ui.textHeight(g.metaSize) + g.scaled(2f);
        }
    }

    private void renderModuleHead(int alpha, GuiLayout g) {
        String title = Lang.t("search.results");
        float y = listBodyY - g.scaled(18f), rowH = g.scaled(14f), tx = listX + g.scaled(2f);
        Ui.boldClipRow(title, tx, y, rowH, listW, g.headSize, UiTheme.text(alpha));
        if (searching()) {
            Ui.textRow(String.valueOf(visible.size()), tx + Ui.boldWidth(title, g.headSize) + g.scaled(5f), y, rowH,
                    g.metaSize, UiTheme.textFaint(alpha));
        }
        Ui.divider(listX, y + rowH + g.scaled(1f), listW * headIn.get(), alpha);
    }

    private boolean wardrobe() {
        return !searching() && visible.size() == 1 && visible.get(0).gallery() != null;
    }

    private void renderModuleGrid(DrawContext context, float mouseX, float mouseY, int alpha, GuiLayout g) {
        if (wardrobe()) {
            ModuleRow row = visible.get(0);
            row.update(lastDelta, false, g);
            float scroll = listScroll.get();
            Ui.clipStart(listX - g.scaled(1f), listBodyY - g.scaled(2f), listW + g.scaled(6f), listH + g.scaled(4f));
            row.renderGallery(context, listX, listBodyY - scroll, listW, (int) (alpha * g.staggerIn(0, gridReveal.get())),
                    mouseX, mouseY, lastDelta, g);
            Ui.clipEnd();
            if (listContentH > listH + 0.5f) {
                Ui.scrollbar(listX + listW + g.scaled(4f), listBodyY, listH,
                        listContentH, scroll, g.scaled(1.8f), alpha);
            }
            return;
        }
        if (visible.isEmpty()) {
            for (ModuleRow row : rows.values()) row.update(lastDelta, false, g);
            if (searching()) {
                renderEmptyState(Icon.SEARCH, Lang.t("modules.empty"), Lang.t("modules.empty.hint"), alpha, g);
            } else if (favorites()) {
                renderEmptyState(Icon.STAR, Lang.t("fav.empty"), Lang.t("fav.empty.hint"), alpha, g);
            } else {
                renderEmptyState(Icon.GRID, Lang.t("cat.empty"), Lang.t("cat.empty.hint"), alpha, g);
            }
            return;
        }

        boolean overList = Ui.hit(mouseX, mouseY, listX, listBodyY, listW, listH);
        float scroll = listScroll.get();
        float step = rowStep(g);
        float slack = g.scaled(4f);
        float reveal = gridReveal.get();

        Ui.clipStart(listX - g.scaled(1f), listBodyY - g.scaled(2f), listW + g.scaled(6f), listH + g.scaled(4f));
        for (int i = 0; i < visible.size(); i++) {
            int line = i / listColumns;
            int column = i % listColumns;
            float ry = listBodyY + line * step - scroll;
            ModuleRow row = visible.get(i);

            if (ry + g.moduleRowH < listBodyY - slack || ry > listBodyY + listH + slack) {
                row.update(lastDelta, false, g);
                continue;
            }

            float rx = listX + column * (listColW + g.moduleColGap);
            boolean hovered = overList && row.overCard(mouseX, mouseY, rx, ry, listColW, g);
            row.update(lastDelta, hovered, g);

            float in = g.staggerIn(i, reveal);
            float drift = Ui.motion() ? (1f - in) * g.scaled(4f) * gridDirection : 0f;
            row.render(rx + drift, ry, listColW,
                    (int) (alpha * in), mouseX, mouseY, g);
        }
        Ui.clipEnd();
        if (listContentH > listH + 0.5f) {
            Ui.scrollbar(listX + listW + g.scaled(4f), listBodyY, listH,
                    listContentH, scroll, g.scaled(1.8f), alpha);
        }
    }

    private boolean overBind(float mouseX, float mouseY, GuiLayout g) {
        return Ui.hit(mouseX, mouseY, panelBindX, panelRowY, panelBindW, g.scaled(11f));
    }

    private boolean overStar(float mouseX, float mouseY, GuiLayout g) {
        return Ui.hit(mouseX, mouseY, panelStarX, panelRowY, panelStarW, g.scaled(11f));
    }

    private boolean overReset(float mouseX, float mouseY, GuiLayout g) {
        return panelResetW > 0f && Ui.hit(mouseX, mouseY, panelResetX, panelRowY, panelResetW, g.scaled(11f));
    }

    private boolean overState(float mouseX, float mouseY, GuiLayout g) {
        return Ui.hit(mouseX, mouseY, panelStateX, panelStateY, ModuleRow.stateWidth(g), panelStateH);
    }

    private void renderPanel(DrawContext context, float mouseX, float mouseY, int alpha, GuiLayout g) {
        ModuleRow row = selectedRow();
        Ui.card(panelX, panelTop, panelW, panelH, g.radiusCard, alpha);

        float insetX = panelX + g.scaled(4f);
        float innerW = panelW - g.scaled(8f);

        if (row == null) {
            Icon.SETTINGS.drawCentered(panelX + panelW * 0.5f, panelTop + panelH * 0.5f - g.scaled(10f),
                    g.iconLg, UiTheme.icon(alpha));
            Ui.textCentered(Lang.t("panel.empty"), panelX + panelW * 0.5f,
                    panelTop + panelH * 0.5f, g.metaSize, UiTheme.textFaint(alpha));
            return;
        }

        ModuleStructure module = row.module();
        float swap = Ui.motion() ? Ease.clamp01(panelSwap.get()) : 1f;
        float head = Ease.outCubic(Ease.clamp01(swap / 0.6f));
        Render2D.pushTransform(0f, (1f - head) * g.scaled(5f), 0f, 0f, 1f);
        renderPanelHead(row, module, insetX, (int) (alpha * (0.2f + 0.8f * head)), mouseX, mouseY, g);
        Render2D.popTransform();
        Ui.divider(insetX, panelRowY + panelRowH + g.scaled(1.5f), innerW * (0.3f + 0.7f * head), alpha);

        if (activePreview != null && panelPreviewH > g.scaled(8f)) {
            Ui.sunken(insetX, panelPreviewY, innerW, panelPreviewH, g.radiusRow, (int) (alpha * 0.6f));
            if (previewsVisible()) {
                Ui.clipStart(insetX, panelPreviewY, innerW, panelPreviewH);
                try {
                    axelotol.util.render.PreviewHook.mark(module.getName());
                    activePreview.render(context, module, insetX, panelPreviewY, innerW, panelPreviewH,
                            mouseX, mouseY, alpha, g);
                    activePreview.controls(insetX, panelPreviewY, innerW, panelPreviewH, mouseX, mouseY, alpha, g);
                } catch (Exception ignored) {
                }
                Ui.clipEnd();
                Render2D.flushBatches();
            }
        }

        if (!row.hasVisibleSettings()) {
            Ui.textCentered(Lang.t("panel.no.settings"), panelX + panelW * 0.5f,
                    panelBodyY + panelBodyH * 0.5f - g.scaled(4f), g.metaSize, UiTheme.textFaint(alpha));
            return;
        }

        float scroll = panelScroll.get();
        Ui.clipStart(panelX, panelBodyY, panelW, panelBodyH);
        row.renderSettings(context, insetX, panelBodyY - scroll + g.scaled(1.5f), innerW,
                alpha, swap, mouseX, mouseY, lastDelta, g);
        Ui.clipEnd();
        edges(panelX, panelBodyY, panelW, panelBodyH, scroll, panelContentH - panelBodyH, alpha, g);
        if (Ui.hit(mouseX, mouseY, panelX, panelBodyY, panelW, panelBodyH)) {
            var component = row.componentAt(mouseX, mouseY);
            if (component != null) {
                var setting = component.getSetting();
                setTooltip(describe(setting.getDisplayName(), setting.getDescription()));
            }
        }
        if (panelContentH > panelBodyH + 0.5f) {
            Ui.scrollbar(panelX + panelW - g.scaled(2.4f), panelBodyY, panelBodyH,
                    panelContentH, scroll, g.scaled(1.6f), alpha);
        }
    }

    private static void edges(float x, float y, float w, float h, float scroll, float max, int alpha, GuiLayout g) {
        if (max <= 0.5f) return;
        float fade = g.scaled(12f), top = Ease.clamp01(scroll / fade), bottom = Ease.clamp01((max - scroll) / fade);
        int none = UiTheme.bg(0);
        if (top > 0.01f) {
            int dark = UiTheme.bg((int) (alpha * top));
            Render2D.gradientRect(x, y, w, fade, dark, dark, none, none, 0f);
        }
        if (bottom > 0.01f) {
            int dark = UiTheme.bg((int) (alpha * bottom));
            Render2D.gradientRect(x, y + h - fade, w, fade, none, none, dark, dark, 0f);
        }
    }

    private void renderPanelHead(ModuleRow row, ModuleStructure module,
                                 float insetX, int alpha, float mouseX, float mouseY, GuiLayout g) {
        float clusterX = panelResetW > 0f ? panelResetX : panelBindX;
        float clusterW = panelStarX + panelStarW - clusterX;
        float clusterH = g.scaled(11f);
        float clusterY = panelRowY;
        Ui.fill(clusterX, clusterY, clusterW, clusterH, g.radiusControl,
                UiTheme.raisedHi((int) (alpha * 0.6f)));
        if (panelResetW > 0f) renderResetSlot(clusterY, clusterH, alpha, g);
        renderBindSlot(row, clusterY, clusterH, alpha, g);
        renderStarSlot(module, clusterY, clusterH, alpha, g);

        float nameSize = g.headSize;
        float nameH = Math.max(g.scaled(12f), Ui.titleHeight(nameSize));
        float room = Math.max(g.scaled(12f), clusterX - g.scaled(6f) - insetX);
        Ui.boldClipRow(module.getName(), insetX, panelRowY, nameH, room, nameSize,
                UiTheme.text(alpha));

        float lineY = panelRowY + nameH + g.scaled(2f);
        for (String line : panelLines) {
            Ui.text(line, insetX, lineY, g.metaSize, UiTheme.textDim(alpha));
            lineY += Ui.textHeight(g.metaSize) + g.scaled(1.5f);
        }
        Ui.textClipRow(Lang.t(module.isState() ? "module.on" : "module.off"), insetX, panelStateY, panelStateH,
                panelStateX - insetX - g.scaled(5f), g.metaSize, module.isState() ? UiTheme.accentLift(alpha) : UiTheme.textDim(alpha));
        row.renderState(panelStateX, panelStateY, panelStateH, alpha, overState(mouseX, mouseY, g), g);
    }

    private void renderResetSlot(float y, float h, int alpha, GuiLayout g) {
        float hover = resetChip.get();
        if (hover > 0.5f) setTooltip(Lang.t("panel.reset"));
        if (hover > 0.01f) {
            Ui.hover(panelResetX, y, panelResetW, h, g.radiusControl, alpha, hover);
        }
        Icon.SYNC.drawInBox(panelResetX, y, panelResetW, h, g.iconSm,
                UiTheme.mix(UiTheme.icon(alpha), UiTheme.accentLift(alpha), Math.max(0.45f, hover)));
    }

    private void renderBindSlot(ModuleRow row, float y, float h, int alpha, GuiLayout g) {
        float hover = bindChip.get();
        boolean waiting = row.isBindMode();
        String bind = row.bindLabel();

        if (waiting) {
            Ui.activeFill(panelBindX, y, panelBindW, h, g.radiusControl, (int) (alpha * 0.94f));
        } else if (hover > 0.01f) {
            Ui.hover(panelBindX, y, panelBindW, h, g.radiusControl, alpha, hover);
        }

        if (hover > 0.5f) setTooltip(Lang.t(waiting ? "bind.wait" : "bind.tip"));

        int color = waiting ? UiTheme.onAccent(alpha)
                : UiTheme.mix(UiTheme.textFaint(alpha), UiTheme.text(alpha), Math.max(0.35f, hover));
        if (bind.isEmpty()) {
            Icon.KEYBOARD.drawInBox(panelBindX, y, panelBindW, h, g.iconSm, color);
        } else {
            Ui.titleCenteredRow(bind, panelBindX, y, panelBindW, h, g.scaled(5.2f), color);
        }
    }

    private void renderStarSlot(ModuleStructure module, float y, float h, int alpha, GuiLayout g) {
        float hover = starChip.get();
        boolean marked = module.isFavorite();
        if (hover > 0.5f) setTooltip(Lang.t(marked ? "fav.remove" : "fav.add"));
        if (hover > 0.01f) {
            Ui.hover(panelStarX, y, panelStarW, h, g.radiusControl, alpha, hover);
        }
        float t = Ui.motion() ? Ease.clamp01((System.currentTimeMillis() - starAt) / 120f) : 1f;
        float pop = 0.96f + 0.04f * Ease.outCubic(t);

        (marked ? Icon.STAR_FILL : Icon.STAR).drawInBox(panelStarX, y, panelStarW, h, g.iconSm * pop,
                UiTheme.mix(UiTheme.icon(alpha), UiTheme.iconOn(alpha),
                        Math.max(marked ? 1f : 0.15f, hover)));
    }

    private void applyTheme(String name) {
        Hud hud = Hud.getInstance();
        if (hud == null) return;
        hud.preset.selected(name);
        ThemePresets.Preset p = hud.activePreset();
        if (p != null) {
            hud.accent.setColor(p.accent());
            hud.accentSoft.setColor(p.accentSoft());
            hud.surface.setColor(p.surface());
            hud.surfaceVariant.setColor(p.surfaceVariant());
            hud.outline.setColor(p.outline());
            hud.textPrimary.setColor(p.textPrimary());
            hud.textMuted.setColor(p.textMuted());
        }
        Palette.refresh();
        axelotol.util.config.impl.theme.ThemeConfig.getInstance().markDirty();
        ConfigSystem system = ConfigSystem.getInstance();
        if (system != null) system.saveSoon();
        if (ThemePresets.isCustom(name)) focusAndShowModule(hud);
    }

    private void updateTooltip(float delta) {
        long now = System.currentTimeMillis();
        if (!pendingTooltip.equals(tooltipTarget)) {
            tooltipTarget = pendingTooltip;
            tooltipSince = now;
            tooltipAnim.set(0f);
        }
        if (tooltipTarget.isEmpty()) {
            tooltipAnim.set(0f);
        } else if (now - tooltipSince >= TOOLTIP_DELAY_MS) {
            activeTooltip = tooltipTarget;
            tooltipAnim.set(1f);
        }
        tooltipAnim.update(delta);
        if (tooltipAnim.get() <= 0.02f && tooltipTarget.isEmpty()) activeTooltip = "";

        String nextPreviewKey = pendingItemPreview == null ? "" : pendingItemPreview.title();
        if (!nextPreviewKey.equals(itemPreviewTarget)) {
            itemPreviewTarget = nextPreviewKey;
            itemPreviewSince = now;
            itemPreviewAnim.set(0f);
        }
        if (pendingItemPreview == null) {
            itemPreviewAnim.set(0f);
        } else if (now - itemPreviewSince >= 90L) {
            activeItemPreview = pendingItemPreview;
            itemPreviewAnim.set(1f);
        }
        itemPreviewAnim.update(delta);
        if (itemPreviewAnim.get() <= 0.02f && pendingItemPreview == null) activeItemPreview = null;
    }

    private void renderTooltip(DrawContext context, float vw, float vh, float mouseX, float mouseY,
                              float anim, GuiLayout g) {
        float previewShow = itemPreviewAnim.get() * anim;
        if (previewShow > 0.03f && activeItemPreview != null && !activeItemPreview.items().isEmpty()) {
            renderItemPreview(context, vw, vh, mouseX, mouseY, previewShow, g, activeItemPreview);
            return;
        }
        float show = tooltipAnim.get() * anim;
        if (show <= 0.03f || activeTooltip.isEmpty()) return;

        float textSize = g.metaSize;
        float padX = g.scaled(5f);
        float padY = g.scaled(4f);
        float maxWidth = Math.min(vw * 0.42f, g.scaled(240f));
        float lineHeight = Ui.textHeight(textSize);
        int limit = Math.max(1, (int) ((vh - padY * 2f - g.scaled(12f)) / (lineHeight + g.scaled(1.8f))));
        List<String> lines = Ui.wrap(activeTooltip, maxWidth - padX * 2f, textSize, limit);
        if (lines.isEmpty()) return;

        float widest = 0f;
        for (String line : lines) widest = Math.max(widest, Ui.textWidth(line, textSize));
        float boxW = widest + padX * 2f;
        float boxH = lines.size() * lineHeight + (lines.size() - 1) * g.scaled(1.8f) + padY * 2f;

        float offset = (1f - show) * g.scaled(3.5f);
        float boxX = mouseX + g.scaled(9f) + offset;
        float boxY = mouseY + g.scaled(8f) + offset;
        if (boxX + boxW > vw - g.scaled(4f)) boxX = mouseX - boxW - g.scaled(9f);
        if (boxY + boxH > vh - g.scaled(4f)) boxY = mouseY - boxH - g.scaled(8f);
        boxX = Math.max(g.scaled(4f), boxX);
        boxY = Math.max(g.scaled(4f), boxY);

        int alpha = (int) (255 * show);
        Ui.shadow(boxX, boxY, boxW, boxH, g.radiusCard, (int) (alpha * 0.6f));
        Ui.plate(boxX, boxY, boxW, boxH, g.radiusCard, alpha);

        float cursorY = boxY + padY;
        for (String line : lines) {
            Ui.text(line, boxX + padX, cursorY, textSize, UiTheme.text(alpha));
            cursorY += lineHeight + g.scaled(1.8f);
        }
    }

    private static String describe(String name, String description) {
        return description == null || description.isBlank() ? name : name + "\n" + description;
    }

    private void renderItemPreview(DrawContext context, float vw, float vh, float mouseX, float mouseY,
                                   float show, GuiLayout g, SelectSetting.ItemPreview preview) {
        List<ItemStack> items = preview.items();
        int count = items.size();
        int cols = Math.min(6, Math.max(1, count));
        int rows = (count + cols - 1) / cols;

        float pad = g.scaled(7f);
        float slotSize = g.scaled(20f);
        float gap = g.scaled(3.5f);
        float titleSize = g.settingNameSize;
        float subSize = g.metaSize;
        float titleH = Ui.textHeight(titleSize);
        boolean hasSub = preview.subtitle() != null && !preview.subtitle().isBlank();
        float subH = hasSub ? Ui.textHeight(subSize) + g.scaled(2f) : 0f;

        float gridW = cols * slotSize + (cols - 1) * gap;
        float gridH = rows * slotSize + (rows - 1) * gap;
        float textW = Math.max(
                Ui.titleWidth(preview.title(), titleSize),
                hasSub ? Ui.textWidth(preview.subtitle(), subSize) : 0f
        );
        float boxW = Math.max(gridW, textW) + pad * 2f;
        float headerGap = g.scaled(5.5f);
        float boxH = pad * 2f + titleH + subH + headerGap + gridH;

        float offset = (1f - show) * g.scaled(4f);
        float boxX = mouseX + g.scaled(11f) + offset;
        float boxY = mouseY + g.scaled(8f) + offset;
        if (boxX + boxW > vw - g.scaled(4f)) boxX = mouseX - boxW - g.scaled(11f);
        if (boxY + boxH > vh - g.scaled(4f)) boxY = mouseY - boxH - g.scaled(8f);
        boxX = Math.max(g.scaled(4f), boxX);
        boxY = Math.max(g.scaled(4f), boxY);

        int alpha = (int) (255 * show);
        Ui.shadow(boxX, boxY, boxW, boxH, g.radiusCard, (int) (alpha * 0.65f));
        Ui.plate(boxX, boxY, boxW, boxH, g.radiusCard, alpha);
        Ui.hairline(boxX, boxY, boxW, boxH, g.radiusCard, UiTheme.accentWash(alpha, 0.35f));

        float cy = boxY + pad;
        Ui.title(preview.title(), boxX + pad, cy, titleSize, UiTheme.text(alpha));
        cy += titleH;
        if (hasSub) {
            cy += g.scaled(1.5f);
            Ui.text(preview.subtitle(), boxX + pad, cy, subSize, UiTheme.textGhost(alpha));
            cy += Ui.textHeight(subSize);
        }
        cy += headerGap;

        float itemScale = (slotSize - g.scaled(4f)) / 16f;
        float itemOffset = (slotSize - 16f * itemScale) * 0.5f;
        for (int i = 0; i < count; i++) {
            int col = i % cols;
            int row = i / cols;
            float sx = boxX + pad + col * (slotSize + gap);
            float sy = cy + row * (slotSize + gap);
            Ui.inset(sx, sy, slotSize, slotSize, g.radiusControl, alpha);
            ItemRender.drawItemWithContext(context, items.get(i), sx + itemOffset, sy + itemOffset, itemScale, show);
        }
    }

    public void setTooltip(String text) {
        pendingTooltip = text != null && !text.isBlank() ? text : "";
    }

    public void setItemPreview(SelectSetting.ItemPreview preview) {
        pendingItemPreview = preview;
    }

    private boolean shiftDown() {
        long handle = mc.getWindow().getHandle();
        return GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
    }

    private boolean ctrlDown() {
        long handle = mc.getWindow().getHandle();
        return GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_CONTROL) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_CONTROL) == GLFW.GLFW_PRESS;
    }

    public boolean onMouseClicked(Click click, boolean doubled) {
        if (!isOpen() || closing) return false;

        float mouseX = toGuiX(click.x());
        float mouseY = toGuiY(click.y());
        int button = click.button();
        GuiLayout g = GuiLayout.INSTANCE;
        layout(g);

        if (bindingRow != null || bindOverlay.isVisible()) {
            if (bindingRow != null) bindOverlay.handleMouse(button, bindingRow.module(), this::stopBinding);
            return true;
        }
        ModuleRow capturing = capturingRow();
        if (capturing != null && capturing.mouseClickedBody(mouseX, mouseY, button)) return true;
        if (button == 0) {
            releasePreview();
            for (int i = 0; i < VIEW_ICONS.length; i++) {
                if (Ui.hit(mouseX, mouseY, viewTabX[i], viewY, viewTabWs[i], chipH)) {
                    switchView(View.values()[i]);
                    return true;
                }
            }
        }

        if (activeView == View.MANAGER) {
            manager.mouseClicked(mouseX, mouseY, button, viewportW(), viewportH(), g);
            return true;
        }

        if (search.mouseClicked(mouseX, mouseY, button, searchX, chipY, searchW, chipH, g)) {
            focusSearch(true);
            return true;
        }
        if (search.isFocused()) {
            focusSearch(false);
        }
        ModuleCategory page = page();
        ModuleRow current = selectedRow();
        if (panelW > 0f && current != null && activePreview != null
                && Ui.hit(mouseX, mouseY, panelX + g.scaled(4f), panelPreviewY, panelW - g.scaled(8f), panelPreviewH)) {
            current.releaseFocus();
            releasePreview();
            if (previewsVisible() && activePreview.click(mouseX - panelX - g.scaled(4f), mouseY - panelPreviewY,
                    button, panelW - g.scaled(8f), panelPreviewH, g)) {
                pressedPreview = activePreview;
                previewButton = button;
            }
            return true;
        }
        if (panelW > 0f && current != null && button == 0) {
            if (overReset(mouseX, mouseY, g)) {
                current.resetSettings();
                panelSwap.snap(0.35f);
                panelSwap.set(1f);
                return true;
            }
            if (overBind(mouseX, mouseY, g)) {
                startBinding(current);
                return true;
            }
            if (overStar(mouseX, mouseY, g)) {
                toggleFavorite(current.module());
                starAt = System.currentTimeMillis();
                return true;
            }
            if (overState(mouseX, mouseY, g)) {
                toggleModule(current);
                return true;
            }
        }

        if (panelW > 0f && current != null && Ui.hit(mouseX, mouseY, panelX, panelBodyY, panelW, panelBodyH)
                && current.mouseClickedBody(mouseX, mouseY, button)) {
            return true;
        }

        if (button == 0) {
            int rail = railHit(mouseX, mouseY, g);
            if (rail >= 0) {
                selectRail(rail);
                return true;
            }
        }

        if (!Ui.hit(mouseX, mouseY, listX, listBodyY, listW, listH)) {
            return true;
        }
        if (page == ModuleCategory.MACROS) {
            macrosPage.click(mouseX, mouseY, button, g);
        } else if (page == ModuleCategory.WAYPOINTS) {
            waypointsPage.click(mouseX, mouseY, button, g);
        } else if (page != null) {
            String theme = themePage.click(mouseX, mouseY);
            if (theme != null && button == 0) applyTheme(theme);
        } else {
            handleGridClick(mouseX, mouseY, button, g);
        }
        return true;
    }

    private int gridIndexAt(float mouseX, float mouseY, GuiLayout g) {
        int column = columnAt(mouseX, g);
        if (column < 0) return -1;

        float localY = mouseY - listBodyY + listScroll.get();
        if (localY < 0f) return -1;
        float step = rowStep(g);
        int line = (int) (localY / step);
        if (localY - line * step > g.moduleRowH) return -1;

        int index = line * listColumns + column;
        return index >= visible.size() ? -1 : index;
    }

    private int columnAt(float mouseX, GuiLayout g) {
        float localX = mouseX - listX;
        float columnStep = listColW + g.moduleColGap;
        int column = (int) (localX / columnStep);
        if (column < 0 || column >= listColumns) return -1;
        return localX - column * columnStep > listColW ? -1 : column;
    }

    private void handleGridClick(float mouseX, float mouseY, int button, GuiLayout g) {
        if (wardrobe()) {
            if (visible.get(0).galleryClick(mouseX, mouseY, button)) {
                axelotol.util.config.impl.cosmetics.CosmeticsConfig.getInstance().markDirty();
                ConfigSystem system = ConfigSystem.getInstance();
                if (system != null) system.saveSoon();
            }
            return;
        }
        int index = gridIndexAt(mouseX, mouseY, g);
        if (index < 0) return;

        ModuleRow row = visible.get(index);
        float rx = listX + (index % listColumns) * (listColW + g.moduleColGap);
        float ry = listBodyY + (index / listColumns) * rowStep(g) - listScroll.get();

        if (button == 0) {
            if (shiftDown()) {
                toggleFavorite(row.module());
            } else if (row.overTune(mouseX, mouseY, rx, ry, listColW, g)) {
                selectRow(row);
            } else {
                toggleModule(row);
            }
        } else if (button == 1) {
            selectRow(row);
        } else if (button == 2) {
            startBinding(row);
        }
    }

    public boolean onMouseReleased(Click click) {
        search.release();
        if (pressedPreview != null && click.button() == previewButton) releasePreview();
        if (!isOpen()) return false;
        float mouseX = toGuiX(click.x());
        float mouseY = toGuiY(click.y());
        if (activeView == View.MANAGER) {
            manager.mouseReleased();
            return true;
        }
        for (ModuleRow row : rows.values()) row.mouseReleased(mouseX, mouseY, click.button());
        return true;
    }

    public boolean onMouseDragged(Click click, double deltaX, double deltaY) {
        if (!isOpen() || closing) return false;
        if (activeView != View.MANAGER && search.mouseDragged(toGuiX(click.x()), searchX, GuiLayout.INSTANCE)) return true;
        if (pressedPreview != null && click.button() == previewButton) {
            pressedPreview.drag(toGuiX(deltaX), toGuiY(deltaY));
            return true;
        }
        float mouseX = toGuiX(click.x());
        float mouseY = toGuiY(click.y());
        if (activeView == View.MANAGER) {
            manager.mouseDragged(mouseX, mouseY, viewportW(), viewportH(), GuiLayout.INSTANCE);
            return true;
        }
        for (ModuleRow row : rows.values()) {
            if (row.mouseDragged(mouseX, mouseY, click.button(), deltaX, deltaY)) return true;
        }
        return true;
    }

    private void releasePreview() {
        if (pressedPreview == null) return;
        pressedPreview.release();
        pressedPreview = null;
    }

    public boolean onMouseScrolled(double rawX, double rawY, double horizontal, double vertical) {
        if (!isOpen() || closing) return false;
        float mouseX = toGuiX(rawX);
        float mouseY = toGuiY(rawY);
        GuiLayout g = GuiLayout.INSTANCE;

        if (activeView == View.MANAGER) {
            manager.mouseScrolled(mouseX, mouseY, vertical, viewportW(), viewportH(), g);
            return true;
        }

        ModuleCategory page = page();
        ModuleRow current = selectedRow();
        float panelScrollTop = panelPreviewH > 0f ? panelPreviewY : panelBodyY;
        float panelScrollH = panelBodyY + panelBodyH - panelScrollTop;
        if (panelW > 0f && current != null && Ui.hit(mouseX, mouseY, panelX, panelScrollTop, panelW, panelScrollH)) {
            if (Ui.hit(mouseX, mouseY, panelX, panelBodyY, panelW, panelBodyH)
                    && current.mouseScrolledBody(mouseX, mouseY, vertical)) return true;
            float max = Math.max(0f, panelContentH - panelBodyH);
            panelTargetScroll = Math.max(0f,
                    Math.min(max, panelTargetScroll - (float) vertical * g.scrollStep));
            return true;
        }

        if (Ui.hit(mouseX, mouseY, listX, listBodyY, listW, listH)) {
            float max = Math.max(0f, (page == null ? listContentH : pageContentH) - listH);
            listTargetScroll = Math.max(0f,
                    Math.min(max, listTargetScroll - (float) vertical * g.scrollStep));
            return true;
        }

        if (Ui.hit(mouseX, mouseY, railX, railY, g.railW, railH)) {
            selectRail(railRow + (int) Math.signum(vertical) * -1);
            return true;
        }
        return true;
    }

    public boolean onKeyPressed(int action, KeyInput input) {
        if (!capturesInput() || closing) return false;

        ModuleRow typingRow = capturingRow();

        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            if (action != GLFW.GLFW_PRESS) return true;
            releasePreview();
            if (bindingRow != null) {
                stopBinding();
                return true;
            }
            if (typingRow != null) {
                typingRow.keyPressed(input.key(), input.scancode(), input.modifiers());
                typingRow.releaseFocus();
                return true;
            }
            if (activeView == View.MANAGER && manager.isEditing()) {
                manager.keyPressed(input.key(), input.scancode(), input.modifiers());
                return true;
            }
            if (search.isFocused() || searching()) {
                search.reset();
                focusSearch(false);
                return true;
            }
            close();
            return true;
        }

        if (action == GLFW.GLFW_REPEAT) {
            if (typingRow != null) {
                typingRow.keyPressed(input.key(), input.scancode(), input.modifiers());
                return true;
            }
            if (activeView == View.MANAGER && manager.isEditing()) {
                return manager.keyPressed(input.key(), input.scancode(), input.modifiers());
            }
            if (search.isFocused()) {
                if (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER) return true;
                if (input.key() == GLFW.GLFW_KEY_UP || input.key() == GLFW.GLFW_KEY_DOWN) {
                    moveSelection(input.key() == GLFW.GLFW_KEY_DOWN ? 1 : -1);
                } else editSearch(input.key(), input.modifiers());
                return true;
            }
            return bindingRow != null;
        }

        if (action != GLFW.GLFW_PRESS) {
            return typingRow != null || search.isFocused() || bindingRow != null;
        }

        if (bindingRow != null) {
            bindOverlay.handleKey(input.key(), input.modifiers(), bindingRow.module(), this::stopBinding);
            return true;
        }

        if (activeView != View.MANAGER && input.key() == GLFW.GLFW_KEY_F
                && (input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) {
            search.selectAll();
            focusSearch(true);
            return true;
        }
        if (typingRow != null) {
            typingRow.keyPressed(input.key(), input.scancode(), input.modifiers());
            return true;
        }

        boolean plainTab = input.key() == GLFW.GLFW_KEY_TAB
                && (input.modifiers() & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SHIFT | GLFW.GLFW_MOD_ALT)) == 0;
        if (plainTab && !search.isFocused()
                && !(activeView == View.MANAGER && manager.isEditing())) {
            int next = (activeView.ordinal() + 1) % View.values().length;
            switchView(View.values()[next]);
            return true;
        }

        if (activeView == View.MANAGER) {
            return manager.keyPressed(input.key(), input.scancode(), input.modifiers());
        }

        if (search.isFocused()) {
            if (input.key() == GLFW.GLFW_KEY_UP || input.key() == GLFW.GLFW_KEY_DOWN) {
                moveSelection(input.key() == GLFW.GLFW_KEY_DOWN ? 1 : -1);
                return true;
            }
            if (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER) {
                ModuleRow row = selectedRow();
                if (row != null) {
                    if ((input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) toggleModule(row);
                    else {
                        focusSearch(false);
                        selectRow(row);
                    }
                }
                return true;
            }
            editSearch(input.key(), input.modifiers());
            return true;
        }

        if (input.key() == GLFW.GLFW_KEY_F) {
            toggleFavoritesOnly();
            return true;
        }
        if (input.key() >= GLFW.GLFW_KEY_1 && input.key() <= GLFW.GLFW_KEY_9) {
            int index = input.key() - GLFW.GLFW_KEY_1;
            if (index < TAB_COUNT) {
                selectRail(index);
                return true;
            }
            int uIdx = index - TAB_COUNT;
            if (uIdx < UTILS.length) {
                selectRail(UTIL_ROW + uIdx);
                return true;
            }
            int cIdx = uIdx - UTILS.length;
            if (cIdx < COSMETIC_CATEGORIES.length) {
                selectRail(COSMETIC_ROW + cIdx);
                return true;
            }
        }
        if (input.key() == GLFW.GLFW_KEY_LEFT || input.key() == GLFW.GLFW_KEY_RIGHT) {
            if (!searching()) {
                int next = railRow + (input.key() == GLFW.GLFW_KEY_RIGHT ? 1 : -1);
                if (isHeaderRow(next)) next += (input.key() == GLFW.GLFW_KEY_RIGHT ? 1 : -1);
                selectRail(next);
                return true;
            }
        }
        if (input.key() == GLFW.GLFW_KEY_UP || input.key() == GLFW.GLFW_KEY_DOWN) {
            moveSelection(input.key() == GLFW.GLFW_KEY_DOWN ? 1 : -1);
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER) {
            ModuleRow row = selectedRow();
            if (row != null) toggleModule(row);
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_B) {
            ModuleRow row = selectedRow();
            if (row != null) {
                startBinding(row);
                return true;
            }
        }
        ModuleRow current = selectedRow();
        return current != null && current.keyPressed(input.key(), input.scancode(), input.modifiers());
    }

    private ModuleRow capturingRow() {
        if (activeView == View.MANAGER) return null;
        for (ModuleRow row : rows.values()) {
            if (row.isSelected() && row.isCapturingKeys()) return row;
        }
        return null;
    }

    private ModuleRow selectedRow() {
        for (ModuleRow row : visible) {
            if (row.isSelected()) return row;
        }
        return null;
    }

    private void moveSelection(int direction) {
        if (visible.isEmpty()) return;
        ModuleRow current = selectedRow();
        int index = current == null ? -1 : visible.indexOf(current);
        int step = Math.max(1, listColumns);
        int next = index < 0
                ? (direction > 0 ? 0 : visible.size() - 1)
                : Math.max(0, Math.min(visible.size() - 1, index + direction * step));
        selectRow(visible.get(next));
    }

    public boolean onCharTyped(CharInput input) {
        if (!capturesInput()) return false;
        char character = (char) input.codepoint();
        if (bindingRow != null) return true;

        ModuleRow typingRow = capturingRow();
        if (typingRow != null) {
            typingRow.charTyped(character, input.modifiers());
            return true;
        }

        if (activeView == View.MANAGER) {
            return manager.charTyped(character, input.modifiers()) || manager.isEditing();
        }
        if (search.isFocused()) {
            String before = searchQuery();
            if (search.charTyped(character) && !before.equals(searchQuery())) refreshVisible();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        return onMouseClicked(click, doubled);
    }

    @Override
    public boolean mouseReleased(Click click) {
        return onMouseReleased(click);
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        return onMouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        return onMouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (onKeyPressed(GLFW.GLFW_PRESS, input)) return true;
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        return onCharTyped(input);
    }

    @Override
    public void close() {
        close(true);
    }

    public void close(boolean lockCursor) {
        if (!closing) {
            releasePreview();
            closing = true;
            persist();
            ConfigSystem system = ConfigSystem.getInstance();
            if (system != null) system.saveSoon();
            manager.resetInput();
            search.setFocused(false);
            blockMovement();
            openAnim.setDirection(Direction.BACKWARDS).reset();
            if (mc.currentScreen == this) {
                mc.setScreen(parentScreen);
            }
            if (parentScreen == null && lockCursor) lockGameCursor();
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
