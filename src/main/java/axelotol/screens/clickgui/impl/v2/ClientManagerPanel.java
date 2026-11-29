package axelotol.screens.clickgui.impl.v2;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;
import axelotol.AxelotolClient;
import axelotol.screens.clickgui.ClickGui;
import axelotol.util.config.ConfigSystem;
import axelotol.util.config.impl.bind.BindConfig;
import axelotol.util.config.impl.client.ClientConfig;
import axelotol.util.config.impl.prefix.PrefixConfig;
import axelotol.util.lang.Lang;
import axelotol.util.lang.LangFlag;
import axelotol.util.lang.Language;
import axelotol.util.mods.cloud.CloudSystem;
import axelotol.util.render.Render2D;
import axelotol.util.render.font.Fonts;
import axelotol.util.render.icon.Icon;
import axelotol.util.render.shader.Scissor;
import axelotol.util.string.KeyHelper;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import axelotol.modules.module.script.ScriptDocs;
import axelotol.modules.module.script.ScriptProfiler;
import axelotol.util.config.storage.AxelotolPaths;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class ClientManagerPanel {
    private static final Set<String> RESERVED_FILE_NAMES = Set.of(
            "CON", "PRN", "AUX", "NUL", "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
            "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9"
    );
    private enum Tab {
        CONFIGS(Icon.FOLDER, "tab.configs"),
        SCRIPTS(Icon.CODE, "tab.scripts"),
        STUDIO(Icon.PALETTE, "tab.studio"),
        CLOUD(Icon.CLOUD, "tab.cloud"),
        CHAT(Icon.CHAT, "tab.chat"),
        SETTINGS(Icon.SETTINGS, "tab.settings");

        final Icon icon;
        final String key;

        Tab(Icon icon, String key) {
            this.icon = icon;
            this.key = key;
        }

        String label() {
            return Lang.t(key);
        }
    }

    private enum Pref {
        GUI_BLUR("settings.blur.gui"), HUD_BLUR("settings.blur.hud"), SHADOWS("settings.shadows"), MOTION("settings.motion");

        final String key;

        Pref(String key) {
            this.key = key;
        }

        boolean on(ClientConfig config) {
            return switch (this) {
                case GUI_BLUR -> config.isGuiBlur();
                case HUD_BLUR -> config.isHudBlur();
                case SHADOWS -> config.isShadows();
                case MOTION -> config.isReducedMotion();
            };
        }

        void flip(ClientConfig config) {
            switch (this) {
                case GUI_BLUR -> config.setGuiBlur(!config.isGuiBlur());
                case HUD_BLUR -> config.setHudBlur(!config.isHudBlur());
                case SHADOWS -> config.setShadows(!config.isShadows());
                case MOTION -> config.setReducedMotion(!config.isReducedMotion());
            }
        }
    }

    private enum InputKind {
        NONE, CONFIG, SCRIPT_NAME, SCRIPT_EVAL, PREFIX
    }

    private enum ScriptFilter {
        ALL("Все"), LIVE("Вкл"), ERRORS("Ошибки"), DISABLED("Откл"), CONSOLE("Консоль");

        final String label;

        ScriptFilter(String label) {
            this.label = label;
        }
    }

    private static final String[] SCRIPT_PRESETS = {"basic", "hud", "esp3d", "pvp", "command", "shader"};
    private static final String[] SCRIPT_PRESET_LABELS = {"Базовый", "HUD", "3D ESP", "PvP", "Команда", "Шейдер"};
    private static final String[] SNIPPET_LABELS = {"onTick", "onRender2d", "onRender3d", "hud.widget", "commands", "tasks.cooldown"};
    private static final String[] SNIPPET_BODIES = {
            "    onTick: function () {\n        if (!me.present()) return;\n    },",
            "    onRender2d: function () {\n        if (!me.present()) return;\n        gfx.text(client.fps() + \" FPS\", 12, 12, 6, theme.text(255));\n    },",
            "    onRender3d: function () {\n        var t = combat.target();\n        if (t) r3d.entity(t, color.hex(\"#E8E8ED\"), 1.4, false);\n    },",
            "        hud.widget(\"MyHud\", 16, 16, 150, 36, function (w, ctx, a) {\n            gfx.glass(w.getX(), w.getY(), w.getWidth(), w.getHeight(), 8, a);\n            gfx.bold(me.name(), w.getX() + 10, w.getY() + 10, 6, theme.text(a));\n        });",
            "    commands: {\n        ping: {\n            description: \"Показать пинг\",\n            run: function (args, raw) { chats.ok(\"Ping: \" + net.ping() + \"ms\"); }\n        }\n    },",
            "        if (tasks.cooldown(\"action\", 2000)) {\n            notify(\"Сработало\");\n        }"
    };

    private float boundsX;
    private float boundsY;
    private float boundsW;
    private float boundsH;

    private final Map<Tab, Float> scroll = new EnumMap<>(Tab.class);
    private final Map<Tab, Float> targetScroll = new EnumMap<>(Tab.class);
    private final Map<Tab, Float> measuredContent = new EnumMap<>(Tab.class);
    private final Spring tabReveal = new Spring(1f, 24f);
    private final Spring tabPill = new Spring(0f, 26f);
    private final Spring tabTail = new Spring(0f, 11f);
    private float lastDt = 0.016f;
    private final Map<Tab, Spring> tabHover = new EnumMap<>(Tab.class);
    private final Spring saveHover = new Spring(0f, 18f);
    private final Map<Pref, Spring> prefToggle = new EnumMap<>(Pref.class);
    private final SearchField filter = new SearchField();
    private float filterX, filterY, filterW, filterH;
    private Tab activeTab = Tab.CONFIGS;
    private InputKind focusedInput = InputKind.NONE;
    private String configInput = "";
    private String scriptName = "";
    private String scriptEvalInput = "";
    private String prefixInput = "";
    private ScriptFilter scriptFilter = ScriptFilter.ALL;
    private int scriptPresetIdx = 0;
    private int editorSnippetIdx = 0;
    private boolean editorConsoleOpen = false;
    private boolean bindingGui;
    private List<axelotol.modules.module.ScriptModule> scriptSnapshot = List.of();
    private String notice = "";
    private boolean noticeGood;
    private long noticeUntil;
    private boolean draggingScrollbar;
    private float scrollbarDragOffset;
    private boolean inputSelectedAll;
    private String pendingConfirmation = "";
    private long confirmationUntil;
    private List<axelotol.util.config.profile.ProfileManager.ProfileInfo> configSnapshot = List.of();
    private long snapshotRefreshAt;
    private boolean inEditor = false;
    private axelotol.modules.module.ScriptModule editingScript = null;
    private final List<String> editorLines = new ArrayList<>();
    private int cursorLine = 0;
    private int cursorCol = 0;
    private int anchorLine = -1;
    private int anchorCol = 0;
    private boolean editorSelecting;
    private boolean editorDirty;
    private long editorUndoAt;
    private long editorExitArmed;
    private final Deque<Snap> editorUndo = new ArrayDeque<>();
    private final Deque<Snap> editorRedo = new ArrayDeque<>();
    private float editorScroll = 0f;
    private float targetEditorScroll = 0f;
    private float editorScrollX;
    private float codeX, codeY, codeW, codeH;
    private final CodeText codeText = new CodeText();
    private final SearchField editorFind = new SearchField();
    private boolean findOpen, editorWide;
    private String findStatus = "";
    private GuiLayout lastLayout;
    private float lastLh = 0f;
    private float lastVw = 960f;
    private final LiveChatPane chatPane = new LiveChatPane();
    private final CloudPage cloudPage = new CloudPage(this::flushCloudSelection, this::applyCloudRestore);
    private final TextureStudioPage studioPage = new TextureStudioPage(this::notice);
    private final boolean preview;

    public ClientManagerPanel() {
        this(false);
    }

    public ClientManagerPanel(boolean preview) {
        this.preview = preview;
        for (Tab tab : Tab.values()) {
            scroll.put(tab, 0f);
            targetScroll.put(tab, 0f);
            measuredContent.put(tab, 0f);
            tabHover.put(tab, new Spring(0f, 19f));
        }
        for (Pref pref : Pref.values()) {
            prefToggle.put(pref, new Spring(pref.on(ClientConfig.getInstance()) ? 1f : 0f, 24f));
        }
        refreshSnapshots(true);
    }

    public void update(float dt, float vw, float vh, GuiLayout g) {
        this.lastLayout = g;
        this.lastVw = vw;
        this.lastDt = dt;
        this.lastLh = scrollAreaH(panelH(vh, g), g);
        refreshSnapshots(false);
        for (Tab tab : Tab.values()) {
            float current = scroll.get(tab);
            float target = targetScroll.get(tab);
            current += (target - current) * Math.min(1f, dt * 13f);
            scroll.put(tab, current);
        }
        tabReveal.update(dt);
        filter.update(dt);
        studioPage.update(dt);
        tabPill.set(activeTab.ordinal()).update(dt);
        tabTail.set(activeTab.ordinal()).update(dt);
        for (Spring hover : tabHover.values()) hover.update(dt);
        saveHover.update(dt);
        for (Pref pref : Pref.values()) prefToggle.get(pref).toward(pref.on(ClientConfig.getInstance())).update(dt);
        clampScroll(activeTab, lastLh);

        if (editorVisible()) {
            editorFind.update(dt);
            float current = editorScroll;
            float target = targetEditorScroll;
            current += (target - current) * Math.min(1f, dt * 13f);
            editorScroll = current;
            clampEditorScroll(codeH > 0f ? codeH : lastLh, g);
        }
    }

    public boolean wantsFloatingDock(float vw, GuiLayout g) {
        return !preview && activeTab == Tab.STUDIO && TextureStudioPage.canFloatDock(vw, g);
    }

    public float floatingDockWidth(float vw, GuiLayout g) {
        return TextureStudioPage.floatingDockWidth(vw, g);
    }

    public void renderFloatingDock(float x, float y, float w, float h, float mx, float my, int alpha, GuiLayout g) {
        studioPage.renderFloatingDock(x, y, w, h, mx, my, alpha, g);
    }

    public void render(DrawContext ctx, float vw, float vh, float mx, float my, float delta, int guiScale, float alpha, GuiLayout g) {
        this.lastVw = vw;
        int baseA = (int) (255 * alpha);
        if (baseA <= 0) return;

        float px = panelX(vw, g);
        float py = panelY(vh, g);
        float pw = panelW(vw, g);
        float ph = panelH(vh, g);
        if (!editorVisible() || !editorWide) renderRail(px, py, ph, mx, my, baseA, g);
        renderHead(px, py, pw, mx, my, baseA, g);
        float reveal = Ease.outCubic(tabReveal.get());
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(0f, Ui.motion() ? (1f - reveal) * g.scaled(5f) : 0f);
        renderActiveTab(ctx, px, py, pw, ph, mx, my, guiScale, (int) (baseA * (0.2f + reveal * 0.8f)), g);
        ctx.getMatrices().popMatrix();
        Render2D.flushBatches();
        renderNotice(px, py, pw, ph, baseA, g);
    }

    public boolean mouseClicked(float mx, float my, int button, float vw, float vh, GuiLayout g) {
        if (activeTab == Tab.STUDIO && studioPage.inDock(mx, my)) {
            focusedInput = InputKind.NONE;
            bindingGui = false;
            filter.setFocused(false);
            inputSelectedAll = false;
            draggingScrollbar = false;
            return studioPage.clickDock(mx, my, button);
        }

        float px = panelX(vw, g);
        float py = panelY(vh, g);
        float pw = panelW(vw, g);
        float ph = panelH(vh, g);

        if (!inside(mx, my, px, py, pw, ph)) {
            focusedInput = InputKind.NONE;
            bindingGui = false;
            filter.setFocused(false);
            inputSelectedAll = false;
            draggingScrollbar = false;
            return false;
        }

        if (filterable() && filter.mouseClicked(mx, my, button, filterX, filterY, filterW, filterH, g)) {
            focusedInput = InputKind.NONE;
            resetScroll();
            return true;
        }
        filter.setFocused(false);
        if (button == 0) {
            int rail = railHit(mx, my, px, py, g);
            if (rail >= 0) {
                switchTab(Tab.values()[rail]);
                return true;
            }
            if (handleRailFootClick(mx, my, px, py, ph, g)) return true;
        }
        if (button == 0 && !editorVisible() && handleScrollbarClick(mx, my, px, py, pw, ph, g)) return true;

        boolean handled = switch (activeTab) {
            case CONFIGS -> handleConfigClick(mx, my, button, px, py, pw, ph, g);
            case SCRIPTS -> inEditor ? handleEditorClick(mx, my, button, px, py, pw, ph, g) : handleScriptsClick(mx, my, button, px, py, pw, ph, g);
            case STUDIO -> studioPage.click(mx, my, button);
            case CLOUD -> cloudPage.click(mx, my, button);
            case CHAT -> chatPane.click(mx, my, button, g);
            case SETTINGS -> handleSettingsClick(mx, my, button, px, py, pw, ph, g);
        };

        if (!handled && button == 0) {
            focusedInput = InputKind.NONE;
            bindingGui = false;
            inputSelectedAll = false;
        }
        return true;
    }

    public boolean mouseScrolled(float mx, float my, double vertical, float vw, float vh, GuiLayout g) {
        if (activeTab == Tab.CHAT) return chatPane.scroll(mx, my, vertical, g);
        if (activeTab == Tab.CLOUD) return cloudPage.scroll(mx, my, vertical, g);
        if (activeTab == Tab.STUDIO) return studioPage.scroll(mx, my, vertical, g);
        float px = panelX(vw, g);
        float py = panelY(vh, g);
        float pw = panelW(vw, g);
        float ph = panelH(vh, g);
        float lx = listX(px, g);
        float ly = editorVisible() ? listY(py, g) : scrollAreaY(py, g);
        float lw = listW(pw, g);
        float lh = editorVisible() ? listHeight(ph, g) : scrollAreaH(ph, g);

        if (!inside(mx, my, px, py, pw, ph) || !inside(mx, my, lx, ly, lw, lh)) {
            return false;
        }

        if (editorVisible()) {
            if (shiftDown()) editorScrollX = Math.clamp(editorScrollX - (float) vertical * g.scaled(28f), 0f,
                    Math.max(0f, codeText.width() - codeW + gutterW(g) + g.scaled(10f)));
            else targetEditorScroll += (float) vertical * g.scaled(30f);
            clampEditorScroll(codeH, g);
            return true;
        }

        float target = targetScroll.get(activeTab) + (float) vertical * g.scaled(28f);
        targetScroll.put(activeTab, target);
        clampScroll(activeTab, lh);
        return true;
    }

    public boolean mouseDragged(float mx, float my, float vw, float vh, GuiLayout g) {
        if (filter.mouseDragged(mx, filterX, g)) return true;
        if (editorVisible() && findOpen && editorFind.mouseDragged(mx, listX(panelX(vw, g), g), g)) return true;
        if (activeTab == Tab.CHAT) return chatPane.drag(mx, g);
        if (activeTab == Tab.STUDIO) return studioPage.drag(mx, my, g);
        if (draggingScrollbar) {
            if (editorVisible()) {
                moveEditorScroll(my - scrollbarDragOffset, g);
                return true;
            }
            float py = panelY(vh, g);
            float ph = panelH(vh, g);
            updateScrollFromMouse(my - scrollbarDragOffset, scrollAreaY(py, g), scrollAreaH(ph, g), g);
            return true;
        }
        if (!editorVisible() || !editorSelecting) return false;
        beginSel();
        cursorLine = rowAt(my, codeY, g);
        cursorCol = colAt(lineAt(cursorLine), mx - textX(codeX, g) + editorScrollX, codeSize(g));
        clampCursor();
        keepCursorVisible();
        return true;
    }

    public void mouseReleased() {
        filter.release();
        editorFind.release();
        draggingScrollbar = false;
        editorSelecting = false;
        chatPane.release();
        cloudPage.release();
        studioPage.release();
    }

    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (bindingGui) {
            bindingGui = false;
            if (keyCode != GLFW.GLFW_KEY_ESCAPE && keyCode != GLFW.GLFW_KEY_UNKNOWN) {
                BindConfig.getInstance().setKeyAndSave(keyCode);
                notice(Lang.t("settings.key.done") + " " + KeyHelper.getKeyName(keyCode), true);
            }
            return true;
        }
        if (activeTab == Tab.CHAT && chatPane.key(keyCode, modifiers)) return true;
        if (activeTab == Tab.CLOUD && cloudPage.key(keyCode, modifiers)) return true;
        if (activeTab == Tab.STUDIO && studioPage.key(keyCode, modifiers)) return true;
        if (editorVisible()) return editorKey(keyCode, modifiers);
        boolean managerControl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
        if (managerControl && keyCode == GLFW.GLFW_KEY_F && filterable()) {
            focusedInput = InputKind.NONE;
            filter.selectAll();
            return true;
        }
        if (filter.isFocused()) {
            String before = filter.query();
            filter.keyPressed(keyCode, modifiers);
            if (!before.equals(filter.query())) resetScroll();
            return true;
        }
        if (focusedInput == InputKind.NONE && managerControl
                && keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_9) {
            int index = keyCode - GLFW.GLFW_KEY_1;
            Tab[] tabs = Tab.values();
            if (index < tabs.length) switchTab(tabs[index]);
            return true;
        }
        if (focusedInput == InputKind.NONE && managerControl && keyCode == GLFW.GLFW_KEY_TAB) {
            Tab[] tabs = Tab.values();
            int direction = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0 ? -1 : 1;
            int index = Math.floorMod(activeTab.ordinal() + direction, tabs.length);
            switchTab(tabs[index]);
            return true;
        }
        if (focusedInput == InputKind.NONE && managerControl && keyCode == GLFW.GLFW_KEY_S) {
            String profile = activeProfile();
            if (profile.isEmpty()) {
                notice("Активный профиль не выбран", false);
            } else {
                boolean saved = saveConfig(profile, true);
                notice(saved ? "Профиль " + profile + " обновлён" : "Не удалось сохранить профиль", saved);
            }
            return true;
        }
        if (focusedInput == InputKind.NONE && !managerControl
                && (keyCode == GLFW.GLFW_KEY_UP || keyCode == GLFW.GLFW_KEY_DOWN)) {
            Tab[] tabs = Tab.values();
            int step = keyCode == GLFW.GLFW_KEY_UP ? -1 : 1;
            switchTab(tabs[Math.floorMod(activeTab.ordinal() + step, tabs.length)]);
            return true;
        }
        if (focusedInput == InputKind.NONE) return false;
        if (keyCode >= GLFW.GLFW_KEY_F1 && keyCode <= GLFW.GLFW_KEY_F25) return false;

        boolean control = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
        if (control && keyCode == GLFW.GLFW_KEY_A) {
            inputSelectedAll = !inputValue(focusedInput).isEmpty();
            return true;
        }
        if (control && keyCode == GLFW.GLFW_KEY_C) {
            String value = inputValue(focusedInput);
            if (!value.isEmpty()) {
                GLFW.glfwSetClipboardString(MinecraftClient.getInstance().getWindow().getHandle(), value);
            }
            return true;
        }
        if (control && keyCode == GLFW.GLFW_KEY_X) {
            String value = inputValue(focusedInput);
            if (!value.isEmpty()) {
                GLFW.glfwSetClipboardString(MinecraftClient.getInstance().getWindow().getHandle(), value);
                setInputValue(focusedInput, "");
            }
            inputSelectedAll = false;
            return true;
        }
        if (control && keyCode == GLFW.GLFW_KEY_V) {
            pasteInput();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            focusedInput = InputKind.NONE;
            inputSelectedAll = false;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            submitFocusedInput();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            if (inputSelectedAll) {
                setInputValue(focusedInput, "");
                inputSelectedAll = false;
            } else {
                removeLastInputChar();
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_DELETE) {
            if (inputSelectedAll) {
                setInputValue(focusedInput, "");
                inputSelectedAll = false;
            }
            return true;
        }
        return true;
    }

    public boolean charTyped(char chr, int modifiers) {
        if (activeTab == Tab.CHAT && chatPane.typed(chr)) return true;
        if (activeTab == Tab.CLOUD && cloudPage.typed(chr)) return true;
        if (activeTab == Tab.STUDIO && studioPage.typed(chr)) return true;
        if (editorVisible()) return editorChar(chr, modifiers);
        if (filter.charTyped(chr)) {
            resetScroll();
            return true;
        }
        if (focusedInput == InputKind.NONE) return false;
        if (!inputAllowed(chr)) return true;

        String current = inputValue(focusedInput);
        if (inputSelectedAll) {
            current = "";
            inputSelectedAll = false;
        }
        if (current.length() >= inputLimit(focusedInput)) return true;
        setInputValue(focusedInput, current + chr);
        return true;
    }

    public boolean isEditing() {
        return editorVisible() || filter.isFocused() || focusedInput != InputKind.NONE || bindingGui
                || activeTab == Tab.CHAT && chatPane.editing()
                || activeTab == Tab.CLOUD && cloudPage.editing()
                || activeTab == Tab.STUDIO && studioPage.editing();
    }

    public void resetInput() {
        focusedInput = InputKind.NONE;
        bindingGui = false;
        filter.setFocused(false);
        chatPane.blur();
        studioPage.blur();
        inputSelectedAll = false;
        draggingScrollbar = false;
    }

    private float railRowH(GuiLayout g) {
        return g.railRowH;
    }

    private float railHeight(GuiLayout g) {
        int count = Tab.values().length;
        return g.scaled(12f) + g.railPad * 2f + count * railRowH(g) + g.railGap * (count - 1);
    }

    private float railRowY(float py, int index, GuiLayout g) {
        return py + g.railPad + g.scaled(12f) + index * (railRowH(g) + g.railGap);
    }

    private int railHit(float mx, float my, float px, float py, GuiLayout g) {
        if (editorVisible() && editorWide) return -1;
        if (!inside(mx, my, px, py, g.railW, railHeight(g))) return -1;
        Tab[] tabs = Tab.values();
        for (int i = 0; i < tabs.length; i++) {
            if (inside(mx, my, px, railRowY(py, i, g), g.railW, railRowH(g))) return i;
        }
        return -1;
    }

    private String activeProfile() {
        try {
            return axelotol.util.config.profile.ProfileManager.active();
        } catch (Exception ignored) {
            return "";
        }
    }

    private float railFootH(GuiLayout g) {
        return g.scaled(26f);
    }

    private float railFootY(float py, float ph, GuiLayout g) {
        return py + ph - railFootH(g);
    }

    private boolean railFootVisible(float ph, GuiLayout g) {
        return !activeProfile().isEmpty()
                && railFootY(0f, ph, g) > railHeight(g) + g.scaled(10f);
    }

    private void renderRailFoot(float px, float py, float ph, float mx, float my, int baseA, GuiLayout g) {
        if (!railFootVisible(ph, g)) return;
        String profile = activeProfile();
        float h = railFootH(g);
        float y = railFootY(py, ph, g);
        boolean hovered = inside(mx, my, px, y, g.railW, h);
        float amount = saveHover.toward(hovered).get();

        if (amount > 0.01f) {
            Ui.row(px, y, g.railW, h, g.radiusRow, baseA, amount, 0f);
        }
        float pad = g.scaled(5.5f);
        Ui.caps("Профиль", px + pad, y + g.scaled(3f), g.scaled(7f), g.microSize,
                UiTheme.textGhost(baseA));
        float iconSize = g.iconSm;
        Icon.SAVE.drawInRow(px + g.railW - pad - iconSize, y + g.scaled(9f), g.scaled(11f), iconSize,
                UiTheme.mix(UiTheme.icon(baseA), UiTheme.iconOn(baseA), 0.35f + 0.65f * amount));
        Ui.titleClipRow(profile, px + pad, y + g.scaled(9f), g.scaled(11f),
                g.railW - pad * 2f - iconSize - g.scaled(3f), g.metaSize,
                UiTheme.mix(UiTheme.textDim(baseA), UiTheme.text(baseA), amount));
        if (hovered) ClickGui.INSTANCE.setTooltip("Перезаписать " + profile + " текущими настройками");
    }

    private boolean handleRailFootClick(float mx, float my, float px, float py, float ph, GuiLayout g) {
        if (!railFootVisible(ph, g)) return false;
        if (!inside(mx, my, px, railFootY(py, ph, g), g.railW, railFootH(g))) return false;
        String profile = activeProfile();
        boolean saved = saveConfig(profile, true);
        notice(saved ? "Профиль " + profile + " обновлён" : "Не удалось сохранить профиль", saved);
        return true;
    }

    private void renderRail(float px, float py, float ph, float mx, float my, int baseA, GuiLayout g) {
        Ui.caps(Lang.t("rail.sections"), px + g.scaled(6f), py + g.railPad, g.scaled(10f),
                g.microSize, UiTheme.textGhost(baseA));
        Tab[] tabs = Tab.values();
        float rowH = railRowH(g);
        float lead = railRowY(py, 0, g) + Math.max(0f, Math.min(tabs.length - 1, tabPill.get())) * (rowH + g.railGap);
        float tail = railRowY(py, 0, g) + Math.max(0f, Math.min(tabs.length - 1, tabTail.get())) * (rowH + g.railGap);
        float stretch = Math.abs(lead - tail), squeeze = Ui.motion() ? Math.min(g.scaled(3f), stretch * 0.04f) : 0f;
        Ui.nav(px + squeeze, Math.min(lead, tail), g.railW - squeeze * 2f, rowH + stretch, g.radiusRow, baseA);

        for (int i = 0; i < tabs.length; i++) {
            Tab tab = tabs[i];
            float y = railRowY(py, i, g);
            boolean active = tab == activeTab;
            boolean hovered = inside(mx, my, px, y, g.railW, rowH);
            float hover = tabHover.get(tab).toward(hovered).get();

            if (!active && hover > 0.01f) {
                Ui.hover(px, y, g.railW, rowH, g.radiusRow, baseA, hover);
            }

            int textColor = active ? UiTheme.text(baseA)
                    : UiTheme.mix(UiTheme.textFaint(baseA), UiTheme.text(baseA), Math.max(0.2f, hover));
            int iconColor = active ? UiTheme.iconOn(baseA)
                    : UiTheme.mix(UiTheme.icon(baseA), UiTheme.iconOn(baseA), 0.3f + 0.7f * hover);

            float iconX = px + g.scaled(6f);
            tab.icon.drawInRow(iconX, y, rowH, g.iconChip, iconColor);
            float labelX = iconX + g.iconChip + g.scaled(3.8f);

            float labelRight = px + g.railW - g.scaled(4f);
            Ui.titleClipRow(tab.label(), labelX, y, rowH,
                    Math.max(g.scaled(8f), labelRight - labelX), g.tabSize, textColor);

        }

        renderRailFoot(px, py, ph, mx, my, baseA, g);
    }

    private void renderActiveTab(DrawContext ctx, float px, float py, float pw, float ph, float mx, float my, int guiScale, int baseA, GuiLayout g) {
        switch (activeTab) {
            case CONFIGS -> renderConfigs(ctx, px, py, pw, ph, mx, my, guiScale, baseA, g);
            case SCRIPTS -> {
                if (inEditor) {
                    renderEditor(px, py, pw, ph, mx, my, baseA, g);
                } else {
                    renderScripts(ctx, px, py, pw, ph, mx, my, guiScale, baseA, g);
                }
            }
            case STUDIO -> studioPage.render(listX(px, g), inputY(py, g), listW(pw, g), py + ph - inputY(py, g) - g.scaled(2f), mx, my, baseA, g, wantsFloatingDock(lastVw, g));
            case CLOUD -> cloudPage.render(listX(px, g), inputY(py, g), listW(pw, g), py + ph - inputY(py, g) - g.scaled(4f), mx, my, baseA, g, preview);
            case CHAT -> chatPane.render(listX(px, g), listY(py, g), listW(pw, g), listHeight(ph, g), mx, my, baseA, g);
            case SETTINGS -> renderSettings(px, py, pw, ph, mx, my, baseA, g);
        }
    }

    private boolean editorVisible() {
        return activeTab == Tab.SCRIPTS && inEditor;
    }

    private boolean filterable() {
        return switch (activeTab) {
            case CONFIGS -> true;
            case SCRIPTS -> !inEditor;
            default -> false;
        };
    }

    private void resetScroll() {
        targetScroll.put(activeTab, 0f);
        scroll.put(activeTab, 0f);
    }

    private boolean matches(String value) {
        return filter.score(value, "") >= 0;
    }

    private void renderHead(float px, float py, float pw, float mx, float my, int alpha, GuiLayout g) {
        float x = contentX(px, g);
        float w = listW(pw, g);
        if (activeTab == Tab.STUDIO) {
            studioPage.renderHeader(x, py, w, Page.height(g), mx, my, alpha, g);
            return;
        }
        filterW = Math.min(g.scaled(138f), w * 0.42f);
        filterH = g.scaled(16f);
        filterX = x + w - filterW;
        filterY = py + g.scaled(1f);
        float reserve = filterable() ? filterW + g.scaled(8f) : 0f;
        String hint = Lang.t("manager." + activeTab.name().toLowerCase(Locale.ROOT));
        Page.head(x, py, w, reserve, activeTab.label(), hint, alpha, g);
        if (filterable()) {
            filter.render(filterX, filterY, filterW, filterH, mx, my, alpha, Lang.t("manager.search"), g);
        }
    }

    private void renderConfigs(DrawContext ctx, float px, float py, float pw, float ph, float mx, float my, int guiScale, int baseA, GuiLayout g) {
        List<axelotol.util.config.profile.ProfileManager.ProfileInfo> configs = configs();
        float ix = contentX(px, g);
        float iy = inputY(py, g);
        float iw = listW(pw, g);
        float ih = g.scaled(22f);
        float createW = g.scaled(64f);
        float gap = g.scaled(5f);
        float fieldW = iw - createW - gap;

        drawInput(ix, iy, fieldW, ih, configInput, "Имя профиля...", focusedInput == InputKind.CONFIG,
                mx, my, baseA, g);
        drawButton(Lang.t("common.create"), ix + fieldW + gap, iy, createW, ih,
                inside(mx, my, ix + fieldW + gap, iy, createW, ih), true, baseA, g);

        float lx = listX(px, g);
        float ly = listY(py, g);
        float lw = listW(pw, g);
        float lh = listHeight(ph, g);
        float rowH = configRowH(g);

        Ui.inset(lx, ly, lw, lh, g.radiusControl, (int) (baseA * 0.5f));
        Scissor.enable(lx, ly, lw, lh, 2.0f);
        float y = ly + g.scaled(2f) + scrollOf(activeTab);

        if (configs.isEmpty()) {
            drawEmpty(lx, ly, lw, lh, baseA, g);
        } else {
            int index = 0;
            for (axelotol.util.config.profile.ProfileManager.ProfileInfo info : configs) {
                if (y + rowH >= ly && y <= ly + lh) {
                    float in = g.staggerIn(index, tabReveal.get());
                    boolean hov = inside(mx, my, lx + g.scaled(2f), y, lw - g.scaled(4f), rowH);
                    renderConfigRow(info, lx + (1f - in) * g.scaled(4f), y, lw, rowH, hov, mx, my,
                            (int) (baseA * in), g);
                }
                y += rowH + rowGap(g);
                index++;
            }
        }
        Scissor.disable();
        renderScrollbar(lx, ly, lw, lh, baseA, g);
    }

    private void drawRowSurface(float x, float y, float w, float h, boolean hov, int baseA, GuiLayout g) {
        Ui.fill(x + g.scaled(1.5f), y, w - g.scaled(3f), h, g.radiusRow, UiTheme.raised((int) (baseA * 0.8f)));
        Ui.row(x + g.scaled(1.5f), y, w - g.scaled(3f), h, g.radiusRow, baseA, hov ? 1f : 0f, 0f);
    }

    private void drawRowBadge(Icon icon, float x, float y, float size, int baseA, GuiLayout g) {
        icon.drawInBox(x, y, size, size, g.iconChip, UiTheme.icon(baseA));
    }

    private void renderConfigRow(axelotol.util.config.profile.ProfileManager.ProfileInfo info,
                                 float x, float y, float w, float h, boolean hov,
                                 float mx, float my, int baseA, GuiLayout g) {
        float btn = h - g.scaled(10f);
        float gap = rowGap(g);
        float buttonsW = btn * 4f + gap * 3f;
        boolean isActive = info.name().equalsIgnoreCase(axelotol.util.config.profile.ProfileManager.active());

        drawRowSurface(x, y, w, h, hov, baseA, g);
        if (isActive) {
            Ui.selection(x + g.scaled(1.5f), y, w - g.scaled(3f), h, g.radiusRow, baseA);
        }
        if (hov) {
            ClickGui.INSTANCE.setTooltip(info.name() + " · " + Lang.t("manager.profile.apply"));
        }

        float iconSize = h - g.scaled(12f);
        float iconX = x + g.scaled(7f);
        float iconY = y + (h - iconSize) * 0.5f;
        drawRowBadge(isActive ? Icon.CHECK_CIRCLE : Icon.FOLDER, iconX, iconY, iconSize, baseA, g);

        float textX = iconX + iconSize + g.scaled(6f);
        float textLimit = Math.max(g.scaled(20f), x + w - buttonsW - g.scaled(12f) - textX);
        float nameSize = g.scaled(6.4f);
        float metaSize = g.scaled(5.2f);
        float nameH = Ui.titleHeight(nameSize);
        float metaH = Ui.textHeight(metaSize);
        float block = nameH + g.scaled(2f) + metaH;
        float top = y + (h - block) * 0.5f;

        Ui.titleClipRow(info.name(), textX, top, nameH, textLimit, nameSize,
                isActive ? UiTheme.text(baseA) : UiTheme.textDim(baseA));
        Ui.textClipRow(configMeta(info), textX, top + nameH + g.scaled(2f), metaH, textLimit, metaSize,
                UiTheme.textGhost(baseA));

        float bx = x + w - buttonsW - g.scaled(7f);
        float by = y + (h - btn) * 0.5f;
        drawIconButton(Icon.PLAY, bx, by, btn, inside(mx, my, bx, by, btn, btn), false, baseA, g);
        if (inside(mx, my, bx, by, btn, btn)) ClickGui.INSTANCE.setTooltip(Lang.t("manager.profile.apply"));
        bx += btn + gap;
        drawIconButton(Icon.SAVE, bx, by, btn, inside(mx, my, bx, by, btn, btn), false, baseA, g);
        if (inside(mx, my, bx, by, btn, btn)) ClickGui.INSTANCE.setTooltip(Lang.t("manager.profile.save"));
        bx += btn + gap;
        drawIconButton(Icon.COPY, bx, by, btn, inside(mx, my, bx, by, btn, btn), false, baseA, g);
        if (inside(mx, my, bx, by, btn, btn)) ClickGui.INSTANCE.setTooltip(Lang.t("manager.profile.copy"));
        bx += btn + gap;
        drawIconButton(Icon.CLOSE, bx, by, btn, inside(mx, my, bx, by, btn, btn), true, baseA, g);
        if (inside(mx, my, bx, by, btn, btn)) ClickGui.INSTANCE.setTooltip(Lang.t("manager.profile.delete"));
    }

    private static String configMeta(axelotol.util.config.profile.ProfileManager.ProfileInfo info) {
        StringBuilder builder = new StringBuilder();
        if (info.savedAt() > 0L) {
            builder.append(new java.text.SimpleDateFormat("dd.MM HH:mm")
                    .format(new java.util.Date(info.savedAt())));
        }
        if (info.units() > 0) {
            if (builder.length() > 0) builder.append("  ·  ");
            builder.append(info.units()).append(" блоков");
        }
        long kilobytes = Math.max(1L, info.size() / 1024L);
        if (builder.length() > 0) builder.append("  ·  ");
        builder.append(kilobytes).append(" КБ");
        return builder.toString();
    }

    private void drawInput(float x, float y, float w, float h, String value, String placeholder, boolean focused, float mx, float my, int baseA, GuiLayout g) {
        boolean hov = inside(mx, my, x, y, w, h);
        Ui.field(x, y, w, h, g.radiusChip, baseA, focused ? 1f : 0f, hov);

        float size = g.scaled(6.2f);
        float iconSize = g.iconSm;
        Icon.EDIT.drawInRow(x + g.scaled(6f), y, h, iconSize,
                focused ? UiTheme.iconOn(baseA) : UiTheme.icon(baseA));

        float textX = x + g.scaled(6f) + iconSize + g.scaled(5f);
        float textW = w - (textX - x) - g.scaled(6f);
        String display = value.isEmpty() ? placeholder : value;
        int color = value.isEmpty() ? UiTheme.textFaint((int) (baseA * 0.95f)) : UiTheme.text(baseA);

        if (focused && inputSelectedAll && !value.isEmpty()) {
            float selected = Math.min(textW, Ui.textWidth(display, size));
            Ui.fill(textX - g.scaled(1f), y + g.scaled(3f), selected + g.scaled(2f), h - g.scaled(6f),
                    g.scaled(1.5f), UiTheme.accentWash(baseA, 0.22f));
        }

        String shown = Ui.clip(display, textW, size);
        Ui.textRow(shown, textX, y, h, size, color);

        if (focused && !inputSelectedAll && System.currentTimeMillis() % 900L < 450L) {
            Ui.caret(textX + Math.min(textW, Ui.textWidth(shown, size)) + g.scaled(1f), y, h, size, baseA);
        }
    }

    private void drawButton(String label, float x, float y, float w, float h, boolean hov, boolean primary, int baseA, GuiLayout g) {
        float size = g.scaled(6f);
        int color;
        if (primary) {
            Ui.activeFill(x, y, w, h, g.radiusChip, (int) (baseA * (hov ? 1f : 0.9f)));
            color = UiTheme.onAccent(baseA);
        } else {
            Ui.chip(x, y, w, h, g.radiusChip, baseA, 0f);
            if (hov) Ui.hover(x, y, w, h, g.radiusChip, baseA, 1f);
            color = UiTheme.mix(UiTheme.textDim(baseA), UiTheme.text(baseA), hov ? 1f : 0.5f);
        }
        Ui.titleCenteredRow(Ui.clipTitle(label, w - g.scaled(6f), size), x, y, w, h, size, color);
    }

    private void drawIconButton(Icon icon, float x, float y, float size, boolean hov, boolean danger, int baseA, GuiLayout g) {
        if (hov) {
            Ui.fill(x, y, size, size, g.radiusChip,
                    danger ? UiTheme.bad((int) (baseA * 0.20f)) : UiTheme.accentWash(baseA, 0.16f));
        }
        int color = hov
                ? (danger ? UiTheme.bad(baseA) : UiTheme.iconOn(baseA))
                : UiTheme.icon(baseA);
        icon.drawInBox(x, y, size, size, g.iconSm, color);
    }

    private void drawEmpty(float x, float y, float w, float h, int baseA, GuiLayout g) {
        float centerX = x + w / 2f;
        float centerY = y + h / 2f;
        boolean searching = !filter.isEmpty();
        (searching ? Icon.SEARCH : activeTab.icon).drawCentered(centerX, centerY - g.scaled(12f), g.iconLg,
                UiTheme.icon(baseA));
        Ui.titleCentered(Lang.t(searching ? "modules.empty" : "common.empty"), centerX, centerY,
                g.settingValueSize, UiTheme.textDim(baseA));
        Ui.textCentered(Lang.t(searching ? "modules.empty.hint" : "manager.empty." + activeTab.name().toLowerCase(Locale.ROOT)),
                centerX, centerY + g.scaled(11f), g.metaSize, UiTheme.textFaint(baseA));
    }

    private void renderNotice(float px, float py, float pw, float ph, int baseA, GuiLayout g) {
        long now = System.currentTimeMillis();
        if (notice.isEmpty() || now >= noticeUntil) return;
        float left = (noticeUntil - now) / 2200f;
        float show = Math.min(1f, left * 3f);
        int alpha = (int) (baseA * show);
        float size = g.scaled(5.8f);
        float iconSize = g.scaled(7f);
        float w = Math.min(g.scaled(220f), Ui.textWidth(notice, size) + iconSize + g.scaled(20f));
        float h = g.scaled(16f);
        float x = px + pw - w - g.scaled(10f);
        float y = py + ph - h - g.scaled(7f) + (1f - show) * g.scaled(7f);
        int accent = noticeGood ? UiTheme.good(alpha) : UiTheme.bad(alpha);

        Ui.shadow(x, y, w, h, g.radiusCard, (int) (alpha * 0.7f));
        Ui.plate(x, y, w, h, g.radiusCard, alpha);
        (noticeGood ? Icon.CHECK : Icon.CLOSE).drawInRow(x + g.scaled(6f), y, h, iconSize, accent);
        Ui.textClipRow(notice, x + g.scaled(6f) + iconSize + g.scaled(4f), y, h,
                w - iconSize - g.scaled(16f), size, UiTheme.text(alpha));
    }

    public void showTab(String tab) {
        switchTab(Tab.valueOf(tab));
    }

    public float[] previewFocus(int page, int tip, GuiLayout g) {
        float px = panelX(g.windowW, g), py = panelY(g.windowH, g), pw = panelW(g.windowW, g);
        float cx = contentX(px, g), top = listY(py, g), width = listW(pw, g);
        if (activeTab == Tab.CONFIGS) return new float[]{cx, inputY(py, g), width, g.scaled(22f)};
        if (activeTab == Tab.CLOUD) return new float[]{cx, inputY(py, g), width, g.scaled(38f)};
        if (page == 6 && activeTab == Tab.SETTINGS) {
            float raw = clientRowY(py, pw, tip, g) - scrollOf(Tab.SETTINGS);
            float offset = Math.min(0f, top + g.scaled(30f) - raw);
            scroll.put(Tab.SETTINGS, offset);
            targetScroll.put(Tab.SETTINGS, offset);
            return new float[]{cx, raw + offset, settingsW(pw, g), clientRowH(g)};
        }
        if (page == 5) return new float[]{cx, inputY(py, g), width, g.scaled(tip == 1 ? 22f : 68f)};
        if (page == 3 && tip == 2) return new float[]{cx, top, settingsW(pw, g), g.scaled(100f)};
        return new float[]{cx, top, width, g.scaled(140f)};
    }

    private void switchTab(Tab tab) {
        cloudPage.blur();
        studioPage.blur();
        if (activeTab == tab) return;
        chatPane.blur();
        activeTab = tab;
        if (tab == Tab.CHAT) axelotol.live.LiveSocket.get().sync();
        filter.reset();
        tabReveal.snap(0f);
        tabReveal.set(1f);
        focusedInput = InputKind.NONE;
        bindingGui = false;
        inputSelectedAll = false;
        draggingScrollbar = false;
    }

    private boolean handleConfigClick(float mx, float my, int button, float px, float py, float pw, float ph, GuiLayout g) {
        if (button != 0 && button != 2) return false;
        float ix = contentX(px, g);
        float iy = inputY(py, g);
        float iw = listW(pw, g);
        float ih = g.scaled(22f);
        float createW = g.scaled(64f);
        float gap = g.scaled(5f);
        float fieldW = iw - createW - gap;

        if (button == 0 && inside(mx, my, ix, iy, fieldW, ih)) {
            focusedInput = InputKind.CONFIG;
            inputSelectedAll = false;
            return true;
        }
        if (button == 0 && inside(mx, my, ix + fieldW + gap, iy, createW, ih)) {
            focusedInput = InputKind.CONFIG;
            submitFocusedInput();
            return true;
        }

        List<axelotol.util.config.profile.ProfileManager.ProfileInfo> configs = configs();
        float lx = listX(px, g);
        float ly = listY(py, g);
        float lw = listW(pw, g);
        float lh = listHeight(ph, g);
        if (!inside(mx, my, lx, ly, lw, lh)) return false;
        float rowH = configRowH(g);
        float btn = rowH - g.scaled(10f);
        float rowGap = rowGap(g);
        float buttonsW = btn * 4f + rowGap * 3f;
        float y = ly + g.scaled(2f) + scrollOf(activeTab);

        for (axelotol.util.config.profile.ProfileManager.ProfileInfo info : configs) {
            if (y + rowH < ly || y > ly + lh) {
                y += rowH + rowGap(g);
                continue;
            }
            String name = info.name();
            float bx = lx + lw - buttonsW - g.scaled(7f);
            float by = y + (rowH - btn) * 0.5f;

            if (button == 2 && inside(mx, my, lx, y, lw, rowH)) {
                boolean ok = copyConfig(name);
                notice(ok ? "Копия создана: " + name : "Не скопировано", ok);
                return true;
            }

            if (inside(mx, my, bx, by, btn, btn)) {
                boolean ok = loadConfig(name);
                notice(ok ? "Применён: " + name : "Не загружено", ok);
                return true;
            }
            bx += btn + rowGap;
            if (inside(mx, my, bx, by, btn, btn)) {
                boolean ok = saveConfig(name, true);
                notice(ok ? "Перезаписан: " + name : "Не сохранено", ok);
                return true;
            }
            bx += btn + rowGap;
            if (inside(mx, my, bx, by, btn, btn)) {
                boolean ok = copyConfig(name);
                notice(ok ? "Копия создана: " + name : "Не скопировано", ok);
                return true;
            }
            bx += btn + rowGap;
            if (inside(mx, my, bx, by, btn, btn)) {
                if (confirm("delete:" + name, "Нажми еще раз, чтобы удалить " + name)) {
                    boolean ok = deleteConfig(name);
                    notice(ok ? "Удалён: " + name : "Не удалено", ok);
                }
                return true;
            }
            if (inside(mx, my, lx, y, lw, rowH)) {
                boolean ok = loadConfig(name);
                notice(ok ? "Применён: " + name : "Не загружено", ok);
                return true;
            }
            y += rowH + rowGap(g);
        }
        return false;
    }

    private void submitFocusedInput() {
        switch (focusedInput) {
            case CONFIG -> {
                String name = cleanName(configInput, true);
                if (name.isEmpty()) {
                    notice("Введи имя конфига", false);
                    return;
                }
                if (saveConfig(name, false)) {
                    configInput = "";
                    notice("Создано: " + name, true);
                } else {
                    notice("Не сохранено", false);
                }
            }
            case SCRIPT_NAME -> createScriptFromUi();
            case SCRIPT_EVAL -> runScriptEval();
            case PREFIX -> {
                String value = prefixInput.trim();
                if (!PrefixConfig.getInstance().setPrefixAndSave(value)) {
                    notice(Lang.t("settings.prefix.bad"), false);
                    return;
                }
                prefixInput = value;
                focusedInput = InputKind.NONE;
                inputSelectedAll = false;
                notice(Lang.t("settings.prefix.done") + " " + value, true);
            }
            default -> {}
        }
    }

    private void removeLastInputChar() {        String current = inputValue(focusedInput);
        if (!current.isEmpty()) {
            setInputValue(focusedInput, current.substring(0, current.length() - 1));
        }
    }

    private void pasteInput() {
        String clipboard = GLFW.glfwGetClipboardString(MinecraftClient.getInstance().getWindow().getHandle());
        if (clipboard == null || clipboard.isEmpty()) return;
        int limit = inputLimit(focusedInput);
        StringBuilder accepted = new StringBuilder();
        for (int i = 0; i < clipboard.length() && accepted.length() < limit; i++) {
            char c = clipboard.charAt(i);
            if (inputAllowed(c)) accepted.append(c);
        }
        String current = inputSelectedAll ? "" : inputValue(focusedInput);
        int room = Math.max(0, limit - current.length());
        String addition = accepted.substring(0, Math.min(room, accepted.length()));
        setInputValue(focusedInput, current + addition);
        inputSelectedAll = false;
    }

    private void createScriptFromUi() {
        String name = cleanName(scriptName, true);
        if (name.isEmpty()) {
            notice("Введи имя скрипта", false);
            return;
        }
        String preset = SCRIPT_PRESETS[Math.floorMod(scriptPresetIdx, SCRIPT_PRESETS.length)];
        Path created = axelotol.modules.module.ScriptManager.getInstance().createFromTemplate(name, preset);
        if (created == null) {
            notice("Скрипт уже существует: " + name, false);
            return;
        }
        axelotol.modules.module.ScriptManager.getInstance().reloadScripts(AxelotolClient.getInstance().getCore().getModuleRepository());
        scriptName = "";
        focusedInput = InputKind.NONE;
        scriptFilter = ScriptFilter.ALL;
        refreshSnapshots(true);
        axelotol.modules.module.ScriptModule createdMod = axelotol.modules.module.ScriptManager.getInstance()
                .find(created.getFileName().toString());
        if (createdMod != null) {
            openScriptEditor(createdMod);
        }
        notice("Создан " + created.getFileName() + " (" + SCRIPT_PRESET_LABELS[Math.floorMod(scriptPresetIdx, SCRIPT_PRESET_LABELS.length)] + ")", true);
    }

    private void runScriptEval() {
        String code = scriptEvalInput.trim();
        if (code.isEmpty()) return;
        axelotol.modules.module.script.ScriptConsole.info("> " + code);
        try {
            String result = axelotol.modules.module.ScriptManager.getInstance().evalExpression(code);
            axelotol.modules.module.script.ScriptConsole.info("=> " + result);
            notice("=> " + result, true);
        } catch (Exception e) {
            String err = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            axelotol.modules.module.script.ScriptConsole.error("eval: " + err);
            notice("Ошибка: " + err, false);
        }
        scriptEvalInput = "";
        inputSelectedAll = false;
    }

    private boolean inputAllowed(char chr) {
        if (focusedInput == InputKind.SCRIPT_EVAL) return chr >= 32 && !Character.isISOControl(chr);
        if (focusedInput == InputKind.PREFIX) return chr > 32 && chr < 127;
        return Character.isLetterOrDigit(chr) || chr == '_' || chr == '-' || chr == '.';
    }

    private int inputLimit(InputKind kind) {
        if (kind == InputKind.SCRIPT_EVAL) return 240;
        return kind == InputKind.PREFIX ? 4 : 32;
    }

    private String inputValue(InputKind kind) {
        return switch (kind) {
            case CONFIG -> configInput;
            case SCRIPT_NAME -> scriptName;
            case SCRIPT_EVAL -> scriptEvalInput;
            case PREFIX -> prefixInput;
            default -> "";
        };
    }

    private void setInputValue(InputKind kind, String value) {
        switch (kind) {
            case CONFIG -> configInput = value;
            case SCRIPT_NAME -> scriptName = value;
            case SCRIPT_EVAL -> scriptEvalInput = value;
            case PREFIX -> prefixInput = value;
            default -> {}
        }
    }

    private List<axelotol.util.config.profile.ProfileManager.ProfileInfo> configs() {
        return filter.isEmpty() ? configSnapshot : configSnapshot.stream().filter(info -> matches(info.name())).toList();
    }

    private List<axelotol.modules.module.ScriptModule> scripts() {
        List<axelotol.modules.module.ScriptModule> out = new ArrayList<>();
        for (axelotol.modules.module.ScriptModule script : scriptSnapshot) {
            boolean passFilter = switch (scriptFilter) {
                case ALL -> true;
                case LIVE -> script.isScriptEnabled() && script.getCompileError() == null && script.isState();
                case ERRORS -> script.isScriptEnabled() && (script.getCompileError() != null || script.getRuntimeErrors() > 0);
                case DISABLED -> !script.isScriptEnabled();
                case CONSOLE -> false;
            };
            if (!passFilter) continue;
            if (!filter.isEmpty() && !matchesScript(script)) continue;
            out.add(script);
        }
        return out;
    }

    private boolean matchesScript(axelotol.modules.module.ScriptModule script) {
        return matches(script.getName())
                || matches(script.getFileName())
                || matches(script.getDescription())
                || matches(script.getAuthor())
                || matches(String.valueOf(script.getCategory()));
    }

    public void refreshSnapshots(boolean force) {
        long now = System.currentTimeMillis();
        if (!force && now < snapshotRefreshAt) return;
        configSnapshot = readConfigs();
        scriptSnapshot = new ArrayList<>(axelotol.modules.module.ScriptManager.getInstance().getScripts());
        snapshotRefreshAt = now + 500L;
    }

    private static boolean legacyImported;

    private List<axelotol.util.config.profile.ProfileManager.ProfileInfo> readConfigs() {
        try {
            if (!legacyImported) {
                legacyImported = true;
                axelotol.util.config.profile.ProfileManager.importLegacy();
            }
            return axelotol.util.config.profile.ProfileManager.list();
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private boolean saveConfig(String name, boolean replace) {
        try {
            ConfigSystem configSystem = ConfigSystem.getInstance();
            if (configSystem == null) return false;
            String clean = cleanName(name, true);
            if (!validConfigName(clean)) return false;
            if (!replace && axelotol.util.config.profile.ProfileManager.exists(clean)) return false;
            configSystem.save();
            boolean saved = axelotol.util.config.profile.ProfileManager.save(clean);
            if (saved) refreshSnapshots(true);
            return saved;
        } catch (Exception ignored) {
            return false;
        }
    }

    private boolean loadConfig(String name) {
        try {
            String clean = cleanName(name, true);
            if (!validConfigName(clean)) return false;
            boolean loaded = axelotol.util.config.profile.ProfileManager.load(clean);
            if (loaded) refreshSnapshots(true);
            return loaded;
        } catch (Exception ignored) {
            return false;
        }
    }

    private boolean deleteConfig(String name) {
        try {
            String clean = cleanName(name, true);
            if (!validConfigName(clean)) return false;
            boolean deleted = axelotol.util.config.profile.ProfileManager.delete(clean);
            if (deleted) refreshSnapshots(true);
            return deleted;
        } catch (Exception ignored) {
            return false;
        }
    }

    private boolean copyConfig(String name) {
        try {
            String clean = cleanName(name, true);
            if (!validConfigName(clean)) return false;
            String target = clean;
            for (int i = 2; i < 100; i++) {
                String candidate = cleanName(clean + "-" + i, true);
                if (!axelotol.util.config.profile.ProfileManager.exists(candidate)) {
                    target = candidate;
                    break;
                }
            }
            if (target.equals(clean)) return false;
            boolean copied = axelotol.util.config.profile.ProfileManager.copy(clean, target);
            if (copied) refreshSnapshots(true);
            return copied;
        } catch (Exception ignored) {
            return false;
        }
    }

    private void saveConfigSystem() {
        ConfigSystem configSystem = ConfigSystem.getInstance();
        if (configSystem != null) {
            configSystem.save();
        }
    }

    private String cleanName(String raw, boolean config) {
        if (raw == null) return "";
        String name = raw.trim();
        if (config && name.toLowerCase(Locale.ROOT).endsWith(".json")) {
            name = name.substring(0, name.length() - 5);
        }
        name = name.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isLetterOrDigit(c) || c == '_' || c == '-' || (config && c == '.')) {
                sb.append(c);
            }
        }
        name = sb.toString();
        while (name.contains("..")) {
            name = name.replace("..", ".");
        }
        return name;
    }

    private boolean validConfigName(String name) {
        if (name == null || name.isBlank() || name.equals(".") || name.equalsIgnoreCase("autoconfig")) return false;
        String base = name;
        int dot = base.indexOf('.');
        if (dot >= 0) base = base.substring(0, dot);
        return !RESERVED_FILE_NAMES.contains(base.toUpperCase(Locale.ROOT));
    }

    private boolean confirm(String action, String message) {
        long now = System.currentTimeMillis();
        if (action.equals(pendingConfirmation) && now < confirmationUntil) {
            pendingConfirmation = "";
            confirmationUntil = 0L;
            return true;
        }
        pendingConfirmation = action;
        confirmationUntil = now + 1800L;
        notice(message, false);
        return false;
    }

    private void renderScrollbar(float lx, float ly, float lw, float lh, int baseA, GuiLayout g) {
        float content = contentHeight(activeTab, g);
        if (content <= lh || lh <= 0f) return;
        float trackX = lx + lw - g.scaled(5f);
        float trackY = ly + g.scaled(3f);
        float trackW = g.scaled(2f);
        float trackH = lh - g.scaled(6f);
        float thumbH = scrollbarThumbHeight(content, lh, trackH, g);
        float maxScroll = content - lh;
        float ratio = Math.max(0f, Math.min(1f, -scroll.get(activeTab) / maxScroll));
        float thumbY = trackY + (trackH - thumbH) * ratio;

        Ui.fill(trackX, trackY, trackW, trackH, trackW / 2f, UiTheme.lift((int) (baseA * 0.05f)));
        Ui.fill(trackX, thumbY, trackW, thumbH, trackW / 2f, UiTheme.textDim((int) (baseA * 0.6f)));
    }

    private float scrollAreaY(float py, GuiLayout g) {
        float ly = listY(py, g);
        if (activeTab == Tab.SCRIPTS && !inEditor) {
            ly += scriptSubBarH(g) + g.scaled(4f);
            if (scriptFilter == ScriptFilter.CONSOLE) {
                ly += g.scaled(19f);
            }
        }
        return ly;
    }

    private float scrollAreaH(float ph, GuiLayout g) {
        float lh = listHeight(ph, g);
        if (activeTab == Tab.SCRIPTS && !inEditor) {
            lh = Math.max(0f, lh - scriptSubBarH(g) - g.scaled(4f));
            if (scriptFilter == ScriptFilter.CONSOLE) {
                lh = Math.max(g.scaled(30f), lh - g.scaled(43f));
            }
        }
        return lh;
    }

    private boolean handleScrollbarClick(float mx, float my, float px, float py, float pw, float ph, GuiLayout g) {
        float lx = listX(px, g);
        float ly = scrollAreaY(py, g);
        float lw = listW(pw, g);
        float lh = scrollAreaH(ph, g);
        float content = contentHeight(activeTab, g);
        if (content <= lh) return false;

        float hitX = lx + lw - g.scaled(5f);
        float trackY = ly + g.scaled(3f);
        float trackH = lh - g.scaled(6f);
        if (!inside(mx, my, hitX, trackY, g.scaled(5f), trackH)) return false;

        float thumbH = scrollbarThumbHeight(content, lh, trackH, g);
        float maxScroll = content - lh;
        float ratio = Math.max(0f, Math.min(1f, -scroll.get(activeTab) / maxScroll));
        float thumbY = trackY + (trackH - thumbH) * ratio;
        scrollbarDragOffset = my >= thumbY && my <= thumbY + thumbH ? my - thumbY : thumbH / 2f;
        draggingScrollbar = true;
        updateScrollFromMouse(my - scrollbarDragOffset, ly, lh, g);
        return true;
    }

    private void updateScrollFromMouse(float thumbTop, float ly, float lh, GuiLayout g) {
        float content = contentHeight(activeTab, g);
        if (content <= lh) return;
        float trackY = ly + g.scaled(3f);
        float trackH = lh - g.scaled(6f);
        float thumbH = scrollbarThumbHeight(content, lh, trackH, g);
        float travel = Math.max(1f, trackH - thumbH);
        float ratio = Math.max(0f, Math.min(1f, (thumbTop - trackY) / travel));
        float value = -(content - lh) * ratio;
        targetScroll.put(activeTab, value);
        scroll.put(activeTab, value);
    }

    private float scrollbarThumbHeight(float content, float visible, float track, GuiLayout g) {
        return Math.max(g.scaled(16f), Math.min(track, track * visible / content));
    }

    private void clampScroll(Tab tab, float visibleH) {
        float content = contentHeight(tab, GuiLayout.INSTANCE);
        float max = Math.max(0f, content - visibleH);
        float target = Math.max(-max, Math.min(0f, targetScroll.get(tab)));
        targetScroll.put(tab, target);
        float current = Math.max(-max, Math.min(0f, scroll.get(tab)));
        scroll.put(tab, current);
    }

    private float contentHeight(Tab tab, GuiLayout g) {
        switch (tab) {
            case CLOUD, CHAT, STUDIO, SETTINGS -> {
                Float measured = measuredContent.get(tab);
                if (tab == Tab.CHAT || tab == Tab.CLOUD || tab == Tab.STUDIO) return 0f;
                return measured == null ? 0f : measured;
            }
            default -> {
            }
        }
        if (tab == Tab.SCRIPTS) {
            if (scriptFilter == ScriptFilter.CONSOLE) {
                return axelotol.modules.module.script.ScriptConsole.lines().size() * g.scaled(13f) + g.scaled(6f);
            }
            return scripts().size() * (scriptRowH(g) + rowGap(g));
        }
        int count = switch (tab) {
            case CONFIGS -> configs().size();
            default -> 0;
        };
        float row = tab == Tab.CONFIGS ? configRowH(g) : rowH(g);
        return count * (row + rowGap(g));
    }

    private float scriptRowH(GuiLayout g) {
        return g.scaled(31f);
    }

    private float scriptSubBarH(GuiLayout g) {
        return g.scaled(18f);
    }

    private float configRowH(GuiLayout g) {
        return g.scaled(27f);
    }

    private void notice(String text, boolean good) {
        notice = text;
        noticeGood = good;
        noticeUntil = System.currentTimeMillis() + 2200L;
    }

    private boolean inside(float mx, float my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    private void renderScripts(DrawContext ctx, float px, float py, float pw, float ph, float mx, float my, int guiScale, int baseA, GuiLayout g) {
        float ix = contentX(px, g);
        float iy = inputY(py, g);
        float iw = listW(pw, g);
        float ih = g.scaled(22f);
        float gap = g.scaled(3.5f);
        float iconBtn = ih;
        float createW = g.scaled(46f);
        float presetW = g.scaled(52f);
        float rightToolsW = iconBtn * 3f + gap * 2f;
        float fieldW = Math.max(g.scaled(60f), iw - presetW - createW - rightToolsW - gap * 3f);

        drawInput(ix, iy, fieldW, ih, scriptName, "Имя скрипта...", focusedInput == InputKind.SCRIPT_NAME, mx, my, baseA, g);

        float presetX = ix + fieldW + gap;
        boolean hovPreset = inside(mx, my, presetX, iy, presetW, ih);
        drawButton(SCRIPT_PRESET_LABELS[Math.floorMod(scriptPresetIdx, SCRIPT_PRESET_LABELS.length)], presetX, iy, presetW, ih, hovPreset, false, baseA, g);
        if (hovPreset) ClickGui.INSTANCE.setTooltip("Шаблон нового скрипта (ЛКМ / ПКМ)");

        float createX = presetX + presetW + gap;
        boolean hovCreate = inside(mx, my, createX, iy, createW, ih);
        drawButton("Создать", createX, iy, createW, ih, hovCreate, true, baseA, g);
        if (hovCreate) ClickGui.INSTANCE.setTooltip("Создать и открыть в редакторе");

        float reloadX = createX + createW + gap;
        float folderX = reloadX + iconBtn + gap;
        float docsX = folderX + iconBtn + gap;
        scriptToolButton(Icon.SYNC, "Перезагрузить все скрипты", reloadX, iy, iconBtn, mx, my, baseA, g);
        scriptToolButton(Icon.FOLDER, "Открыть папку Axelotol/scripts/", folderX, iy, iconBtn, mx, my, baseA, g);
        scriptToolButton(Icon.INFO, "Открыть веб-документацию", docsX, iy, iconBtn, mx, my, baseA, g);

        float subY = listY(py, g);
        float subH = scriptSubBarH(g);
        renderScriptFilterBar(ix, subY, iw, subH, mx, my, baseA, g);

        float lx = ix;
        float ly = subY + subH + g.scaled(4f);
        float lw = iw;
        float lh = Math.max(0f, listHeight(ph, g) - subH - g.scaled(4f));

        if (scriptFilter == ScriptFilter.CONSOLE) {
            renderScriptConsole(lx, ly, lw, lh, mx, my, baseA, g);
            return;
        }

        float rowH = scriptRowH(g);
        Ui.inset(lx, ly, lw, lh, g.radiusControl, (int) (baseA * 0.5f));
        Scissor.enable(lx, ly, lw, lh, 2.0f);
        float y = ly + scrollOf(activeTab);
        List<axelotol.modules.module.ScriptModule> visible = scripts();
        if (visible.isEmpty()) {
            drawEmpty(lx, ly, lw, lh, baseA, g);
        } else {
            int index = 0;
            for (axelotol.modules.module.ScriptModule script : visible) {
                if (y + rowH >= ly && y <= ly + lh) {
                    boolean hov = inside(mx, my, lx + g.scaled(2f), y, lw - g.scaled(4f), rowH);
                    renderScriptRow(script, lx, y, lw, rowH, hov, mx, my, (int) (baseA * g.staggerIn(index, tabReveal.get())), g);
                }
                y += rowH + rowGap(g);
                index++;
            }
        }
        Scissor.disable();
        renderScrollbar(lx, ly, lw, lh, baseA, g);
    }

    private void renderScriptFilterBar(float x, float y, float w, float h, float mx, float my, int baseA, GuiLayout g) {
        int allCount = scriptSnapshot.size();
        int liveCount = 0;
        int errCount = 0;
        int disCount = 0;
        for (axelotol.modules.module.ScriptModule s : scriptSnapshot) {
            if (!s.isScriptEnabled()) disCount++;
            else {
                if (s.getCompileError() != null || s.getRuntimeErrors() > 0) errCount++;
                else if (s.isState()) liveCount++;
            }
        }
        float cx = x;
        float gap = g.scaled(3f);
        float textSize = g.scaled(5.4f);
        for (ScriptFilter tab : ScriptFilter.values()) {
            int count = switch (tab) {
                case ALL -> allCount;
                case LIVE -> liveCount;
                case ERRORS -> errCount;
                case DISABLED -> disCount;
                case CONSOLE -> axelotol.modules.module.script.ScriptConsole.lines().size();
            };
            String label = tab == ScriptFilter.CONSOLE && count == 0 ? tab.label : tab.label + " " + count;
            float bw = Math.max(g.scaled(34f), Ui.titleWidth(label, textSize) + g.scaled(12f));
            boolean active = scriptFilter == tab;
            boolean hov = inside(mx, my, cx, y, bw, h);
            if (active) {
                Ui.activeFill(cx, y, bw, h, g.radiusChip, (int) (baseA * 0.92f));
            } else {
                Ui.chip(cx, y, bw, h, g.radiusChip, (int) (baseA * 0.7f), 0f);
                if (hov) Ui.hover(cx, y, bw, h, g.radiusChip, baseA, 0.9f);
            }
            int tc = active ? UiTheme.onAccent(baseA)
                    : (tab == ScriptFilter.ERRORS && errCount > 0 ? UiTheme.bad(baseA)
                    : UiTheme.mix(UiTheme.textDim(baseA), UiTheme.text(baseA), hov ? 1f : 0.4f));
            Ui.titleCenteredRow(label, cx, y, bw, h, textSize, tc);
            cx += bw + gap;
        }
        String hint = scriptFilter == ScriptFilter.CONSOLE
                ? "Очистить"
                : liveCount + " работает · ЛКМ вкл/выкл";
        if (scriptFilter == ScriptFilter.CONSOLE) {
            float clrW = g.scaled(46f);
            float clrX = x + w - clrW;
            drawButton(hint, clrX, y, clrW, h, inside(mx, my, clrX, y, clrW, h), false, baseA, g);
        } else {
            Ui.textRightRow(hint, x + w - g.scaled(2f), y, h, g.scaled(5.0f), UiTheme.textFaint(baseA));
        }
    }

    private void renderScriptConsole(float x, float y, float w, float h, float mx, float my, int baseA, GuiLayout g) {
        float topBarH = g.scaled(15f);
        float evalH = g.scaled(20f);
        float gap = g.scaled(4f);

        Ui.fill(x, y, w, topBarH, g.radiusChip, UiTheme.inset((int) (baseA * 0.85f)));
        List<ScriptProfiler.Sample> samples = ScriptProfiler.snapshot();
        StringBuilder prof = new StringBuilder("CPU: ");
        if (samples.isEmpty()) {
            prof.append("нет активных замеров");
        } else {
            int max = Math.min(3, samples.size());
            for (int i = 0; i < max; i++) {
                ScriptProfiler.Sample s = samples.get(i);
                if (i > 0) prof.append("  ·  ");
                prof.append(s.name).append(" ").append(String.format(Locale.ROOT, "%.2fms", s.avgMs));
            }
        }
        Ui.textClipRow(prof.toString(), x + g.scaled(6f), y, topBarH, w - g.scaled(12f), g.scaled(5.2f), UiTheme.textDim(baseA));

        float logY = y + topBarH + gap;
        float logH = Math.max(g.scaled(30f), h - topBarH - evalH - gap * 2f);
        Ui.inset(x, logY, w, logH, g.radiusControl, (int) (baseA * 0.65f));

        List<axelotol.modules.module.script.ScriptConsole.Line> lines = axelotol.modules.module.script.ScriptConsole.lines();
        Scissor.enable(x, logY, w, logH, 2.0f);
        if (lines.isEmpty()) {
            Ui.textCentered("Консоль пуста — выводи через console.log() или выполни JS ниже", x + w * 0.5f, logY + logH * 0.5f, g.metaSize, UiTheme.textFaint(baseA));
        } else {
            float rowH = g.scaled(13f);
            float fontSize = g.scaled(5.6f);
            float cy = logY + g.scaled(3f) + scrollOf(activeTab);
            java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("HH:mm:ss");
            for (int i = lines.size() - 1; i >= 0; i--) {
                if (cy > logY + logH) break;
                if (cy + rowH >= logY) {
                    axelotol.modules.module.script.ScriptConsole.Line line = lines.get(i);
                    boolean hov = inside(mx, my, x + g.scaled(2f), cy, w - g.scaled(4f), rowH);
                    if (hov) {
                        Ui.fill(x + g.scaled(2f), cy, w - g.scaled(4f), rowH, g.scaled(2f), UiTheme.raised((int) (baseA * 0.55f)));
                        ClickGui.INSTANCE.setTooltip("Клик — скопировать строку");
                    }
                    String prefix = "[" + fmt.format(new java.util.Date(line.time)) + "] ";
                    int col = "error".equals(line.kind) ? UiTheme.bad(baseA)
                            : "warn".equals(line.kind) ? UiTheme.warn(baseA)
                            : UiTheme.textDim(baseA);
                    Fonts.CODE.draw(Fonts.CODE.clip(prefix + line.text, w - g.scaled(14f), fontSize, "..."),
                            x + g.scaled(6f), cy + (rowH - Fonts.CODE.getHeight(fontSize)) * 0.5f, fontSize, col);
                }
                cy += rowH;
            }
        }
        Scissor.disable();
        renderScrollbar(x, logY, w, logH, baseA, g);

        float evalY = logY + logH + gap;
        float runW = g.scaled(50f);
        float evalW = Math.max(g.scaled(60f), w - runW - gap);
        drawInput(x, evalY, evalW, evalH, scriptEvalInput, "> JS eval (напр. me.health(), combat.totems())",
                focusedInput == InputKind.SCRIPT_EVAL, mx, my, baseA, g);
        drawButton("Запуск", x + evalW + gap, evalY, runW, evalH,
                inside(mx, my, x + evalW + gap, evalY, runW, evalH), true, baseA, g);
    }

    private void renderScriptRow(axelotol.modules.module.ScriptModule script, float x, float y, float w, float h, boolean hov, float mx, float my, int baseA, GuiLayout g) {
        boolean on = script.isScriptEnabled();
        boolean broken = on && script.getCompileError() != null;
        boolean live = on && !broken && script.isState();
        float btn = h - g.scaled(11f);
        float gap = rowGap(g);
        float buttonsW = btn * 4f + gap * 3f;
        drawRowSurface(x, y, w, h, hov, baseA, g);
        if (live) Ui.selection(x + g.scaled(1.5f), y, w - g.scaled(3f), h, g.radiusRow, baseA);
        else if (broken) Ui.fill(x + g.scaled(1.5f), y, w - g.scaled(3f), h, g.radiusRow, UiTheme.bad((int) (baseA * 0.08f)));

        float iconSize = h - g.scaled(13f), iconX = x + g.scaled(7f);
        Icon badge = broken ? Icon.WARNING : !on ? Icon.VISIBILITY_OFF : live ? Icon.CHECK_CIRCLE : Icon.CODE;
        drawRowBadge(badge, iconX, y + (h - iconSize) * 0.5f, iconSize, baseA, g);

        float textX = iconX + iconSize + g.scaled(6f);
        float textLimit = Math.max(g.scaled(20f), x + w - buttonsW - g.scaled(14f) - textX);
        float nameSize = g.scaled(6.4f), metaSize = g.scaled(5.1f);
        float nameH = Ui.titleHeight(nameSize), metaH = Ui.textHeight(metaSize);
        float top = y + (h - nameH - g.scaled(2.5f) - metaH) * 0.5f;

        String title = script.getName();
        String fileBase = script.getFileName();
        StringBuilder topText = new StringBuilder(title);
        if (fileBase != null && !fileBase.equalsIgnoreCase(title + ".js")) {
            topText.append("  (").append(fileBase).append(")");
        }
        topText.append("  ·  ").append(script.getCategory().name());
        if (live) {
            double cpu = script.getCpuMs();
            if (cpu > 0.001) topText.append("  ·  ").append(String.format(Locale.ROOT, "%.2fms", cpu));
        }
        Ui.titleClipRow(topText.toString(), textX, top, nameH, textLimit, nameSize,
                broken ? UiTheme.bad(baseA) : on ? UiTheme.text(baseA) : UiTheme.textDim(baseA));

        String status = !on ? "Отключён (disabled/)" : broken ? "Ошибка" : live ? "Работает" : "Готов";
        String detail = broken ? formatCompileError(script.getCompileError()) : script.getDescription();
        StringBuilder meta = new StringBuilder(status);
        if (on && !broken) meta.append(" · ").append(script.handlerCount()).append(" событ.");
        if (detail != null && !detail.isBlank()) meta.append(" · ").append(detail);
        int metaColor = broken ? UiTheme.bad(baseA) : live ? UiTheme.good(baseA) : UiTheme.textGhost(baseA);
        Ui.textClipRow(meta.toString(), textX, top + nameH + g.scaled(2.5f), metaH, textLimit, metaSize, metaColor);

        float bx = x + w - buttonsW - g.scaled(7f), by = y + (h - btn) * 0.5f;
        if (hov && mx < bx - g.scaled(4f)) {
            if (broken) ClickGui.INSTANCE.setTooltip("Ошибка: " + formatCompileError(script.getCompileError()) + " (ЛКМ — открыть код)");
            else if (on) ClickGui.INSTANCE.setTooltip("ЛКМ — " + (live ? "выключить" : "включить") + " · ПКМ — редактор");
            else ClickGui.INSTANCE.setTooltip("ЛКМ — вернуть из disabled/ · ПКМ — редактор");
        }

        if (on) {
            scriptToggleButton(live, bx, by, btn, mx, my, baseA, g);
            scriptActionButton(Icon.EDIT, "Открыть в редакторе", bx + btn + gap, by, btn, false, mx, my, baseA, g);
            scriptActionButton(Icon.SYNC, "Перезагрузить скрипт", bx + (btn + gap) * 2f, by, btn, false, mx, my, baseA, g);
            scriptActionButton(Icon.VISIBILITY_OFF, "Убрать файл в disabled/", bx + (btn + gap) * 3f, by, btn, false, mx, my, baseA, g);
        } else {
            scriptActionButton(Icon.PLAY, "Включить файл", bx, by, btn, false, mx, my, baseA, g);
            scriptActionButton(Icon.EDIT, "Открыть код", bx + btn + gap, by, btn, false, mx, my, baseA, g);
            scriptActionButton(Icon.COPY, "Клонировать файл", bx + (btn + gap) * 2f, by, btn, false, mx, my, baseA, g);
            scriptActionButton(Icon.CLOSE, "Удалить файл (двойной клик)", bx + (btn + gap) * 3f, by, btn, true, mx, my, baseA, g);
        }
    }

    private void scriptToggleButton(boolean live, float x, float y, float size, float mx, float my, int baseA, GuiLayout g) {
        boolean hov = inside(mx, my, x, y, size, size);
        if (live) {
            Ui.fill(x, y, size, size, g.radiusChip, UiTheme.good((int) (baseA * (hov ? 0.30f : 0.18f))));
        } else if (hov) {
            Ui.fill(x, y, size, size, g.radiusChip, UiTheme.accentWash(baseA, 0.16f));
        }
        int color = live ? UiTheme.good(baseA) : hov ? UiTheme.iconOn(baseA) : UiTheme.icon(baseA);
        Icon.POWER.drawInBox(x, y, size, size, g.iconSm, color);
        if (hov) ClickGui.INSTANCE.setTooltip(live ? "Выключить модуль" : "Включить модуль");
    }

    private void scriptActionButton(Icon icon, String tooltip, float x, float y, float size, boolean danger, float mx, float my, int baseA, GuiLayout g) {
        boolean hov = inside(mx, my, x, y, size, size);
        drawIconButton(icon, x, y, size, hov, danger, baseA, g);
        if (hov) ClickGui.INSTANCE.setTooltip(tooltip);
    }

    private void scriptToolButton(Icon icon, String tooltip, float x, float y, float size, float mx, float my, int baseA, GuiLayout g) {
        boolean hov = inside(mx, my, x, y, size, size);
        Ui.chip(x, y, size, size, g.radiusChip, baseA, 0f);
        if (hov) Ui.hover(x, y, size, size, g.radiusChip, baseA, 1f);
        icon.drawInBox(x, y, size, size, g.iconSm, hov ? UiTheme.iconOn(baseA) : UiTheme.icon(baseA));
        if (hov) ClickGui.INSTANCE.setTooltip(tooltip);
    }

    private String formatBytes(long bytes) {
        if (bytes < 1024L) return bytes + " B";
        if (bytes < 1024L * 1024L) return String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0);
        return String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    private void flushCloudSelection(Set<CloudSystem.Section> selected) {
        try {
            if (selected.contains(CloudSystem.Section.PROFILES)) ConfigSystem.getInstance().save();
            if (selected.contains(CloudSystem.Section.INTERFACE)) {
                axelotol.util.config.impl.bind.GuiConfig.getInstance().save();
                axelotol.util.config.impl.drag.DragConfig.getInstance().save();
            }
            if (selected.contains(CloudSystem.Section.SOCIAL)) {
                axelotol.util.config.impl.friend.FriendConfig.getInstance().save();
                axelotol.util.config.impl.staff.StaffConfig.getInstance().save();
            }
            if (selected.contains(CloudSystem.Section.BINDS)) axelotol.util.config.impl.bind.BindConfig.getInstance().save();
            if (selected.contains(CloudSystem.Section.TOOLS)) {
                axelotol.util.config.impl.blockesp.BlockESPConfig.getInstance().save();
                axelotol.util.config.impl.macro.MacroConfig.getInstance().save();
                axelotol.util.config.impl.way.WayConfig.getInstance().save();
                axelotol.util.config.impl.prefix.PrefixConfig.getInstance().save();
            }
            if (selected.contains(CloudSystem.Section.VANILLA) && MinecraftClient.getInstance().options != null) {
                MinecraftClient.getInstance().options.write();
            }
        } catch (Exception e) {
            notice(e.getMessage(), false);
        }
    }

    private void applyCloudRestore(Set<CloudSystem.Section> selected) {
        try {
            if (selected.contains(CloudSystem.Section.PROFILES)) ConfigSystem.getInstance().reload();
            if (selected.contains(CloudSystem.Section.INTERFACE)) {
                axelotol.util.config.impl.bind.GuiConfig.getInstance().load();
                axelotol.util.config.impl.drag.DragConfig.getInstance().load();
            }
            if (selected.contains(CloudSystem.Section.SOCIAL)) {
                axelotol.util.config.impl.friend.FriendConfig.getInstance().load();
                axelotol.util.config.impl.staff.StaffConfig.getInstance().load();
            }
            if (selected.contains(CloudSystem.Section.BINDS)) axelotol.util.config.impl.bind.BindConfig.getInstance().load();
            if (selected.contains(CloudSystem.Section.TOOLS)) {
                axelotol.util.config.impl.blockesp.BlockESPConfig.getInstance().load();
                axelotol.util.config.impl.macro.MacroConfig.getInstance().load();
                axelotol.util.config.impl.way.WayConfig.getInstance().load();
                axelotol.util.config.impl.prefix.PrefixConfig.getInstance().load();
            }
            if (selected.contains(CloudSystem.Section.SCRIPTS)) {
                axelotol.modules.module.ScriptManager.getInstance().reloadScripts(AxelotolClient.getInstance().getCore().getModuleRepository());
            }
            refreshSnapshots(true);
        } catch (Exception e) {
            notice(e.getMessage(), false);
        }
    }

    private boolean handleScriptsClick(float mx, float my, int button, float px, float py, float pw, float ph, GuiLayout g) {
        float ix = contentX(px, g);
        float iy = inputY(py, g);
        float iw = listW(pw, g);
        float ih = g.scaled(22f);
        float gap = g.scaled(3.5f);
        float iconBtn = ih;
        float createW = g.scaled(46f);
        float presetW = g.scaled(52f);
        float rightToolsW = iconBtn * 3f + gap * 2f;
        float fieldW = Math.max(g.scaled(60f), iw - presetW - createW - rightToolsW - gap * 3f);

        if (button == 0 && inside(mx, my, ix, iy, fieldW, ih)) {
            focusedInput = InputKind.SCRIPT_NAME;
            inputSelectedAll = false;
            return true;
        }
        float presetX = ix + fieldW + gap;
        if ((button == 0 || button == 1) && inside(mx, my, presetX, iy, presetW, ih)) {
            scriptPresetIdx = Math.floorMod(scriptPresetIdx + (button == 0 ? 1 : -1), SCRIPT_PRESETS.length);
            notice("Шаблон: " + SCRIPT_PRESET_LABELS[scriptPresetIdx], true);
            return true;
        }
        float createX = presetX + presetW + gap;
        if (button == 0 && inside(mx, my, createX, iy, createW, ih)) {
            createScriptFromUi();
            return true;
        }
        float reloadX = createX + createW + gap;
        if (button == 0 && inside(mx, my, reloadX, iy, iconBtn, ih)) {
            axelotol.modules.module.ScriptManager.getInstance().reloadScripts(AxelotolClient.getInstance().getCore().getModuleRepository());
            refreshSnapshots(true);
            notice("Все скрипты перезагружены", true);
            return true;
        }
        float folderX = reloadX + iconBtn + gap;
        if (button == 0 && inside(mx, my, folderX, iy, iconBtn, ih)) {
            AxelotolPaths.open(AxelotolPaths.scripts());
            return true;
        }
        float docsX = folderX + iconBtn + gap;
        if (button == 0 && inside(mx, my, docsX, iy, iconBtn, ih)) {
            ScriptDocs.ensure();
            AxelotolPaths.open(ScriptDocs.entryFile());
            notice("Документация открыта", true);
            return true;
        }

        float subY = listY(py, g);
        float subH = scriptSubBarH(g);
        if (button == 0 && inside(mx, my, ix, subY, iw, subH)) {
            if (scriptFilter == ScriptFilter.CONSOLE) {
                float clrW = g.scaled(46f);
                if (inside(mx, my, ix + iw - clrW, subY, clrW, subH)) {
                    axelotol.modules.module.script.ScriptConsole.clear();
                    ScriptProfiler.reset();
                    resetScroll();
                    notice("Консоль очищена", true);
                    return true;
                }
            }
            int allCount = scriptSnapshot.size();
            int liveCount = 0, errCount = 0, disCount = 0;
            for (axelotol.modules.module.ScriptModule s : scriptSnapshot) {
                if (!s.isScriptEnabled()) disCount++;
                else if (s.getCompileError() != null || s.getRuntimeErrors() > 0) errCount++;
                else if (s.isState()) liveCount++;
            }
            float cx = ix;
            float fGap = g.scaled(3f);
            float textSize = g.scaled(5.4f);
            for (ScriptFilter tab : ScriptFilter.values()) {
                int count = switch (tab) {
                    case ALL -> allCount;
                    case LIVE -> liveCount;
                    case ERRORS -> errCount;
                    case DISABLED -> disCount;
                    case CONSOLE -> axelotol.modules.module.script.ScriptConsole.lines().size();
                };
                String label = tab == ScriptFilter.CONSOLE && count == 0 ? tab.label : tab.label + " " + count;
                float bw = Math.max(g.scaled(34f), Ui.titleWidth(label, textSize) + g.scaled(12f));
                if (inside(mx, my, cx, subY, bw, subH)) {
                    scriptFilter = tab;
                    if (tab != ScriptFilter.CONSOLE && focusedInput == InputKind.SCRIPT_EVAL) {
                        focusedInput = InputKind.NONE;
                    }
                    resetScroll();
                    return true;
                }
                cx += bw + fGap;
            }
        }

        float lx = ix;
        float ly = subY + subH + g.scaled(4f);
        float lw = iw;
        float lh = Math.max(0f, listHeight(ph, g) - subH - g.scaled(4f));

        if (scriptFilter == ScriptFilter.CONSOLE) {
            float topBarH = g.scaled(15f);
            float evalH = g.scaled(20f);
            float cGap = g.scaled(4f);
            float logY = ly + topBarH + cGap;
            float logH = Math.max(g.scaled(30f), lh - topBarH - evalH - cGap * 2f);
            float evalY = logY + logH + cGap;
            float runW = g.scaled(50f);
            float evalW = Math.max(g.scaled(60f), lw - runW - cGap);
            if (button == 0 && inside(mx, my, lx, evalY, evalW, evalH)) {
                focusedInput = InputKind.SCRIPT_EVAL;
                inputSelectedAll = false;
                return true;
            }
            if (button == 0 && inside(mx, my, lx + evalW + cGap, evalY, runW, evalH)) {
                runScriptEval();
                return true;
            }
            if (button == 0 && inside(mx, my, lx, logY, lw, logH)) {
                List<axelotol.modules.module.script.ScriptConsole.Line> lines = axelotol.modules.module.script.ScriptConsole.lines();
                float rowH = g.scaled(13f);
                float cy = logY + g.scaled(3f) + scrollOf(activeTab);
                for (int i = lines.size() - 1; i >= 0; i--) {
                    if (my >= cy && my <= cy + rowH) {
                        GLFW.glfwSetClipboardString(MinecraftClient.getInstance().getWindow().getHandle(), lines.get(i).text);
                        notice("Строка скопирована", true);
                        return true;
                    }
                    cy += rowH;
                }
            }
            return false;
        }

        if (!inside(mx, my, lx, ly, lw, lh)) return false;

        float rowH = scriptRowH(g);
        float y = ly + scrollOf(activeTab);
        for (axelotol.modules.module.ScriptModule script : scripts()) {
            if (y + rowH >= ly && y <= ly + lh && inside(mx, my, lx, y, lw, rowH)) {
                if (button == 1) {
                    openScriptEditor(script);
                    return true;
                }
                if (button != 0) return false;
                float btnW = rowH - g.scaled(11f), bh = btnW, btnGap = rowGap(g);
                float bx = lx + lw - btnW * 4f - btnGap * 3f - g.scaled(7f);
                float by = y + (rowH - bh) * 0.5f;

                if (script.isScriptEnabled()) {
                    if (inside(mx, my, bx, by, btnW, bh)) {
                        toggleScriptModule(script);
                        return true;
                    }
                    if (inside(mx, my, bx + btnW + btnGap, by, btnW, bh)) {
                        openScriptEditor(script);
                        return true;
                    }
                    if (inside(mx, my, bx + (btnW + btnGap) * 2f, by, btnW, bh)) {
                        axelotol.modules.module.ScriptManager.getInstance().reloadScript(
                                AxelotolClient.getInstance().getCore().getModuleRepository(), script.getFileName());
                        refreshSnapshots(true);
                        notice("Перезагружен: " + script.getName(), true);
                        return true;
                    }
                    if (inside(mx, my, bx + (btnW + btnGap) * 3f, by, btnW, bh)) {
                        if (axelotol.modules.module.ScriptManager.getInstance().disableFile(script.getFileName())) {
                            axelotol.modules.module.ScriptManager.getInstance().reloadScripts(AxelotolClient.getInstance().getCore().getModuleRepository());
                            refreshSnapshots(true);
                            notice("Убран в disabled/: " + script.getFileName(), true);
                        }
                        return true;
                    }
                    if (script.getCompileError() != null) {
                        openScriptEditor(script);
                    } else {
                        toggleScriptModule(script);
                    }
                    return true;
                } else {
                    if (inside(mx, my, bx, by, btnW, bh)) {
                        if (axelotol.modules.module.ScriptManager.getInstance().enableFile(script.getFileName())) {
                            axelotol.modules.module.ScriptManager.getInstance().reloadScripts(AxelotolClient.getInstance().getCore().getModuleRepository());
                            refreshSnapshots(true);
                            notice("Включён: " + script.getFileName(), true);
                        }
                        return true;
                    }
                    if (inside(mx, my, bx + btnW + btnGap, by, btnW, bh)) {
                        openScriptEditor(script);
                        return true;
                    }
                    if (inside(mx, my, bx + (btnW + btnGap) * 2f, by, btnW, bh)) {
                        Path copy = axelotol.modules.module.ScriptManager.getInstance().duplicateScript(script);
                        if (copy != null) {
                            axelotol.modules.module.ScriptManager.getInstance().reloadScripts(AxelotolClient.getInstance().getCore().getModuleRepository());
                            refreshSnapshots(true);
                            notice("Клонирован: " + copy.getFileName(), true);
                        }
                        return true;
                    }
                    if (inside(mx, my, bx + (btnW + btnGap) * 3f, by, btnW, bh)) {
                        if (confirm("del_script_" + script.getFileName(), "Нажми ещё раз, чтобы удалить " + script.getFileName())) {
                            if (axelotol.modules.module.ScriptManager.getInstance().deleteScriptFile(script)) {
                                axelotol.modules.module.ScriptManager.getInstance().reloadScripts(AxelotolClient.getInstance().getCore().getModuleRepository());
                                refreshSnapshots(true);
                                notice("Удалён: " + script.getFileName(), true);
                            }
                        }
                        return true;
                    }
                    if (axelotol.modules.module.ScriptManager.getInstance().enableFile(script.getFileName())) {
                        axelotol.modules.module.ScriptManager.getInstance().reloadScripts(AxelotolClient.getInstance().getCore().getModuleRepository());
                        refreshSnapshots(true);
                        notice("Включён: " + script.getFileName(), true);
                    }
                    return true;
                }
            }
            y += rowH + rowGap(g);
        }
        return false;
    }

    private void toggleScriptModule(axelotol.modules.module.ScriptModule script) {
        if (script.getCompileError() != null) {
            notice("Ошибка компиляции — открой редактор", false);
            openScriptEditor(script);
            return;
        }
        script.switchState();
        notice(script.getName() + (script.isState() ? " включён" : " выключен"), true);
    }

    private void openScriptEditor(axelotol.modules.module.ScriptModule script) {
        editingScript = script;
        editorLines.clear();
        cursorLine = 0;
        cursorCol = 0;
        editorScroll = 0f;
        editorScrollX = 0f;
        editorFind.reset();
        findOpen = false;
        targetEditorScroll = 0f;
        try {
            Path path = axelotol.modules.module.ScriptManager.getInstance().resolvePath(script);
            if (path != null && Files.exists(path)) {
                String content = Files.readString(path, java.nio.charset.StandardCharsets.UTF_8);
                String[] split = content.split("\r?\n", -1);
                for (String s : split) {
                    editorLines.add(s);
                }
            }
        } catch (Exception e) {
            editorLines.add("var script = {");
            editorLines.add("    name: \"" + script.getName() + "\",");
            editorLines.add("    description: \"\",");
            editorLines.add("    category: \"Misc\",");
            editorLines.add("    onEnable: function () {},");
            editorLines.add("    onDisable: function () {},");
            editorLines.add("    onTick: function () {}");
            editorLines.add("};");
        }
        if (editorLines.isEmpty()) {
            editorLines.add("");
        }
        int errLine = script.getErrorLine();
        if (errLine > 0 && errLine <= editorLines.size()) {
            cursorLine = errLine - 1;
            cursorCol = 0;
            editorConsoleOpen = true;
        }
        clearSel();
        editorUndo.clear();
        editorRedo.clear();
        editorDirty = false;
        editorExitArmed = 0L;
        inEditor = true;
        keepCursorVisible();
    }

    private record Snap(List<String> lines, int line, int col) {}

    private boolean editorKey(int key, int mods) {
        boolean ctrl = (mods & GLFW.GLFW_MOD_CONTROL) != 0;
        boolean shift = (mods & GLFW.GLFW_MOD_SHIFT) != 0;
        boolean alt = (mods & GLFW.GLFW_MOD_ALT) != 0;
        clampCursor();
        if (ctrl && key == GLFW.GLFW_KEY_F) {
            findOpen = true;
            editorFind.selectAll();
            return true;
        }
        if (findOpen && editorFind.isFocused()) {
            if (key == GLFW.GLFW_KEY_ESCAPE) { findOpen = false; editorFind.setFocused(false); }
            else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) findNext(shift, false);
            else if (!(ctrl && key == GLFW.GLFW_KEY_S)) { editorFind.keyPressed(key, mods); findNext(false, true); }
            if (!(ctrl && key == GLFW.GLFW_KEY_S)) return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_S) {
            saveEditorScript();
            return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_A) {
            anchorLine = 0;
            anchorCol = 0;
            cursorLine = editorLines.size() - 1;
            cursorCol = lineAt(cursorLine).length();
            keepCursorVisible();
            return true;
        }
        if (ctrl && (key == GLFW.GLFW_KEY_C || key == GLFW.GLFW_KEY_X)) {
            copyEditor(key == GLFW.GLFW_KEY_X);
            return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_V) {
            String clip = GLFW.glfwGetClipboardString(MinecraftClient.getInstance().getWindow().getHandle());
            if (clip != null && !clip.isEmpty()) {
                pushUndo(false);
                deleteSel();
                insertText(clip.replace("\r", ""));
            }
            return true;
        }
        if (ctrl && (key == GLFW.GLFW_KEY_Y || (shift && key == GLFW.GLFW_KEY_Z))) {
            stepHistory(false);
            return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_Z) {
            stepHistory(true);
            return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_D) {
            duplicateLines();
            return true;
        }
        if (ctrl && (key == GLFW.GLFW_KEY_L || key == GLFW.GLFW_KEY_K)) {
            deleteLines();
            return true;
        }
        if (ctrl && (key == GLFW.GLFW_KEY_SLASH || key == GLFW.GLFW_KEY_KP_DIVIDE)) {
            toggleComment();
            return true;
        }
        if (alt && (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN)) {
            moveLines(key == GLFW.GLFW_KEY_UP ? -1 : 1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (findOpen) { findOpen = false; editorFind.setFocused(false); return true; }
            if (hasSel()) clearSel();
            else closeEditor();
            return true;
        }
        if (key == GLFW.GLFW_KEY_TAB) {
            if (hasSel() && selLines()[0] != selLines()[1]) {
                indentBlock(shift);
            } else if (shift) {
                indentBlock(true);
            } else {
                pushUndo(false);
                deleteSel();
                insertText("    ");
            }
            return true;
        }
        if (isNavKey(key)) {
            if (shift) beginSel();
            else clearSel();
            navigate(key, ctrl);
            keepCursorVisible();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            pushUndo(false);
            deleteSel();
            breakLine();
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE) {
            pushUndo(true);
            if (hasSel()) deleteSel();
            else if (ctrl) eraseWord(false);
            else eraseBack();
            keepCursorVisible();
            return true;
        }
        if (key == GLFW.GLFW_KEY_DELETE) {
            pushUndo(true);
            if (hasSel()) deleteSel();
            else if (ctrl) eraseWord(true);
            else eraseForward();
            keepCursorVisible();
            return true;
        }
        return true;
    }

    private boolean editorChar(char chr, int mods) {
        if ((mods & GLFW.GLFW_MOD_CONTROL) != 0 || Character.isISOControl(chr)) return true;
        if (findOpen && editorFind.charTyped(chr)) { findNext(false, true); return true; }
        clampCursor();
        String pair = pairFor(chr);
        if (hasSel() && pair != null) {
            pushUndo(false);
            String inner = selText();
            deleteSel();
            insertText(chr + inner + pair);
            return true;
        }
        pushUndo(true);
        deleteSel();
        String line = lineAt(cursorLine);
        if (isCloser(chr) && cursorCol < line.length() && line.charAt(cursorCol) == chr) {
            cursorCol++;
            return true;
        }
        boolean room = cursorCol >= line.length() || !Character.isLetterOrDigit(line.charAt(cursorCol));
        String insert = pair != null && room ? chr + pair : String.valueOf(chr);
        editorLines.set(cursorLine, line.substring(0, cursorCol) + insert + line.substring(cursorCol));
        cursorCol++;
        keepCursorVisible();
        return true;
    }

    private void closeEditor() {
        if (editorDirty && System.currentTimeMillis() - editorExitArmed > 2600L) {
            editorExitArmed = System.currentTimeMillis();
            notice("Есть несохранённые правки: Ctrl+S или Esc ещё раз", false);
            return;
        }
        inEditor = false;
        findOpen = false;
        editorWide = false;
        editorFind.reset();
        editingScript = null;
        editorDirty = false;
        clearSel();
        refreshSnapshots(true);
    }

    private void navigate(int key, boolean ctrl) {
        String line = lineAt(cursorLine);
        switch (key) {
            case GLFW.GLFW_KEY_LEFT -> {
                if (ctrl) cursorCol = wordLeft(line, cursorCol);
                else if (cursorCol > 0) cursorCol--;
                else if (cursorLine > 0) {
                    cursorLine--;
                    cursorCol = lineAt(cursorLine).length();
                }
            }
            case GLFW.GLFW_KEY_RIGHT -> {
                if (ctrl) cursorCol = wordRight(line, cursorCol);
                else if (cursorCol < line.length()) cursorCol++;
                else if (cursorLine < editorLines.size() - 1) {
                    cursorLine++;
                    cursorCol = 0;
                }
            }
            case GLFW.GLFW_KEY_UP -> {
                if (cursorLine > 0) cursorLine--;
                else cursorCol = 0;
            }
            case GLFW.GLFW_KEY_DOWN -> {
                if (cursorLine < editorLines.size() - 1) cursorLine++;
                else cursorCol = lineAt(cursorLine).length();
            }
            case GLFW.GLFW_KEY_HOME -> {
                if (ctrl) cursorLine = 0;
                int indent = indentOf(lineAt(cursorLine)).length();
                cursorCol = cursorCol == indent ? 0 : indent;
            }
            case GLFW.GLFW_KEY_END -> {
                if (ctrl) cursorLine = editorLines.size() - 1;
                cursorCol = lineAt(cursorLine).length();
            }
            case GLFW.GLFW_KEY_PAGE_UP -> cursorLine = Math.max(0, cursorLine - 12);
            default -> cursorLine = Math.min(editorLines.size() - 1, cursorLine + 12);
        }
        cursorCol = Math.min(cursorCol, lineAt(cursorLine).length());
    }

    private void breakLine() {
        String line = lineAt(cursorLine);
        String before = line.substring(0, cursorCol);
        String after = line.substring(cursorCol);
        String indent = indentOf(before);
        String trimmed = before.trim();
        boolean opened = trimmed.endsWith("{") || trimmed.endsWith("[") || trimmed.endsWith("(");
        String body = opened ? indent + "    " : indent;
        boolean split = opened && !after.isEmpty() && isCloser(after.charAt(0));
        editorLines.set(cursorLine, before);
        editorLines.add(cursorLine + 1, split ? body : body + after);
        if (split) editorLines.add(cursorLine + 2, indent + after);
        cursorLine++;
        cursorCol = body.length();
        keepCursorVisible();
    }

    private void eraseBack() {
        String line = lineAt(cursorLine);
        if (cursorCol == 0) {
            if (cursorLine == 0) return;
            String prev = lineAt(cursorLine - 1);
            editorLines.set(cursorLine - 1, prev + line);
            editorLines.remove(cursorLine);
            cursorLine--;
            cursorCol = prev.length();
            return;
        }
        String before = line.substring(0, cursorCol);
        if (before.isBlank() && cursorCol % 4 == 0) {
            editorLines.set(cursorLine, line.substring(0, cursorCol - 4) + line.substring(cursorCol));
            cursorCol -= 4;
            return;
        }
        int drop = 1;
        if (cursorCol < line.length()) {
            String pair = pairFor(line.charAt(cursorCol - 1));
            if (pair != null && pair.charAt(0) == line.charAt(cursorCol)) drop = 2;
        }
        editorLines.set(cursorLine, line.substring(0, cursorCol - 1) + line.substring(cursorCol - 1 + drop));
        cursorCol--;
    }

    private void eraseForward() {
        String line = lineAt(cursorLine);
        if (cursorCol < line.length()) {
            editorLines.set(cursorLine, line.substring(0, cursorCol) + line.substring(cursorCol + 1));
            return;
        }
        if (cursorLine >= editorLines.size() - 1) return;
        editorLines.set(cursorLine, line + lineAt(cursorLine + 1));
        editorLines.remove(cursorLine + 1);
    }

    private void eraseWord(boolean forward) {
        String line = lineAt(cursorLine);
        if (forward) {
            int to = wordRight(line, cursorCol);
            if (to == cursorCol) {
                eraseForward();
                return;
            }
            editorLines.set(cursorLine, line.substring(0, cursorCol) + line.substring(to));
            return;
        }
        int from = wordLeft(line, cursorCol);
        if (from == cursorCol) {
            eraseBack();
            return;
        }
        editorLines.set(cursorLine, line.substring(0, from) + line.substring(cursorCol));
        cursorCol = from;
    }

    private void duplicateLines() {
        pushUndo(false);
        int[] span = selLines();
        List<String> copy = new ArrayList<>(editorLines.subList(span[0], span[1] + 1));
        editorLines.addAll(span[1] + 1, copy);
        int shift = span[1] - span[0] + 1;
        cursorLine += shift;
        if (anchorLine >= 0) anchorLine += shift;
        keepCursorVisible();
    }

    private void deleteLines() {
        pushUndo(false);
        int[] span = selLines();
        for (int i = span[1]; i >= span[0]; i--) editorLines.remove(i);
        if (editorLines.isEmpty()) editorLines.add("");
        clearSel();
        cursorLine = Math.min(span[0], editorLines.size() - 1);
        cursorCol = Math.min(cursorCol, lineAt(cursorLine).length());
        keepCursorVisible();
    }

    private void moveLines(int dir) {
        int[] span = selLines();
        if (dir < 0 ? span[0] == 0 : span[1] >= editorLines.size() - 1) return;
        pushUndo(false);
        if (dir < 0) editorLines.add(span[1], editorLines.remove(span[0] - 1));
        else editorLines.add(span[0], editorLines.remove(span[1] + 1));
        cursorLine += dir;
        if (anchorLine >= 0) anchorLine += dir;
        keepCursorVisible();
    }

    private void toggleComment() {
        pushUndo(false);
        int[] span = selLines();
        boolean commented = true;
        for (int i = span[0]; i <= span[1]; i++) {
            String trimmed = lineAt(i).trim();
            if (!trimmed.isEmpty() && !trimmed.startsWith("//")) {
                commented = false;
                break;
            }
        }
        for (int i = span[0]; i <= span[1]; i++) {
            String line = lineAt(i);
            if (line.isBlank()) continue;
            if (commented) {
                int at = line.indexOf("//");
                String rest = line.substring(at + 2);
                if (rest.startsWith(" ")) rest = rest.substring(1);
                editorLines.set(i, line.substring(0, at) + rest);
            } else {
                String indent = indentOf(line);
                editorLines.set(i, indent + "// " + line.substring(indent.length()));
            }
        }
        cursorCol = Math.min(cursorCol, lineAt(cursorLine).length());
    }

    private void indentBlock(boolean out) {
        pushUndo(false);
        int[] span = selLines();
        for (int i = span[0]; i <= span[1]; i++) {
            String line = lineAt(i);
            int delta;
            if (out) {
                int cut = 0;
                while (cut < 4 && cut < line.length() && line.charAt(cut) == ' ') cut++;
                editorLines.set(i, line.substring(cut));
                delta = -cut;
            } else {
                editorLines.set(i, "    " + line);
                delta = 4;
            }
            if (i == cursorLine) cursorCol = Math.max(0, cursorCol + delta);
            if (i == anchorLine) anchorCol = Math.max(0, anchorCol + delta);
        }
    }

    private void copyEditor(boolean cut) {
        String text = hasSel() ? selText() : lineAt(cursorLine) + "\n";
        GLFW.glfwSetClipboardString(MinecraftClient.getInstance().getWindow().getHandle(), text);
        if (!cut) {
            notice(hasSel() ? "Выделение скопировано" : "Строка скопирована", true);
            return;
        }
        pushUndo(false);
        if (hasSel()) deleteSel();
        else deleteLines();
        keepCursorVisible();
    }

    private void insertText(String text) {
        String[] parts = text.split("\n", -1);
        String line = lineAt(cursorLine);
        String before = line.substring(0, cursorCol);
        String after = line.substring(cursorCol);
        if (parts.length == 1) {
            editorLines.set(cursorLine, before + parts[0] + after);
            cursorCol += parts[0].length();
            return;
        }
        editorLines.set(cursorLine, before + parts[0]);
        for (int i = 1; i < parts.length; i++) editorLines.add(cursorLine + i, parts[i]);
        cursorLine += parts.length - 1;
        cursorCol = parts[parts.length - 1].length();
        editorLines.set(cursorLine, lineAt(cursorLine) + after);
        keepCursorVisible();
    }

    private void pushUndo(boolean coalesce) {
        long now = System.currentTimeMillis();
        editorDirty = true;
        editorRedo.clear();
        if (coalesce && !editorUndo.isEmpty() && now - editorUndoAt < 450L) {
            editorUndoAt = now;
            return;
        }
        editorUndoAt = now;
        editorUndo.push(new Snap(List.copyOf(editorLines), cursorLine, cursorCol));
        while (editorUndo.size() > 120) editorUndo.removeLast();
    }

    private void stepHistory(boolean back) {
        Deque<Snap> from = back ? editorUndo : editorRedo;
        Deque<Snap> to = back ? editorRedo : editorUndo;
        if (from.isEmpty()) return;
        to.push(new Snap(List.copyOf(editorLines), cursorLine, cursorCol));
        Snap snap = from.pop();
        editorLines.clear();
        editorLines.addAll(snap.lines());
        if (editorLines.isEmpty()) editorLines.add("");
        cursorLine = Math.min(snap.line(), editorLines.size() - 1);
        cursorCol = Math.min(snap.col(), lineAt(cursorLine).length());
        clearSel();
        editorDirty = true;
        keepCursorVisible();
    }

    private boolean hasSel() {
        return anchorLine >= 0 && (anchorLine != cursorLine || anchorCol != cursorCol);
    }

    private void beginSel() {
        if (anchorLine < 0) {
            anchorLine = cursorLine;
            anchorCol = cursorCol;
        }
    }

    private void clearSel() {
        anchorLine = -1;
        anchorCol = 0;
    }

    private int[] selRange() {
        boolean forward = anchorLine < cursorLine || (anchorLine == cursorLine && anchorCol <= cursorCol);
        return forward
                ? new int[]{anchorLine, anchorCol, cursorLine, cursorCol}
                : new int[]{cursorLine, cursorCol, anchorLine, anchorCol};
    }

    private int[] selLines() {
        if (!hasSel()) return new int[]{cursorLine, cursorLine};
        int[] range = selRange();
        int last = range[3] == 0 && range[2] > range[0] ? range[2] - 1 : range[2];
        return new int[]{range[0], last};
    }

    private String selText() {
        if (!hasSel()) return "";
        int[] r = selRange();
        String last = lineAt(r[2]);
        int end = Math.min(r[3], last.length());
        if (r[0] == r[2]) return last.substring(Math.min(r[1], end), end);
        StringBuilder sb = new StringBuilder(lineAt(r[0]).substring(Math.min(r[1], lineAt(r[0]).length())));
        for (int i = r[0] + 1; i < r[2]; i++) sb.append('\n').append(lineAt(i));
        return sb.append('\n').append(last, 0, end).toString();
    }

    private void deleteSel() {
        if (!hasSel()) return;
        int[] r = selRange();
        String head = lineAt(r[0]).substring(0, r[1]);
        String tail = lineAt(r[2]).substring(Math.min(r[3], lineAt(r[2]).length()));
        for (int i = r[2]; i > r[0]; i--) editorLines.remove(i);
        editorLines.set(r[0], head + tail);
        cursorLine = r[0];
        cursorCol = r[1];
        clearSel();
    }

    private String lineAt(int index) {
        if (editorLines.isEmpty()) editorLines.add("");
        return editorLines.get(Math.max(0, Math.min(index, editorLines.size() - 1)));
    }

    private void clampCursor() {
        if (editorLines.isEmpty()) editorLines.add("");
        cursorLine = Math.max(0, Math.min(cursorLine, editorLines.size() - 1));
        cursorCol = Math.max(0, Math.min(cursorCol, lineAt(cursorLine).length()));
        if (anchorLine >= 0) {
            anchorLine = Math.min(anchorLine, editorLines.size() - 1);
            anchorCol = Math.min(anchorCol, lineAt(anchorLine).length());
        }
    }

    private static boolean isNavKey(int key) {
        return key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_UP
                || key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_HOME || key == GLFW.GLFW_KEY_END
                || key == GLFW.GLFW_KEY_PAGE_UP || key == GLFW.GLFW_KEY_PAGE_DOWN;
    }

    private static int wordLeft(String line, int col) {
        int i = Math.min(col, line.length()) - 1;
        while (i >= 0 && Character.isWhitespace(line.charAt(i))) i--;
        while (i >= 0 && !Character.isWhitespace(line.charAt(i))) i--;
        return i + 1;
    }

    private static int wordRight(String line, int col) {
        int i = Math.min(col, line.length());
        while (i < line.length() && !Character.isWhitespace(line.charAt(i))) i++;
        while (i < line.length() && Character.isWhitespace(line.charAt(i))) i++;
        return i;
    }

    private static String indentOf(String line) {
        int i = 0;
        while (i < line.length() && (line.charAt(i) == ' ' || line.charAt(i) == '\t')) i++;
        return line.substring(0, i);
    }

    private static String pairFor(char c) {
        return switch (c) {
            case '(' -> ")";
            case '[' -> "]";
            case '{' -> "}";
            case '"' -> "\"";
            case '\'' -> "'";
            default -> null;
        };
    }

    private static boolean isCloser(char c) {
        return c == ')' || c == ']' || c == '}' || c == '"' || c == '\'';
    }

    private void saveEditorScript() {
        if (editingScript == null) return;
        try {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < editorLines.size(); i++) {
                sb.append(editorLines.get(i));
                if (i < editorLines.size() - 1) {
                    sb.append("\n");
                }
            }
            Path path = axelotol.modules.module.ScriptManager.getInstance().resolvePath(editingScript);
            if (path == null) {
                notice("Не удалось определить файл скрипта", false);
                return;
            }
            Files.createDirectories(path.getParent());
            Files.writeString(path, sb.toString(), java.nio.charset.StandardCharsets.UTF_8);
            String targetFile = editingScript.getFileName();
            axelotol.modules.module.ScriptManager.getInstance().reloadScript(
                    AxelotolClient.getInstance().getCore().getModuleRepository(), targetFile);
            refreshSnapshots(true);
            for (axelotol.modules.module.ScriptModule s : scriptSnapshot) {
                if (s.getFileName().equalsIgnoreCase(targetFile)) {
                    editingScript = s;
                    break;
                }
            }
            editorDirty = false;
            editorExitArmed = 0L;
            boolean compiled = editingScript.getCompileError() == null;
            if (!compiled) {
                int errLine = editingScript.getErrorLine();
                if (errLine > 0 && errLine <= editorLines.size()) {
                    cursorLine = errLine - 1;
                    cursorCol = 0;
                    keepCursorVisible();
                }
                editorConsoleOpen = true;
            }
            notice(compiled ? "Сохранено и скомпилировано" : "Ошибка компиляции: " + formatCompileError(editingScript.getCompileError()), compiled);
        } catch (Exception e) {
            notice(e.getMessage(), false);
        }
    }

    private void keepCursorVisible() {
        if (lastLayout == null || lastLh <= 0f) return;
        float rowH = codeRow(lastLayout);
        float visible = codeH > 0f ? codeH : lastLh;
        float cursorY = cursorLine * rowH;
        if (cursorY + targetEditorScroll < 0f) {
            targetEditorScroll = -cursorY;
        } else if (cursorY + targetEditorScroll > visible - rowH - lastLayout.scaled(8f)) {
            targetEditorScroll = -(cursorY - visible + rowH + lastLayout.scaled(8f));
        }
        float cursorX = Fonts.CODE.getWidth(lineAt(cursorLine).substring(0, cursorCol), codeSize(lastLayout));
        float room = Math.max(lastLayout.scaled(40f), codeW - gutterW(lastLayout) - lastLayout.scaled(12f));
        if (cursorX < editorScrollX) editorScrollX = cursorX;
        else if (cursorX > editorScrollX + room) editorScrollX = cursorX - room;
        clampEditorScroll(visible, lastLayout);
    }

    private void clampEditorScroll(float lh, GuiLayout g) {
        float rowH = codeRow(g);
        float totalH = editorLines.size() * rowH + g.scaled(8f);
        float maxScroll = Math.max(0f, totalH - lh);
        if (targetEditorScroll > 0f) targetEditorScroll = 0f;
        if (targetEditorScroll < -maxScroll) targetEditorScroll = -maxScroll;
    }

    private String formatCompileError(String rawError) {
        if (rawError == null) return null;
        String err = rawError;
        if (err.contains("Exception: ")) {
            err = err.substring(err.indexOf("Exception: ") + 11);
        }
        err = err.replaceAll("\\(.*\\.js#([0-9]+)\\)", "(строка $1)");
        err = err.replaceAll("#([0-9]+)", "строка $1");
        return err;
    }

    private void findNext(boolean backwards, boolean restart) {
        String query = editorFind.value().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) { findStatus = ""; return; }
        String text = String.join("\n", editorLines).toLowerCase(Locale.ROOT);
        int from = restart ? 0 : cursorCol;
        if (!restart) for (int i = 0; i < cursorLine; i++) from += editorLines.get(i).length() + 1;
        if (backwards && hasSel()) from -= query.length();
        int at = backwards ? text.lastIndexOf(query, from - 1) : text.indexOf(query, from);
        if (at < 0) at = backwards ? text.lastIndexOf(query) : text.indexOf(query);
        if (at < 0) { findStatus = Lang.t("modules.empty"); return; }
        int count = 0;
        for (int pos = text.indexOf(query); pos >= 0; pos = text.indexOf(query, pos + query.length())) count++;
        findStatus = String.valueOf(count);
        cursorLine = 0;
        while (at > editorLines.get(cursorLine).length()) at -= editorLines.get(cursorLine++).length() + 1;
        anchorLine = cursorLine;
        anchorCol = at;
        cursorCol = Math.min(lineAt(cursorLine).length(), at + query.length());
        keepCursorVisible();
    }

    private void renderEditorScrollbar(float lx, float ly, float lw, float lh, int baseA, GuiLayout g) {
        float rowH = codeRow(g);
        float totalH = editorLines.size() * rowH + g.scaled(8f);
        if (totalH <= lh) return;

        float scrollbarH = Math.max(g.scaled(12f), (lh / totalH) * lh);
        float maxScroll = totalH - lh;
        float ratio = -editorScroll / maxScroll;
        float scrollbarY = ly + ratio * (lh - scrollbarH);
        float scrollbarX = lx + lw - g.scaled(4f);

        Ui.fill(scrollbarX, scrollbarY, g.scaled(2f), scrollbarH, g.scaled(1f), UiTheme.textDim((int) (baseA * 0.55f)));
    }

    private static float gutterW(GuiLayout g) {
        return g.scaled(22f);
    }

    private static float codeSize(GuiLayout g) {
        return Ui.size(g.scaled(7f));
    }

    private static float codeRow(GuiLayout g) {
        return Math.max(g.scaled(12f), Fonts.CODE.getHeight(codeSize(g)) + g.scaled(2f));
    }

    private void moveEditorScroll(float top, GuiLayout g) {
        float total = editorLines.size() * codeRow(g) + g.scaled(8f);
        float thumb = Math.max(g.scaled(12f), codeH * codeH / total);
        float ratio = Math.clamp((top - codeY) / Math.max(1f, codeH - thumb), 0f, 1f);
        targetEditorScroll = -Math.max(0f, total - codeH) * ratio;
        editorScroll = targetEditorScroll;
    }

    private static float textX(float lx, GuiLayout g) {
        return lx + gutterW(g) + g.scaled(4f);
    }

    private int rowAt(float my, float ly, GuiLayout g) {
        float rowH = codeRow(g);
        int row = (int) Math.floor((my - (ly + editorScroll + g.scaled(4f))) / rowH);
        return Math.max(0, Math.min(row, editorLines.size() - 1));
    }

    private static int colAt(String line, float localX, float size) {
        if (localX <= 0f) return 0;
        float prev = 0f;
        for (int i = 1; i <= line.length(); i++) {
            float w = Fonts.CODE.getWidth(line.substring(0, i), size);
            if (localX < (prev + w) / 2f) return i - 1;
            prev = w;
        }
        return line.length();
    }

    private static boolean shiftDown() {
        long handle = MinecraftClient.getInstance().getWindow().getHandle();
        return GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
    }

    private void renderEditor(float px, float py, float pw, float ph, float mx, float my, int baseA, GuiLayout g) {
        if (editingScript == null) {
            inEditor = false;
            return;
        }
        float ix = contentX(px, g);
        float iy = inputY(py, g);
        float iw = listW(pw, g);
        float ih = g.scaled(22f);
        float saveW = g.scaled(58f);
        float tool = g.scaled(20f);
        float gap = g.scaled(3f);
        float saveX = ix + iw - saveW;
        float wideX = saveX - tool - gap;
        float findX = wideX - tool - gap;
        float conX = findX - tool - gap;
        float snipX = conX - tool - gap;
        float runX = snipX - tool - gap;

        drawIconButton(Icon.BACK, ix, iy, tool, inside(mx, my, ix, iy, tool, ih), false, baseA, g);
        if (inside(mx, my, ix, iy, tool, ih)) ClickGui.INSTANCE.setTooltip("Назад к списку (Esc)");

        boolean live = editingScript.isScriptEnabled() && editingScript.getCompileError() == null && editingScript.isState();
        String title = editingScript.getFileName() + (editorDirty ? " *" : "");
        Ui.titleClipRow(title, ix + tool + g.scaled(4f), iy, ih,
                Math.max(g.scaled(24f), runX - ix - tool - g.scaled(8f)), g.settingValueSize, UiTheme.text(baseA));

        scriptToggleButton(live, runX, iy + (ih - tool) * 0.5f, tool, mx, my, baseA, g);
        drawIconButton(Icon.BUILD, snipX, iy + (ih - tool) * 0.5f, tool, inside(mx, my, snipX, iy, tool, ih), false, baseA, g);
        if (inside(mx, my, snipX, iy, tool, ih)) {
            ClickGui.INSTANCE.setTooltip("Вставить сниппет: " + SNIPPET_LABELS[Math.floorMod(editorSnippetIdx, SNIPPET_LABELS.length)] + " (ПКМ — сменить)");
        }
        boolean hovCon = inside(mx, my, conX, iy, tool, ih);
        if (editorConsoleOpen) Ui.fill(conX, iy + (ih - tool) * 0.5f, tool, tool, g.radiusChip, UiTheme.accentWash(baseA, 0.22f));
        drawIconButton(Icon.CHAT, conX, iy + (ih - tool) * 0.5f, tool, hovCon, false, baseA, g);
        if (hovCon) ClickGui.INSTANCE.setTooltip("Консоль и ошибки скрипта");

        drawIconButton(Icon.SEARCH, findX, iy + (ih - tool) * 0.5f, tool, inside(mx, my, findX, iy, tool, ih), false, baseA, g);
        drawIconButton(Icon.FULLSCREEN, wideX, iy + (ih - tool) * 0.5f, tool, inside(mx, my, wideX, iy, tool, ih), false, baseA, g);
        drawButton(Lang.t("editor.save"), saveX, iy, saveW, ih, inside(mx, my, saveX, iy, saveW, ih), true, baseA, g);
        if (inside(mx, my, findX, iy, tool, ih)) ClickGui.INSTANCE.setTooltip(Lang.t("editor.find") + " · Ctrl+F");
        if (inside(mx, my, wideX, iy, tool, ih)) ClickGui.INSTANCE.setTooltip(Lang.t("editor.focus"));
        if (inside(mx, my, saveX, iy, saveW, ih)) ClickGui.INSTANCE.setTooltip("Сохранить и перезагрузить (Ctrl+S)");

        float top = listY(py, g);
        if (findOpen) {
            float fw = iw - g.scaled(82f);
            editorFind.render(ix, top, fw, g.scaled(17f), mx, my, baseA, Lang.t("editor.find"), g);
            Ui.textClipRow(findStatus, ix + fw + g.scaled(5f), top, g.scaled(17f), g.scaled(33f), g.microSize, UiTheme.textFaint(baseA));
            drawIconButton(Icon.ARROW_UP, ix + iw - g.scaled(42f), top, g.scaled(18f), false, false, baseA, g);
            drawIconButton(Icon.EXPAND_MORE, ix + iw - g.scaled(22f), top, g.scaled(18f), false, false, baseA, g);
            top += g.scaled(22f);
        }
        float drawerH = editorConsoleOpen ? g.scaled(50f) : 0f;
        codeX = ix;
        codeY = top;
        codeW = iw;
        codeH = Math.max(g.scaled(40f), listHeight(ph, g) - g.scaled(16f) - (findOpen ? g.scaled(22f) : 0f) - (editorConsoleOpen ? drawerH + g.scaled(4f) : 0f));
        float font = codeSize(g);
        float rowH = codeRow(g);
        codeText.update(editorLines, font);
        editorScrollX = Math.clamp(editorScrollX, 0f, Math.max(0f, codeText.width() - codeW + gutterW(g) + g.scaled(12f)));
        float tx = textX(codeX, g) - editorScrollX;
        Ui.fill(codeX, codeY, codeW, codeH, g.radiusControl, UiTheme.insetDeep(baseA));

        int errorLine = editingScript.getErrorLine() > 0 ? editingScript.getErrorLine() - 1 : -1;
        String rawErr = editingScript.getCompileError();
        if (errorLine < 0 && rawErr != null) {
            int hashIdx = rawErr.lastIndexOf('#');
            if (hashIdx != -1) {
                try {
                    errorLine = Integer.parseInt(rawErr.substring(hashIdx + 1).replaceAll("[^0-9]", "")) - 1;
                } catch (Exception ignored) {}
            }
        }

        int[] sel = hasSel() ? selRange() : null;
        Ui.clipStart(codeX, codeY, codeW, codeH);
        float y = codeY + editorScroll + g.scaled(4f);
        for (int i = 0; i < editorLines.size(); i++) {
            if (y > codeY + codeH) break;
            if (y + rowH < codeY) {
                y += rowH;
                continue;
            }
            String numStr = String.valueOf(i + 1);
            float numW = Fonts.CODE.getWidth(numStr, font);
            int numColor = i == errorLine ? UiTheme.bad(baseA) : i == cursorLine ? UiTheme.text(baseA) : UiTheme.textFaint((int) (baseA * 0.8f));
            if (i == cursorLine) Ui.fill(codeX, y, codeW, rowH, 0f, UiTheme.raised((int) (baseA * 0.72f)));
            if (i == errorLine) Ui.fill(codeX, y, codeW, rowH, 0f, UiTheme.bad((int) (baseA * 0.18f)));
            Fonts.CODE.draw(numStr, codeX + gutterW(g) - numW - g.scaled(4f),
                    y + (rowH - Fonts.CODE.getHeight(font)) * 0.5f, font, numColor);
            y += rowH;
        }
        Ui.clipEnd();
        Ui.clipStart(textX(codeX, g), codeY, codeW - gutterW(g) - g.scaled(9f), codeH);
        y = codeY + editorScroll + g.scaled(4f);
        for (int i = 0; i < editorLines.size(); i++) {
            if (y > codeY + codeH) break;
            if (y + rowH < codeY) { y += rowH; continue; }
            String line = editorLines.get(i);
            if (sel != null && i >= sel[0] && i <= sel[2]) {
                int from = i == sel[0] ? Math.min(sel[1], line.length()) : 0;
                int to = i == sel[2] ? Math.min(sel[3], line.length()) : line.length();
                float x0 = tx + Fonts.CODE.getWidth(line.substring(0, from), font);
                float x1 = tx + Fonts.CODE.getWidth(line.substring(0, to), font);
                if (i < sel[2]) x1 += g.scaled(2f);
                Ui.fill(x0, y, Math.max(g.scaled(1.5f), x1 - x0), rowH, g.scaled(1f), UiTheme.accentWash(baseA, 0.3f));
            }
            codeText.draw(i, tx, y + (rowH - Fonts.CODE.getHeight(font)) * 0.5f, baseA);
            if (i == cursorLine && !editorFind.isFocused() && System.currentTimeMillis() % 1000L < 550L) {
                float cursorX = tx + Fonts.CODE.getWidth(line.substring(0, Math.min(cursorCol, line.length())), font);
                Ui.fill(cursorX, y + g.scaled(1f), g.scaled(0.8f), rowH - g.scaled(2f), 0f, UiTheme.text(baseA));
            }
            y += rowH;
        }
        Ui.clipEnd();
        renderEditorScrollbar(codeX, codeY, codeW, codeH, baseA, g);

        float sbY = codeY + codeH + g.scaled(3f);
        if (editorConsoleOpen) {
            float dy = codeY + codeH + g.scaled(4f);
            Ui.inset(codeX, dy, codeW, drawerH, g.radiusControl, (int) (baseA * 0.78f));
            float lineH = g.scaled(11f);
            float fSize = g.scaled(5.2f);
            float ly = dy + g.scaled(3f);
            if (rawErr != null) {
                Fonts.CODE.draw(Fonts.CODE.clip("ERR: " + formatCompileError(rawErr), codeW - g.scaled(10f), fSize, "..."),
                        codeX + g.scaled(5f), ly, fSize, UiTheme.bad(baseA));
                ly += lineH;
            }
            List<axelotol.modules.module.script.ScriptConsole.Line> cLines = axelotol.modules.module.script.ScriptConsole.lines();
            int shown = 0;
            for (int i = cLines.size() - 1; i >= 0 && ly + lineH <= dy + drawerH - g.scaled(2f) && shown < 4; i--, shown++) {
                axelotol.modules.module.script.ScriptConsole.Line cl = cLines.get(i);
                int col = "error".equals(cl.kind) ? UiTheme.bad(baseA)
                        : "warn".equals(cl.kind) ? UiTheme.warn(baseA) : UiTheme.textDim(baseA);
                Fonts.CODE.draw(Fonts.CODE.clip(cl.text, codeW - g.scaled(10f), fSize, "..."), codeX + g.scaled(5f), ly, fSize, col);
                ly += lineH;
            }
            if (rawErr == null && cLines.isEmpty()) {
                Ui.textClipRow("Вывод console.log() и ошибки появятся здесь", codeX + g.scaled(6f), dy, drawerH, codeW - g.scaled(12f), fSize, UiTheme.textFaint(baseA));
            }
            sbY = dy + drawerH + g.scaled(3f);
        }

        float sbH = g.scaled(12f);
        String status = rawErr != null ? formatCompileError(rawErr)
                : (live ? "Работает · " : "Готов · ") + Lang.t(editorDirty ? "editor.changed" : "editor.saved");
        String meta = (cursorLine + 1) + ":" + (cursorCol + 1) + " · " + editorLines.size() + " стр.";
        Ui.textRightRow(meta, ix + iw - g.scaled(3f), sbY, sbH, g.metaSize, UiTheme.textFaint(baseA));
        Ui.textClipRow(status, ix + g.scaled(4f), sbY, sbH, iw - Ui.textWidth(meta, g.metaSize) - g.scaled(16f),
                g.metaSize, rawErr != null ? UiTheme.bad(baseA) : editorDirty ? UiTheme.warn(baseA) : live ? UiTheme.good(baseA) : UiTheme.textFaint(baseA));
        if (rawErr != null && inside(mx, my, ix, sbY, iw, sbH)) ClickGui.INSTANCE.setTooltip(status);
    }

    private boolean handleEditorClick(float mx, float my, int button, float px, float py, float pw, float ph, GuiLayout g) {
        if (editingScript == null) return false;
        float ix = contentX(px, g);
        float iy = inputY(py, g);
        float iw = listW(pw, g);
        float ih = g.scaled(22f);
        float saveW = g.scaled(58f);
        float tool = g.scaled(20f);
        float gap = g.scaled(3f);
        float saveX = ix + iw - saveW;
        float wideX = saveX - tool - gap;
        float findX = wideX - tool - gap;
        float conX = findX - tool - gap;
        float snipX = conX - tool - gap;
        float runX = snipX - tool - gap;

        if ((button == 0 || button == 1) && inside(mx, my, snipX, iy, tool, ih)) {
            if (button == 1) {
                editorSnippetIdx = Math.floorMod(editorSnippetIdx + 1, SNIPPET_LABELS.length);
                notice("Сниппет: " + SNIPPET_LABELS[editorSnippetIdx], true);
            } else {
                pushUndo(false);
                deleteSel();
                insertText(SNIPPET_BODIES[Math.floorMod(editorSnippetIdx, SNIPPET_BODIES.length)]);
                notice("Вставлен сниппет: " + SNIPPET_LABELS[Math.floorMod(editorSnippetIdx, SNIPPET_LABELS.length)], true);
            }
            return true;
        }
        if (button != 0) return false;
        if (inside(mx, my, ix, iy, tool, ih)) {
            closeEditor();
            return true;
        }
        if (inside(mx, my, runX, iy, tool, ih)) {
            if (editorDirty) saveEditorScript();
            if (editingScript != null && editingScript.isScriptEnabled()) {
                toggleScriptModule(editingScript);
            } else {
                notice("Файл находится в disabled/", false);
            }
            return true;
        }
        if (inside(mx, my, conX, iy, tool, ih)) {
            editorConsoleOpen = !editorConsoleOpen;
            return true;
        }
        if (inside(mx, my, saveX, iy, saveW, ih)) {
            saveEditorScript();
            return true;
        }
        if (inside(mx, my, wideX, iy, tool, ih)) { editorWide = !editorWide; return true; }
        if (inside(mx, my, findX, iy, tool, ih)) {
            findOpen = !findOpen;
            editorFind.setFocused(findOpen);
            return true;
        }
        if (findOpen && inside(mx, my, ix, listY(py, g), iw, g.scaled(18f))) {
            if (editorFind.mouseClicked(mx, my, button, ix, listY(py, g), iw - g.scaled(82f), g.scaled(17f), g)) {
                findNext(false, true);
            } else if (mx >= ix + iw - g.scaled(42f)) findNext(mx < ix + iw - g.scaled(22f), false);
            return true;
        }
        editorFind.setFocused(false);
        if (inside(mx, my, codeX, codeY, codeW, codeH)) {
            float total = editorLines.size() * codeRow(g) + g.scaled(8f);
            if (mx >= codeX + codeW - g.scaled(7f) && total > codeH) {
                float thumb = Math.max(g.scaled(12f), codeH * codeH / total);
                float thumbY = codeY - editorScroll / (total - codeH) * (codeH - thumb);
                scrollbarDragOffset = my >= thumbY && my <= thumbY + thumb ? my - thumbY : thumb * 0.5f;
                draggingScrollbar = true;
                moveEditorScroll(my - scrollbarDragOffset, g);
                return true;
            }
            int row = rowAt(my, codeY, g);
            if (mx < codeX + gutterW(g)) {
                anchorLine = row;
                anchorCol = 0;
                cursorLine = Math.min(row + 1, editorLines.size() - 1);
                cursorCol = cursorLine == row ? lineAt(row).length() : 0;
                keepCursorVisible();
                return true;
            }
            if (shiftDown()) beginSel();
            else clearSel();
            cursorLine = row;
            cursorCol = colAt(lineAt(row), mx - textX(codeX, g) + editorScrollX, codeSize(g));
            editorSelecting = true;
            keepCursorVisible();
            return true;
        }
        return false;
    }

    private File dataDir() {
        return AxelotolPaths.root().toFile();
    }

    public void setBounds(float x, float y, float width, float height) {
        this.boundsX = x;
        this.boundsY = y;
        this.boundsW = width;
        this.boundsH = height;
    }

    private float panelW(float vw, GuiLayout g) {
        return boundsW > 0f ? boundsW : Math.min(g.scaled(680f), vw - g.scaled(18f));
    }

    private float panelH(float vh, GuiLayout g) {
        return boundsH > 0f ? boundsH : Math.min(g.scaled(382f), vh - g.scaled(46f));
    }

    private float panelX(float vw, GuiLayout g) {
        return boundsW > 0f ? boundsX : (vw - panelW(vw, g)) / 2f;
    }

    private static final String[] LANG_KEYS = {"lang.ru", "lang.ua", "lang.en", "lang.pl"};

    private float langTileGap(GuiLayout g) {
        return g.scaled(4f);
    }

    private float settingsW(float pw, GuiLayout g) {
        return listW(pw, g) - g.scaled(9f);
    }

    private int langCols(float pw, GuiLayout g) {
        return (settingsW(pw, g) - langTileGap(g) * 3f) / 4f >= g.scaled(78f) ? 4 : 2;
    }

    private float langTileW(float pw, GuiLayout g) {
        int cols = langCols(pw, g);
        return (settingsW(pw, g) - langTileGap(g) * (cols - 1)) / cols;
    }

    private float langTileH(GuiLayout g) {
        return g.scaled(24f);
    }

    private float langTileX(float px, float pw, int index, GuiLayout g) {
        return contentX(px, g) + (index % langCols(pw, g)) * (langTileW(pw, g) + langTileGap(g));
    }

    private float langTileY(float py, float pw, int index, GuiLayout g) {
        return langRowY(py, g) + (index / langCols(pw, g)) * (langTileH(g) + langTileGap(g));
    }

    private float langRowY(float py, GuiLayout g) {
        return listY(py, g) + scrollOf(Tab.SETTINGS) + g.scaled(19f);
    }

    private float groupPad(GuiLayout g) {
        return g.scaled(2f);
    }

    private float prefsY(float py, float pw, GuiLayout g) {
        return langTileY(py, pw, Language.values().length - 1, g) + langTileH(g) + g.scaled(22f);
    }

    private float prefRowY(float py, float pw, int index, GuiLayout g) {
        return prefsY(py, pw, g) + groupPad(g) + index * prefRowH(g);
    }

    private float prefRowH(GuiLayout g) {
        return g.scaled(23f);
    }

    private float prefsH(GuiLayout g) {
        return Pref.values().length * prefRowH(g) + groupPad(g) * 2f;
    }

    private float clientY(float py, float pw, GuiLayout g) {
        return prefsY(py, pw, g) + prefsH(g) + g.scaled(22f);
    }

    private float clientRowH(GuiLayout g) {
        return g.scaled(25f);
    }

    private float clientRowY(float py, float pw, int index, GuiLayout g) {
        return clientY(py, pw, g) + groupPad(g) + index * clientRowH(g);
    }

    private float clientH(GuiLayout g) {
        return clientRowH(g) * 2f + groupPad(g) * 2f;
    }

    private float controlH(GuiLayout g) {
        return g.scaled(15f);
    }

    private float guiKeyW(GuiLayout g) {
        String name = bindingGui ? Lang.t("bind.wait") : KeyHelper.getKeyName(BindConfig.getInstance().getBindKey());
        return Math.clamp(Ui.textWidth(name, g.metaSize) + g.scaled(16f), g.scaled(44f), g.scaled(104f));
    }

    private float prefixFieldW(GuiLayout g) {
        return g.scaled(66f);
    }

    private float resetY(float py, float pw, GuiLayout g) {
        return clientY(py, pw, g) + clientH(g) + g.scaled(22f);
    }

    private float resetButtonW(GuiLayout g) {
        return g.scaled(62f);
    }

    private void section(String title, float x, float y, float w, int baseA, GuiLayout g) {
        Ui.caps(title, x + g.scaled(1f), y - g.scaled(13f), g.scaled(10f), g.microSize, UiTheme.textGhost(baseA));
    }

    private void settingLabels(String key, float x, float y, float room, int baseA, GuiLayout g) {
        Ui.titleClipRow(Lang.t(key), x, y + g.scaled(2.5f), g.scaled(10f), room, g.settingValueSize,
                UiTheme.text(baseA));
        Ui.textClipRow(Lang.t(key + ".hint"), x, y + g.scaled(11.5f), g.scaled(9f), room, g.microSize,
                UiTheme.textFaint(baseA));
    }

    private void renderSettings(float px, float py, float pw, float ph, float mx, float my, int baseA, GuiLayout g) {
        float cx = contentX(px, g);
        float top = listY(py, g);
        float iw = settingsW(pw, g);
        float lh = listHeight(ph, g);
        Scissor.enable(cx, top, listW(pw, g), lh, 2.0f);

        float head = top + scrollOf(Tab.SETTINGS);
        Ui.titleRow(Lang.t("settings.language"), cx, head, g.scaled(11f), g.scaled(6.4f), UiTheme.text(baseA));
        Ui.textRow(Lang.t("settings.language.hint"), cx, head + g.scaled(9f), g.scaled(9f), g.metaSize,
                UiTheme.textFaint((int) (baseA * 0.8f)));

        float tileW = langTileW(pw, g);
        float tileH = langTileH(g);
        String current = ClientConfig.getInstance().getLanguage();
        Language[] all = Language.values();
        for (int i = 0; i < all.length; i++) {
            Language language = all[i];
            float bx = langTileX(px, pw, i, g);
            float by = langTileY(py, pw, i, g);
            boolean active = language.label().equalsIgnoreCase(current);
            boolean hov = inside(mx, my, bx, by, tileW, tileH);
            float lift = active ? 1f : (hov ? 0.45f : 0f);

            Ui.card(bx, by, tileW, tileH, g.radiusControl, baseA);
            Ui.row(bx, by, tileW, tileH, g.radiusControl, baseA, hov ? 1f : 0f, active ? 1f : 0f);

            float flagH = g.scaled(9.5f);
            float flagW = flagH * 1.5f;
            float flagX = bx + g.scaled(6f);
            LangFlag.draw(language, flagX, by + (tileH - flagH) * 0.5f, flagW, flagH,
                    g.scaled(1.4f), baseA);

            float textX = flagX + flagW + g.scaled(6f);
            float mark = g.iconSm;
            float textRight = bx + tileW - g.scaled(6f) - (active ? mark + g.scaled(3f) : 0f);
            Ui.textClipRow(Lang.t(LANG_KEYS[i]), textX, by, tileH, textRight - textX, g.metaSize,
                    UiTheme.mix(UiTheme.textDim(baseA), UiTheme.text(baseA), lift));

            if (active) {
                Icon.CHECK.drawInRow(bx + tileW - g.scaled(6f) - mark, by, tileH, mark,
                        UiTheme.iconOn(baseA));
            }
        }

        float prefsY = prefsY(py, pw, g);
        float prefH = prefRowH(g);
        float labelX = cx + g.scaled(7f);
        section(Lang.t("settings.performance"), cx, prefsY, iw, baseA, g);
        Ui.card(cx, prefsY, iw, prefsH(g), g.radiusControl, baseA);
        Pref[] prefs = Pref.values();
        for (int i = 0; i < prefs.length; i++) {
            float y = prefRowY(py, pw, i, g);
            if (inside(mx, my, cx, y, iw, prefH)) {
                Ui.hover(cx + groupPad(g), y, iw - groupPad(g) * 2f, prefH, g.radiusControl, baseA, 1f);
            }
            float box = Math.max(8f, g.scaled(8.5f));
            Ui.checkBox(labelX, y + (prefH - box) * 0.5f, box, prefToggle.get(prefs[i]).get(), baseA);
            float textX = labelX + box + g.scaled(5f);
            settingLabels(prefs[i].key, textX, y, cx + iw - g.scaled(7f) - textX, baseA, g);
        }

        float clientY = clientY(py, pw, g);
        float clientRowH = clientRowH(g);
        float ctrlH = controlH(g);
        section(Lang.t("settings.client"), cx, clientY, iw, baseA, g);
        Ui.card(cx, clientY, iw, clientH(g), g.radiusControl, baseA);

        float keyY = clientRowY(py, pw, 0, g);
        float keyW = guiKeyW(g);
        float keyX = cx + iw - keyW - g.scaled(7f);
        settingLabels("settings.key.gui", labelX, keyY, iw - keyW - g.scaled(18f), baseA, g);
        drawButton(bindingGui ? Lang.t("bind.wait") : KeyHelper.getKeyName(BindConfig.getInstance().getBindKey()),
                keyX, keyY + (clientRowH - ctrlH) * 0.5f, keyW, ctrlH,
                inside(mx, my, keyX, keyY + (clientRowH - ctrlH) * 0.5f, keyW, ctrlH), bindingGui, baseA, g);

        float prefixY = clientRowY(py, pw, 1, g);
        float fieldW = prefixFieldW(g);
        float fieldX = cx + iw - fieldW - g.scaled(7f);
        boolean editingPrefix = focusedInput == InputKind.PREFIX;
        settingLabels("settings.prefix", labelX, prefixY, iw - fieldW - g.scaled(18f), baseA, g);
        drawInput(fieldX, prefixY + (clientRowH - ctrlH) * 0.5f, fieldW, ctrlH,
                editingPrefix ? prefixInput : PrefixConfig.getInstance().getPrefix(),
                PrefixConfig.getInstance().getPrefix(), editingPrefix, mx, my, baseA, g);

        float resetY = resetY(py, pw, g);
        float resetH = prefRowH(g) + g.scaled(3f);
        section(Lang.t("settings.hud"), cx, resetY, iw, baseA, g);
        Ui.card(cx, resetY, iw, resetH, g.radiusControl, baseA);
        float buttonW = resetButtonW(g);
        settingLabels("settings.hud.reset", labelX, resetY + g.scaled(1.5f), iw - buttonW - g.scaled(18f), baseA, g);
        float bx = cx + iw - buttonW - g.scaled(7f);
        float by = resetY + (resetH - ctrlH) * 0.5f;
        drawButton(Lang.t(armed("reset_hud") ? "settings.hud.confirm" : "settings.hud.action"), bx, by, buttonW,
                ctrlH, inside(mx, my, bx, by, buttonW, ctrlH), armed("reset_hud"), baseA, g);

        Scissor.disable();
        measuredContent.put(Tab.SETTINGS, resetY + resetH - head + g.scaled(4f));
        renderScrollbar(listX(px, g), top, listW(pw, g), lh, baseA, g);
    }

    private boolean armed(String action) {
        return action.equals(pendingConfirmation) && System.currentTimeMillis() < confirmationUntil;
    }

    private boolean handleSettingsClick(float mx, float my, int button, float px, float py, float pw, float ph, GuiLayout g) {
        if (button != 0 || !inside(mx, my, listX(px, g), listY(py, g), listW(pw, g), listHeight(ph, g))) return false;
        boolean wasBinding = bindingGui;
        bindingGui = false;
        float tileW = langTileW(pw, g);
        float tileH = langTileH(g);
        Language[] all = Language.values();
        for (int i = 0; i < all.length; i++) {
            if (inside(mx, my, langTileX(px, pw, i, g), langTileY(py, pw, i, g), tileW, tileH)) {
                ClientConfig.getInstance().setLanguage(all[i].label());
                return true;
            }
        }
        float cx = contentX(px, g);
        float iw = settingsW(pw, g);
        Pref[] prefs = Pref.values();
        for (int i = 0; i < prefs.length; i++) {
            if (inside(mx, my, cx, prefRowY(py, pw, i, g), iw, prefRowH(g))) {
                prefs[i].flip(ClientConfig.getInstance());
                return true;
            }
        }
        float clientRowH = clientRowH(g);
        float ctrlH = controlH(g);
        float keyY = clientRowY(py, pw, 0, g);
        float keyW = guiKeyW(g);
        if (inside(mx, my, cx + iw - keyW - g.scaled(7f), keyY + (clientRowH - ctrlH) * 0.5f, keyW, ctrlH)) {
            focusedInput = InputKind.NONE;
            bindingGui = !wasBinding;
            return true;
        }
        float prefixY = clientRowY(py, pw, 1, g);
        float fieldW = prefixFieldW(g);
        if (inside(mx, my, cx + iw - fieldW - g.scaled(7f), prefixY + (clientRowH - ctrlH) * 0.5f, fieldW, ctrlH)) {
            focusedInput = InputKind.PREFIX;
            prefixInput = PrefixConfig.getInstance().getPrefix();
            inputSelectedAll = true;
            return true;
        }
        float buttonW = resetButtonW(g);
        float resetY = resetY(py, pw, g);
        float bx = cx + iw - buttonW - g.scaled(7f);
        float by = resetY + (prefRowH(g) + g.scaled(3f) - ctrlH) * 0.5f;
        if (inside(mx, my, bx, by, buttonW, ctrlH) && confirm("reset_hud", Lang.t("settings.hud.again"))) {
            resetHud();
            notice(Lang.t("settings.hud.done"), true);
            return true;
        }
        return false;
    }

    private void resetHud() {
        axelotol.modules.impl.render.Hud hud = axelotol.modules.impl.render.Hud.getInstance();
        if (hud != null) hud.resetOptions();
        for (axelotol.screens.hud.HudElement element : AxelotolClient.getInstance().getCore().getHudManager().getElements()) {
            element.resetLayout();
        }
        axelotol.util.config.impl.drag.DragConfig.getInstance().save();
        saveConfigSystem();
    }

    private float panelY(float vh, GuiLayout g) {
        return boundsH > 0f ? boundsY : g.scaled(36f);
    }

    private float contentX(float px, GuiLayout g) {
        return editorVisible() && editorWide ? px + g.scaled(2f) : px + g.railW + g.scaled(6f);
    }

    private float inputY(float py, GuiLayout g) {
        return py + Page.height(g) + g.scaled(1f);
    }

    private float listX(float px, GuiLayout g) {
        return contentX(px, g);
    }

    private boolean plainTab() {
        return activeTab != Tab.CLOUD && activeTab != Tab.SETTINGS && activeTab != Tab.CHAT;
    }

    private float listY(float py, GuiLayout g) {
        return py + Page.height(g) + g.scaled(plainTab() ? 27f : 1f);
    }

    private float listW(float pw, GuiLayout g) {
        return editorVisible() && editorWide ? pw - g.scaled(6f) : pw - g.railW - g.scaled(10f);
    }

    private float listHeight(float ph, GuiLayout g) {
        return Math.max(0f, ph - Page.height(g) - g.scaled(plainTab() ? 29f : 3f));
    }

    private float rowH(GuiLayout g) {
        return g.scaled(24f);
    }

    private float rowGap(GuiLayout g) {
        return g.scaled(3f);
    }

    private float scrollOf(Tab tab) {
        Float value = scroll.get(tab);
        return value == null ? 0f : value;
    }

}
