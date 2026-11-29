package axelotol.screens.clickgui.impl.v2;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import axelotol.modules.impl.render.Crosshair;
import axelotol.screens.clickgui.ClickGui;
import axelotol.util.config.storage.AxelotolPaths;
import axelotol.util.render.Render2D;
import axelotol.util.render.icon.Icon;
import axelotol.util.render.studio.AnimatedTexture;
import axelotol.util.render.studio.CustomCrosshairStore;
import axelotol.util.render.studio.PixelCanvas;
import axelotol.util.render.studio.StudioIcons;
import axelotol.util.render.studio.TextureStudioManager;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import org.lwjgl.glfw.GLFW;

import java.awt.Color;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;

public final class TextureStudioPage {
    private enum Mode {
        CROSSHAIR("Прицел"),
        TEXTURES("Текстуры");

        final String label;

        Mode(String label) {
            this.label = label;
        }
    }

    private enum Tool {
        BRUSH("Кисть", "B"),
        ERASER("Ластик", "E"),
        FILL("Заливка", "G"),
        LINE("Линия", "L"),
        PICKER("Пипетка", "I"),
        PAN("Рука", "H");

        final String label;
        final String key;

        Tool(String label, String key) {
            this.label = label;
            this.key = key;
        }
    }

    private enum Backdrop {
        NEUTRAL("Серый"),
        LIGHT("Светл."),
        DARK("Тёмн."),
        CHECKER("Шахм.");

        final String label;

        Backdrop(String label) {
            this.label = label;
        }

        Backdrop next() {
            Backdrop[] all = values();
            return all[(ordinal() + 1) % all.length];
        }
    }

    private enum DragKind {
        NONE, PAINT, ERASE, LINE, PAN, SV, HUE, ALPHA
    }

    private static final int[] CROSSHAIR_SIZES = {15, 21, 31};
    private static final int[] FRAMETIMES = {1, 2, 3, 4, 6, 8, 12, 16, 20};
    private static final int[] SWATCHES = {
            0xFFFFFFFF, 0xFFD4D4DC, 0xFF8E8E9A, 0xFF20222A,
            0xFFF87171, 0xFFFB923C, 0xFFFACC15, 0xFF4ADE80,
            0xFF2DD4BF, 0xFF38BDF8, 0xFF60A5FA, 0xFFA78BFA,
            0xFFF472B6, 0xFFDC2626, 0xFF16A34A, 0x00000000
    };
    private static final int[] HUE_STOPS = {
            0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000
    };

    private final BiConsumer<String, Boolean> notifier;
    private final SearchField search = new SearchField();

    private Mode mode = Mode.CROSSHAIR;
    private Tool tool = Tool.BRUSH;
    private Backdrop backdrop = Backdrop.NEUTRAL;
    private boolean showGrid = true;
    private int brushSize = 1;
    private PixelCanvas.Symmetry crosshairSym = PixelCanvas.Symmetry.XY;
    private PixelCanvas.Symmetry textureSym = PixelCanvas.Symmetry.NONE;
    private int activePreset = 0;

    private float hue = 0.52f;
    private float sat = 0f;
    private float val = 1f;
    private float alphaVal = 1f;
    private final int[] recentColors = new int[8];
    private int recentCount = 0;

    private TextureStudioManager.Category texCategory = TextureStudioManager.Category.ITEMS;
    private List<TextureStudioManager.Entry> cachedList = List.of();
    private String lastQuery = "\0";
    private TextureStudioManager.Category lastCategory;
    private boolean catalogDirty = true;
    private float listScroll = 0f;
    private float targetListScroll = 0f;
    private float listMaxScroll = 0f;

    private Identifier selectedTexId;
    private String selectedTexName = "";
    private AnimatedTexture animTexture;
    private boolean animPlaying = false;
    private boolean onionSkin = false;
    private boolean stripView = false;
    private boolean applyAllFrames = false;
    private int lastAnimPreviewIdx = -1;
    private int lastOnionIdx = -1;
    private boolean previewDirty = true;
    private boolean stripDirty = true;

    private float texZoom = 1f;
    private float texPanX = 0f;
    private float texPanY = 0f;
    private float panStartX = 0f, panStartY = 0f;
    private float panBaseX = 0f, panBaseY = 0f;

    private DragKind dragKind = DragKind.NONE;
    private int lastPx = -1, lastPy = -1;
    private int lineStartX = -1, lineStartY = -1;
    private int lineEndX = -1, lineEndY = -1;
    private int hoverGx = -1, hoverGy = -1;

    private float headX, headY, headW, headH;
    private float px, py, pw, ph;
    private float dockX, dockY, dockW, dockH;
    private float scopeX, scopeY, scopeW, scopeH;
    private boolean dockExternal;
    private boolean dockDrawn;

    private float viewX, viewY, viewW, viewH;
    private float stageBoxX, stageBoxY, stageBoxW, stageBoxH;
    private float canvasX, canvasY, canvasW, canvasH;
    private float animBarX, animBarY, animBarW, animBarH;
    private float svX, svY, svW, svH;
    private float hueX, hueY, hueW, hueH;
    private float alpX, alpY, alpW, alpH;
    private float hexX, hexY, hexW, hexH;
    private float recX, recY, recW, recH;
    private float swX, swY, swW, swRowH;
    private float searchX, searchY, searchW, searchH;
    private float listX, listY, listW, listH;
    private GuiLayout lastG;

    public TextureStudioPage(BiConsumer<String, Boolean> notifier) {
        this.notifier = notifier;
        CustomCrosshairStore.ensureLoaded();
    }

    public static boolean canFloatDock(float vw, GuiLayout g) {
        return vw >= 580f;
    }

    public static float floatingDockWidth(float vw, GuiLayout g) {
        return vw >= 760f ? g.scaled(168f) : g.scaled(148f);
    }

    public void update(float dt) {
        search.update(dt);
        listScroll += (targetListScroll - listScroll) * Math.min(1f, dt * 14f);
        listScroll = Math.clamp(listScroll, -listMaxScroll, 0f);
    }

    public boolean editing() {
        return mode == Mode.TEXTURES && search.isFocused();
    }

    public void blur() {
        search.setFocused(false);
    }

    public boolean inDock(float mx, float my) {
        return dockExternal && dockDrawn && inside(mx, my, dockX, dockY, dockW, dockH);
    }

    public void release() {
        if (dragKind == DragKind.LINE && lineStartX >= 0 && lineEndX >= 0) {
            PixelCanvas c = activeCanvas();
            if (c != null) {
                int col = currentColor();
                c.pushUndo();
                c.drawBrushLine(lineStartX, lineStartY, lineEndX, lineEndY, brushSize, col, activeSymmetry());
                recordRecentColor(col);
                syncActiveCanvas(true);
            }
        } else if (dragKind == DragKind.PAINT || dragKind == DragKind.ERASE) {
            if (mode == Mode.CROSSHAIR) CustomCrosshairStore.save();
        }
        dragKind = DragKind.NONE;
        lastPx = lastPy = -1;
        lineStartX = lineStartY = lineEndX = lineEndY = -1;
        search.release();
    }

    public void renderHeader(float x, float y, float w, float h, float mx, float my, int baseA, GuiLayout g) {
        this.headX = x;
        this.headY = y;
        this.headW = w;
        this.headH = h;
        this.lastG = g;

        float btnH = g.scaled(16.5f);
        float btnY = y + (h - btnH) * 0.5f;
        float gap = g.scaled(4f);
        float rightEdge = x + w;

        float actionLeft;
        if (mode == Mode.CROSSHAIR) {
            Crosshair mod = Crosshair.getInstance();
            boolean active = mod != null && mod.isState() && mod.isCustom();
            String label = active ? "Активен" : "В Crosshair";
            float applyW = Math.max(g.scaled(64f), Ui.titleWidth(label, g.scaled(5.3f)) + g.scaled(14f));
            float applyX = rightEdge - applyW;
            drawPrimaryBtn(label, applyX, btnY, applyW, btnH, active, mx, my, baseA, g,
                    "Включить модуль Crosshair в режиме «Кастомный»");
            actionLeft = applyX;
        } else {
            int count = TextureStudioManager.overrideCount();
            float folderW = btnH;
            float folderX = rightEdge - folderW;
            String label = count > 0 ? "Применить · " + count : "Применить";
            float applyW = Math.max(g.scaled(68f), Ui.titleWidth(label, g.scaled(5.3f)) + g.scaled(16f));
            float applyX = folderX - applyW - g.scaled(3f);
            drawPrimaryBtn(label, applyX, btnY, applyW, btnH, false, mx, my, baseA, g,
                    "Сохранить изменения и перезагрузить текстуры игры");
            drawIconBtn(Icon.FOLDER, folderX, btnY, folderW, false, false, mx, my, baseA, g,
                    "Открыть папку Axelotol/textures/pack/");
            actionLeft = applyX;
        }

        float segPad = g.scaled(1.8f);
        float tab1W = g.scaled(46f);
        float tab2W = g.scaled(56f);
        float segW = tab1W + tab2W + segPad * 3f;
        float segX = actionLeft - segW - gap;
        Ui.inset(segX, btnY, segW, btnH, g.radiusControl, (int) (baseA * 0.85f));
        Ui.hairline(segX, btnY, segW, btnH, g.radiusControl, UiTheme.lineSoft(baseA));
        drawSegmentedTab(Mode.CROSSHAIR.label, segX + segPad, btnY + segPad, tab1W, btnH - segPad * 2f,
                mode == Mode.CROSSHAIR, mx, my, baseA, g);
        drawSegmentedTab(Mode.TEXTURES.label, segX + segPad * 2f + tab1W, btnY + segPad, tab2W, btnH - segPad * 2f,
                mode == Mode.TEXTURES, mx, my, baseA, g);

        float titleReserve = (x + w - segX) + g.scaled(6f);
        String subtitle = mode == Mode.CROSSHAIR ? "Редактор прицела" : "Редактор текстур и анимаций";
        Page.head(x, y, w, titleReserve, "Текстуры", subtitle, baseA, g);
    }

    public void render(float x, float y, float w, float h, float mx, float my, int baseA, GuiLayout g, boolean externalDock) {
        this.px = x;
        this.py = y;
        this.pw = w;
        this.ph = h;
        this.lastG = g;
        this.dockExternal = externalDock;
        this.hoverGx = -1;
        this.hoverGy = -1;
        CustomCrosshairStore.ensureUploaded();
        tickAnimationPreviews();

        if (externalDock) {
            if (mode == Mode.CROSSHAIR) {
                renderCrosshairStage(x, y, w, h, mx, my, baseA, g);
            } else {
                renderTexturesStage(x, y, w, h, mx, my, baseA, g);
            }
        } else {
            this.dockDrawn = false;
            float gap = g.scaled(6f);
            float inDockW = Math.max(g.scaled(126f), Math.min(g.scaled(154f), w * 0.34f));
            float stageW = Math.max(g.scaled(120f), w - inDockW - gap);
            if (mode == Mode.CROSSHAIR) {
                renderCrosshairStage(x, y, stageW, h, mx, my, baseA, g);
            } else {
                renderTexturesStage(x, y, stageW, h, mx, my, baseA, g);
            }
            float ix = x + stageW + gap;
            this.dockX = ix;
            this.dockY = y;
            this.dockW = inDockW;
            this.dockH = h;
            this.scopeW = 0f;
            this.scopeH = 0f;
            Ui.card(ix, y, inDockW, h, g.radiusControl, baseA);
            renderDockContent(ix + g.scaled(5f), y + g.scaled(5f), inDockW - g.scaled(10f), h - g.scaled(10f),
                    mx, my, baseA, g, false);
        }
    }

    public void renderFloatingDock(float x, float y, float w, float h, float mx, float my, int baseA, GuiLayout g) {
        if (baseA <= 2) {
            dockDrawn = false;
            return;
        }
        this.dockX = x;
        this.dockY = y;
        this.dockW = w;
        this.dockH = h;
        this.dockExternal = true;
        this.dockDrawn = true;
        this.lastG = g;
        CustomCrosshairStore.ensureUploaded();

        Ui.softShadow(x, y, w, h, g.radiusWindow, baseA, 5f);
        Ui.glass(x, y, w, h, g.radiusWindow, baseA);

        float pad = g.scaled(7f);
        float hdrH = g.headerH;
        float iconSize = g.scaled(9.5f);
        Icon.PALETTE.drawInRow(x + pad, y, hdrH, iconSize, UiTheme.iconOn(baseA));
        Ui.boldRow("Инструменты", x + pad + iconSize + g.scaled(4.5f), y, hdrH, g.scaled(7.2f), UiTheme.text(baseA));

        boolean multiFrame = mode == Mode.TEXTURES && animTexture != null && animTexture.frameCount() > 1;
        if (multiFrame) {
            String scLabel = applyAllFrames ? "Все" : "1 кадр";
            scopeW = Math.max(g.scaled(32f), Ui.titleWidth(scLabel, g.scaled(4.8f)) + g.scaled(10f));
            scopeH = g.scaled(13.5f);
            scopeX = x + w - pad - scopeW;
            scopeY = y + (hdrH - scopeH) * 0.5f;
            drawSoftBtn(scLabel, scopeX, scopeY, scopeW, scopeH, applyAllFrames, mx, my, baseA, g,
                    applyAllFrames
                            ? "Действия (Тон, Обв., Отраз., 90°, стрелки) применяются ко ВСЕМ кадрам"
                            : "Действия применяются к текущему кадру (нажми для всех кадров)");
        } else {
            scopeW = 0f;
            scopeH = 0f;
            String meta = hoverGx >= 0 ? hoverGx + ", " + hoverGy : tool.key + " · " + brushSize + "px";
            Ui.textRightRow(meta, x + w - pad, y, hdrH, g.scaled(5.2f), UiTheme.textFaint(baseA));
        }

        Ui.divider(x + pad, y + hdrH, w - pad * 2f, baseA);

        float bodyY = y + hdrH + g.scaled(5f);
        float bodyH = Math.max(g.scaled(80f), h - hdrH - g.scaled(11f));
        renderDockContent(x + pad, bodyY, w - pad * 2f, bodyH, mx, my, baseA, g, true);
        Render2D.flushBatches();
    }

    private void tickAnimationPreviews() {
        if (mode != Mode.TEXTURES || animTexture == null) return;
        int count = animTexture.frameCount();
        long now = System.currentTimeMillis();
        if (count > 1) {
            int playIdx = animTexture.playbackFrameIndex(now);
            if (playIdx != lastAnimPreviewIdx || previewDirty) {
                lastAnimPreviewIdx = playIdx;
                TextureStudioManager.uploadAnimPreview(animTexture.frame(playIdx));
            }
            if (animPlaying && !stripView && animTexture.activeIndex() != playIdx) {
                animTexture.setActiveIndex(playIdx);
                TextureStudioManager.uploadPreview(animTexture.active());
                lastOnionIdx = -1;
            }
            if (onionSkin && !animPlaying && !stripView) {
                int prevIdx = Math.floorMod(animTexture.activeIndex() - 1, count);
                if (prevIdx != lastOnionIdx || previewDirty) {
                    lastOnionIdx = prevIdx;
                    TextureStudioManager.uploadOnion(animTexture.frame(prevIdx));
                }
            }
            if (stripView && stripDirty) {
                stripDirty = false;
                TextureStudioManager.uploadStrip(animTexture);
            }
        } else if (previewDirty) {
            TextureStudioManager.uploadAnimPreview(animTexture.active());
            lastAnimPreviewIdx = 0;
        }
        if (previewDirty) {
            previewDirty = false;
            TextureStudioManager.uploadPreview(animTexture.active());
        }
    }

    private void renderCrosshairStage(float x, float y, float w, float h, float mx, float my, int baseA, GuiLayout g) {
        PixelCanvas c = CustomCrosshairStore.canvas();
        float barH = g.scaled(16.5f);
        float footH = g.scaled(16.5f);
        float gap = g.scaled(4.5f);
        animBarW = 0f;
        animBarH = 0f;

        renderCrosshairToolbar(x, y, w, barH, c, mx, my, baseA, g);

        float stageY = y + barH + gap;
        float stageH = Math.max(g.scaled(60f), h - barH - footH - gap * 2f);
        stageBoxX = x;
        stageBoxY = stageY;
        stageBoxW = w;
        stageBoxH = stageH;
        Ui.card(x, stageY, w, stageH, g.radiusControl, baseA);

        float pad = g.scaled(8f);
        float side = Math.max(g.scaled(40f), Math.min(w - pad * 2f, stageH - pad * 2f));
        viewX = x + (w - side) * 0.5f;
        viewY = stageY + (stageH - side) * 0.5f;
        viewW = side;
        viewH = side;
        canvasX = viewX;
        canvasY = viewY;
        canvasW = viewW;
        canvasH = viewH;
        renderCanvas(c, CustomCrosshairStore.TEXTURE_ID, false, true, mx, my, baseA, g);

        renderCrosshairPresetFooter(x, stageY + stageH + gap, w, footH, mx, my, baseA, g);
    }

    private void renderCrosshairToolbar(float x, float y, float w, float h, PixelCanvas c,
                                        float mx, float my, int baseA, GuiLayout g) {
        float gap = g.scaled(2.5f);
        float iconBtn = h;
        float bgW = g.scaled(40f);
        float rightTotal = iconBtn * 3f + bgW + gap * 3f;

        String title = "Прицел";
        float titleW = Ui.titleWidth(title, g.scaled(5.8f));
        Ui.titleRow(title, x + g.scaled(2f), y, h, g.scaled(5.8f), UiTheme.text(baseA));

        float segX = x + titleW + g.scaled(9f);
        float segW = g.scaled(74f);
        if (segX + segW < x + w - rightTotal - g.scaled(6f)) {
            float sPad = g.scaled(1.5f);
            float cellW = (segW - sPad * 2f) / CROSSHAIR_SIZES.length;
            Ui.inset(segX, y, segW, h, g.radiusChip, (int) (baseA * 0.85f));
            Ui.hairline(segX, y, segW, h, g.radiusChip, UiTheme.lineSoft(baseA));
            for (int i = 0; i < CROSSHAIR_SIZES.length; i++) {
                int sz = CROSSHAIR_SIZES[i];
                float bx = segX + sPad + i * cellW;
                boolean active = c.width() == sz;
                boolean hov = inside(mx, my, bx, y + sPad, cellW, h - sPad * 2f);
                if (active) {
                    Ui.selection(bx, y + sPad, cellW, h - sPad * 2f, g.radiusChip, baseA);
                } else if (hov) {
                    Ui.hover(bx, y + sPad, cellW, h - sPad * 2f, g.radiusChip, baseA, 0.85f);
                }
                int tc = active ? UiTheme.text(baseA)
                        : UiTheme.mix(UiTheme.textFaint(baseA), UiTheme.text(baseA), hov ? 0.9f : 0.25f);
                Ui.titleCenteredRow(sz + "px", bx, y + sPad, cellW, h - sPad * 2f, g.scaled(5f), tc);
                if (hov) ClickGui.INSTANCE.setTooltip("Размер холста прицела: " + sz + "x" + sz);
            }
        }

        renderCanvasActionsRight(x + w - rightTotal, y, iconBtn, bgW, gap, c, mx, my, baseA, g);
    }

    private void renderCrosshairPresetFooter(float x, float y, float w, float h,
                                             float mx, float my, int baseA, GuiLayout g) {
        String[] presets = CustomCrosshairStore.PRESET_NAMES;
        float gap = g.scaled(2.5f);
        float cellW = (w - gap * (presets.length - 1)) / presets.length;
        for (int i = 0; i < presets.length; i++) {
            float bx = x + i * (cellW + gap);
            drawSoftBtn(presets[i], bx, y, cellW, h, activePreset == i, mx, my, baseA, g,
                    "Загрузить шаблон «" + presets[i] + "»");
        }
    }

    private void renderTexturesStage(float x, float y, float w, float h, float mx, float my, int baseA, GuiLayout g) {
        refreshCatalogIfNeeded();
        float gap = g.scaled(6.5f);
        float leftW = Math.max(g.scaled(124f), Math.min(g.scaled(182f), w * (dockExternal ? 0.37f : 0.41f)));
        float midX = x + leftW + gap;
        float midW = Math.max(g.scaled(120f), w - leftW - gap);

        searchX = x;
        searchY = y;
        searchW = leftW;
        searchH = g.scaled(16.5f);
        search.render(searchX, searchY, searchW, searchH, mx, my, baseA, "Поиск текстуры...", g);

        float catY = y + searchH + g.scaled(4f);
        float catH = renderCategoryChips(x, catY, leftW, mx, my, baseA, g);

        listX = x;
        listY = catY + catH + g.scaled(4f);
        listW = leftW;
        listH = Math.max(g.scaled(40f), y + h - listY);
        renderTextureList(mx, my, baseA, g);

        if (selectedTexId == null && !cachedList.isEmpty()) {
            selectTexture(cachedList.get(0).id(), cachedList.get(0).shortName(), false);
        }

        if (selectedTexId == null || animTexture == null || animTexture.active() == null) {
            Ui.card(midX, y, midW, h, g.radiusControl, baseA);
            Ui.textCentered("Выбери текстуру слева", midX + midW * 0.5f, y + h * 0.5f, g.metaSize, UiTheme.textFaint(baseA));
            return;
        }

        boolean hasAnimBar = animTexture.frameCount() > 1;
        float barH = g.scaled(16.5f);
        float footH = g.scaled(16.5f);
        float tlH = hasAnimBar ? g.scaled(16f) : 0f;
        float vGap = g.scaled(4f);
        renderTextureToolbar(midX, y, midW, barH, animTexture, selectedTexName, mx, my, baseA, g);

        float stageY = y + barH + vGap;
        float reservedBottom = footH + vGap + (hasAnimBar ? tlH + vGap : 0f);
        float stageH = Math.max(g.scaled(52f), h - barH - vGap - reservedBottom);
        stageBoxX = midX;
        stageBoxY = stageY;
        stageBoxW = midW;
        stageBoxH = stageH;
        Ui.card(midX, stageY, midW, stageH, g.radiusControl, baseA);

        float pad = g.scaled(6.5f);
        float availW = Math.max(g.scaled(24f), midW - pad * 2f);
        float availH = Math.max(g.scaled(24f), stageH - pad * 2f);
        viewX = midX + pad;
        viewY = stageY + pad;
        viewW = availW;
        viewH = availH;

        boolean drawStrip = stripView && animTexture.frameCount() > 1;
        int imgW = animTexture.frameWidth();
        int imgH = drawStrip ? animTexture.stripHeight() : animTexture.frameHeight();
        float aspect = (float) imgW / Math.max(1f, (float) imgH);
        float baseW = availW;
        float baseH = baseW / aspect;
        if (baseH > availH) {
            baseH = availH;
            baseW = baseH * aspect;
        }
        canvasW = baseW * texZoom;
        canvasH = baseH * texZoom;
        float maxPanX = Math.max(availW * 0.45f, (canvasW - availW) * 0.5f + availW * 0.35f);
        float maxPanY = Math.max(availH * 0.45f, (canvasH - availH) * 0.5f + availH * 0.35f);
        texPanX = Math.clamp(texPanX, -maxPanX, maxPanX);
        texPanY = Math.clamp(texPanY, -maxPanY, maxPanY);
        canvasX = midX + (midW - canvasW) * 0.5f + texPanX;
        canvasY = stageY + (stageH - canvasH) * 0.5f + texPanY;

        Ui.clipStart(viewX, viewY, viewW, viewH);
        if (drawStrip) {
            renderStripCanvas(animTexture, mx, my, baseA, g);
        } else {
            boolean showOnion = onionSkin && animTexture.frameCount() > 1 && !animPlaying;
            renderCanvas(animTexture.active(), TextureStudioManager.PREVIEW_ID, showOnion, false, mx, my, baseA, g);
        }
        Ui.clipEnd();

        boolean shifted = texZoom > 1.02f || Math.abs(texPanX) > 2f || Math.abs(texPanY) > 2f;
        if (shifted) {
            String zTxt = texZoom > 1.02f ? String.format(Locale.ROOT, "%.1fx · Центр", texZoom) : "Центр";
            float zw = Ui.textWidth(zTxt, g.scaled(5f)) + g.scaled(10f);
            float zh = g.scaled(12.5f);
            float zx = midX + midW - zw - g.scaled(6.5f);
            float zy = stageY + stageH - zh - g.scaled(6.5f);
            boolean zHov = inside(mx, my, zx, zy, zw, zh);
            Ui.fill(zx, zy, zw, zh, g.radiusChip, zHov ? UiTheme.raisedHi(baseA) : UiTheme.inset((int) (baseA * 0.92f)));
            Ui.hairline(zx, zy, zw, zh, g.radiusChip, UiTheme.line(baseA));
            Ui.textCenteredRow(zTxt, zx, zy, zw, zh, g.scaled(5f), UiTheme.text(baseA));
            if (zHov) ClickGui.INSTANCE.setTooltip("Вернуть масштаб 1.0x и центр (R)");
        }

        float nextY = stageY + stageH + vGap;
        if (hasAnimBar) {
            animBarX = midX;
            animBarY = nextY;
            animBarW = midW;
            animBarH = tlH;
            renderAnimationBar(animBarX, animBarY, animBarW, animBarH, mx, my, baseA, g);
            nextY += tlH + vGap;
        } else {
            animBarW = 0f;
            animBarH = 0f;
        }

        renderTextureFooter(midX, nextY, midW, footH, mx, my, baseA, g);
    }

    private void renderAnimationBar(float x, float y, float w, float h, float mx, float my, int baseA, GuiLayout g) {
        Ui.inset(x, y, w, h, g.radiusChip, (int) (baseA * 0.65f));
        Ui.hairline(x, y, w, h, g.radiusChip, UiTheme.lineSoft(baseA));
        float pad = g.scaled(1.6f);
        float bh = h - pad * 2f;
        float by = y + pad;
        float gap = g.scaled(2f);

        float cx = x + pad;
        drawIconBtn(animPlaying ? Icon.MEDIA_PAUSE : Icon.MEDIA_PLAY, cx, by, bh, animPlaying, false, mx, my, baseA, g,
                animPlaying ? "Пауза анимации" : "Воспроизвести анимацию на холсте");
        cx += bh + gap;

        drawIconBtn(Icon.BACK, cx, by, bh, false, false, mx, my, baseA, g,
                "Предыдущий кадр ( , ) · Shift — сдвинуть кадр влево");
        cx += bh + gap;

        String counter = (animTexture.activeIndex() + 1) + "/" + animTexture.frameCount();
        float cntW = Math.max(g.scaled(24f), Ui.titleWidth(counter, g.scaled(5f)) + g.scaled(6f));
        Ui.titleCenteredRow(counter, cx, by, cntW, bh, g.scaled(5f), UiTheme.text(baseA));
        cx += cntW + gap;

        drawIconBtn(Icon.CHEVRON_RIGHT, cx, by, bh, false, false, mx, my, baseA, g,
                "Следующий кадр ( . ) · Shift — сдвинуть кадр вправо");
        cx += bh + gap;

        drawSoftBtn("+", cx, by, bh, bh, false, mx, my, baseA, g,
                "Дублировать кадр (ПКМ — добавить пустой кадр)");
        cx += bh + gap;

        drawSoftBtn("-", cx, by, bh, bh, false, mx, my, baseA, g,
                "Удалить текущий кадр");

        float rx = x + w - pad;
        rx -= bh;
        drawStudioIconBtn(StudioIcons.STRIP, rx, by, bh, bh, g.scaled(8.2f), stripView, mx, my, baseA, g,
                stripView ? "Вернуться к редактированию одного кадра" : "Показать всю ленту кадров целиком");
        rx -= gap;

        float interpW = g.scaled(31f);
        rx -= interpW;
        drawSoftBtn("Плавн.", rx, by, interpW, bh, animTexture.interpolate(), mx, my, baseA, g,
                "Плавная интерполяция между кадрами (interpolate в .mcmeta)");
        rx -= gap;

        String speedTxt = animTexture.frametime() + "t";
        float speedW = Math.max(g.scaled(19f), Ui.titleWidth(speedTxt, g.scaled(4.9f)) + g.scaled(7f));
        rx -= speedW;
        drawSoftBtn(speedTxt, rx, by, speedW, bh, false, mx, my, baseA, g,
                "Длительность кадра в тиках (ЛКМ + / ПКМ - · 20t = 1 сек)");
        rx -= gap;

        rx -= bh;
        if (rx > cx + bh + g.scaled(4f)) {
            drawStudioIconBtn(StudioIcons.ONION, rx, by, bh, bh, g.scaled(8.2f), onionSkin, mx, my, baseA, g,
                    "Шлейф: просвечивать предыдущий кадр (Onion Skin)");
        }
    }

    private void renderTextureToolbar(float x, float y, float w, float h, AnimatedTexture tex, String title,
                                      float mx, float my, int baseA, GuiLayout g) {
        float gap = g.scaled(2.5f);
        float iconBtn = h;
        float bgW = g.scaled(40f);
        float rightTotal = iconBtn * 3f + bgW + gap * 3f;

        float titleW = Math.max(g.scaled(20f), w - rightTotal - g.scaled(6f));
        String fullTitle = title + " · " + tex.frameWidth() + "x" + tex.frameHeight()
                + (tex.frameCount() > 1 ? " · " + tex.frameCount() + "к" : "");
        Ui.titleClipRow(fullTitle, x + g.scaled(2f), y, h, titleW - (tex.dirty() ? g.scaled(8f) : 0f),
                g.scaled(5.8f), UiTheme.text(baseA));
        if (tex.dirty()) {
            float dotX = Math.min(x + titleW - g.scaled(3f), x + g.scaled(6f) + Ui.titleWidth(fullTitle, g.scaled(5.8f)));
            Ui.dot(dotX, y + h * 0.5f, g.scaled(3.2f), UiTheme.warn(baseA));
        }

        renderCanvasActionsRight(x + w - rightTotal, y, iconBtn, bgW, gap, tex.active(), mx, my, baseA, g);
    }

    private void renderCanvasActionsRight(float bx, float y, float iconBtn, float bgW, float gap,
                                          PixelCanvas c, float mx, float my, int baseA, GuiLayout g) {
        drawIconBtn(Icon.BACK, bx, y, iconBtn, false, c == null || !c.canUndo(), mx, my, baseA, g, "Отменить (Ctrl+Z)");
        bx += iconBtn + gap;
        drawIconBtn(Icon.CHEVRON_RIGHT, bx, y, iconBtn, false, c == null || !c.canRedo(), mx, my, baseA, g, "Повторить (Ctrl+Y)");
        bx += iconBtn + gap;
        drawIconBtn(Icon.GRID, bx, y, iconBtn, showGrid, false, mx, my, baseA, g, showGrid ? "Скрыть сетку" : "Показать сетку");
        bx += iconBtn + gap;
        drawSoftBtn(backdrop.label, bx, y, bgW, iconBtn, false, mx, my, baseA, g, "Фон холста: Серый / Светл. / Тёмн. / Шахм.");
    }

    private void renderTextureFooter(float x, float y, float w, float h, float mx, float my, int baseA, GuiLayout g) {
        float gap = g.scaled(3.5f);
        float origW = g.scaled(48f);
        float delW = g.scaled(48f);
        float saveW = g.scaled(62f);
        drawSoftBtn("Оригинал", x, y, origW, h, false, mx, my, baseA, g, "Загрузить исходную текстуру игры на холст");
        boolean mod = TextureStudioManager.isModified(selectedTexId);
        drawSoftBtn("Сбросить", x + origW + gap, y, delW, h, false, mx, my, mod ? baseA : (int) (baseA * 0.45f), g,
                "Удалить вашу замену и .mcmeta для этой текстуры");

        if (animTexture != null && animTexture.frameCount() == 1) {
            float addX = x + origW + delW + gap * 2f;
            float addW = g.scaled(46f);
            if (addX + addW < x + w - saveW - gap) {
                drawSoftBtn("+ Кадр", addX, y, addW, h, false, mx, my, baseA, g,
                        "Добавить 2-й кадр и сделать текстуру анимированной (.png.mcmeta)");
            }
        }

        boolean dirty = animTexture != null && animTexture.dirty();
        drawSoftBtn(dirty ? "Сохранить*" : "Сохранить", x + w - saveW, y, saveW, h, dirty, mx, my, baseA, g,
                "Сохранить PNG и .png.mcmeta (Ctrl+S)");
    }

    private void renderDockContent(float x, float y, float w, float h, float mx, float my,
                                   int baseA, GuiLayout g, boolean fullHeight) {
        boolean isTex = mode == Mode.TEXTURES;
        Identifier previewTex = !isTex
                ? CustomCrosshairStore.TEXTURE_ID
                : (animTexture != null && animTexture.frameCount() > 1
                ? TextureStudioManager.ANIM_PREVIEW_ID
                : TextureStudioManager.PREVIEW_ID);

        float cy = y;
        float prevH = fullHeight ? g.scaled(36f) : g.scaled(28f);
        renderPreviewStrip(x, cy, w, prevH, previewTex, baseA, g);
        cy += prevH + g.scaled(5.5f);

        float tGap = g.scaled(2.5f);
        float toolH = fullHeight ? g.scaled(20f) : g.scaled(17f);
        float toolIcon = fullHeight ? g.scaled(10.5f) : g.scaled(9f);
        float w6 = (w - tGap * 5f) / 6f;
        drawStudioIconBtn(StudioIcons.BRUSH, x, cy, w6, toolH, toolIcon, tool == Tool.BRUSH, mx, my, baseA, g, "Кисть (B)");
        drawStudioIconBtn(StudioIcons.ERASER, x + (w6 + tGap), cy, w6, toolH, toolIcon, tool == Tool.ERASER, mx, my, baseA, g, "Ластик (E / ПКМ)");
        drawStudioIconBtn(StudioIcons.FILL, x + (w6 + tGap) * 2f, cy, w6, toolH, toolIcon, tool == Tool.FILL, mx, my, baseA, g, "Заливка (G)");
        drawStudioIconBtn(StudioIcons.LINE, x + (w6 + tGap) * 3f, cy, w6, toolH, toolIcon, tool == Tool.LINE, mx, my, baseA, g, "Линия (L)");
        drawStudioIconBtn(StudioIcons.PICKER, x + (w6 + tGap) * 4f, cy, w6, toolH, toolIcon, tool == Tool.PICKER, mx, my, baseA, g, "Пипетка (I)");
        if (isTex) {
            drawStudioIconBtn(StudioIcons.PAN, x + (w6 + tGap) * 5f, cy, w6, toolH, toolIcon, tool == Tool.PAN, mx, my, baseA, g,
                    "Перемещать холст (H / Space+ЛКМ / СКМ)");
        } else {
            drawStudioIconBtn(StudioIcons.CLEAR, x + (w6 + tGap) * 5f, cy, w6, toolH, toolIcon, false, mx, my, baseA, g,
                    "Очистить холст прицела");
        }
        cy += toolH + g.scaled(5.5f);

        float ctrlH = fullHeight ? g.scaled(14.5f) : g.scaled(13.5f);
        renderBrushSizeRow(x, cy, w, ctrlH, mx, my, baseA, g);
        cy += ctrlH + g.scaled(2.5f);

        renderSymmetryRow(x, cy, w, ctrlH, mx, my, baseA, g);
        cy += ctrlH + g.scaled(5f);

        float actH = fullHeight ? g.scaled(17.5f) : g.scaled(15f);
        float actIcon = fullHeight ? g.scaled(9.5f) : g.scaled(8.2f);
        if (isTex) {
            float aGap = g.scaled(2.5f);
            float w5 = (w - aGap * 4f) / 5f;
            String scopeHint = animTexture != null && animTexture.frameCount() > 1
                    ? (applyAllFrames ? " (все кадры)" : " (Shift — все кадры)")
                    : "";
            drawStudioIconBtn(StudioIcons.TINT, x, cy, w5, actH, actIcon, false, mx, my, baseA, g, "Оттенок: перекрасить в текущий цвет" + scopeHint);
            drawStudioIconBtn(StudioIcons.OUTLINE, x + (w5 + aGap), cy, w5, actH, actIcon, false, mx, my, baseA, g, "Обводка: добавить 1px тёмный контур" + scopeHint);
            drawStudioIconBtn(StudioIcons.FLIP_H, x + (w5 + aGap) * 2f, cy, w5, actH, actIcon, false, mx, my, baseA, g, "Отразить по горизонтали" + scopeHint);
            drawStudioIconBtn(StudioIcons.FLIP_V, x + (w5 + aGap) * 3f, cy, w5, actH, actIcon, false, mx, my, baseA, g, "Отразить по вертикали" + scopeHint);
            drawStudioIconBtn(StudioIcons.ROTATE, x + (w5 + aGap) * 4f, cy, w5, actH, actIcon, false, mx, my, baseA, g, "Повернуть по часовой на 90°" + scopeHint);
        } else {
            float w4 = (w - tGap * 3f) / 4f;
            drawStudioIconBtn(StudioIcons.OUTLINE, x, cy, w4, actH, actIcon, false, mx, my, baseA, g, "Обводка: добавить 1px тёмный контур");
            drawStudioIconBtn(StudioIcons.FLIP_H, x + (w4 + tGap), cy, w4, actH, actIcon, false, mx, my, baseA, g, "Отразить по горизонтали");
            drawStudioIconBtn(StudioIcons.FLIP_V, x + (w4 + tGap) * 2f, cy, w4, actH, actIcon, false, mx, my, baseA, g, "Отразить по вертикали");
            drawStudioIconBtn(StudioIcons.ROTATE, x + (w4 + tGap) * 3f, cy, w4, actH, actIcon, false, mx, my, baseA, g, "Повернуть по часовой на 90°");
        }
        cy += actH + g.scaled(5.5f);

        Ui.divider(x, cy, w, baseA);
        cy += g.scaled(5f);

        float remH = Math.max(g.scaled(54f), (y + h) - cy);
        renderColorStudio(x, cy, w, remH, mx, my, baseA, g, fullHeight);
    }

    private void renderBrushSizeRow(float x, float y, float w, float h, float mx, float my, int baseA, GuiLayout g) {
        float labelW = g.scaled(42f);
        Ui.textRow("Кисть", x + g.scaled(1f), y, h, g.scaled(5.2f), UiTheme.textDim(baseA));
        float segX = x + labelW;
        float segW = w - labelW;
        float pad = g.scaled(1.4f);
        float cellW = (segW - pad * 2f) / 3f;
        Ui.inset(segX, y, segW, h, g.radiusChip, (int) (baseA * 0.85f));
        Ui.hairline(segX, y, segW, h, g.radiusChip, UiTheme.lineSoft(baseA));
        for (int i = 0; i < 3; i++) {
            int sz = i + 1;
            float bx = segX + pad + i * cellW;
            boolean active = brushSize == sz;
            boolean hov = inside(mx, my, bx, y + pad, cellW, h - pad * 2f);
            if (active) {
                Ui.selection(bx, y + pad, cellW, h - pad * 2f, g.radiusChip, baseA);
            } else if (hov) {
                Ui.hover(bx, y + pad, cellW, h - pad * 2f, g.radiusChip, baseA, 0.85f);
            }
            int tc = active ? UiTheme.text(baseA)
                    : UiTheme.mix(UiTheme.textFaint(baseA), UiTheme.text(baseA), hov ? 0.9f : 0.28f);
            Ui.titleCenteredRow(sz + "px", bx, y + pad, cellW, h - pad * 2f, g.scaled(5f), tc);
            if (hov) ClickGui.INSTANCE.setTooltip("Размер кисти " + sz + "x" + sz + " ([ / ])");
        }
    }

    private void renderSymmetryRow(float x, float y, float w, float h, float mx, float my, int baseA, GuiLayout g) {
        float labelW = g.scaled(42f);
        Ui.textRow("Зеркало", x + g.scaled(1f), y, h, g.scaled(5.2f), UiTheme.textDim(baseA));
        float segX = x + labelW;
        float segW = w - labelW;
        float pad = g.scaled(1.4f);
        PixelCanvas.Symmetry[] syms = PixelCanvas.Symmetry.values();
        PixelCanvas.Symmetry cur = activeSymmetry();
        float cellW = (segW - pad * 2f) / syms.length;
        Ui.inset(segX, y, segW, h, g.radiusChip, (int) (baseA * 0.85f));
        Ui.hairline(segX, y, segW, h, g.radiusChip, UiTheme.lineSoft(baseA));
        for (int i = 0; i < syms.length; i++) {
            PixelCanvas.Symmetry sym = syms[i];
            float bx = segX + pad + i * cellW;
            boolean active = cur == sym;
            boolean hov = inside(mx, my, bx, y + pad, cellW, h - pad * 2f);
            if (active) {
                Ui.selection(bx, y + pad, cellW, h - pad * 2f, g.radiusChip, baseA);
            } else if (hov) {
                Ui.hover(bx, y + pad, cellW, h - pad * 2f, g.radiusChip, baseA, 0.85f);
            }
            int tc = active ? UiTheme.text(baseA)
                    : UiTheme.mix(UiTheme.textFaint(baseA), UiTheme.text(baseA), hov ? 0.9f : 0.28f);
            Ui.titleCenteredRow(sym.label, bx, y + pad, cellW, h - pad * 2f, g.scaled(4.9f), tc);
            if (hov) ClickGui.INSTANCE.setTooltip("Симметрия: " + sym.label + " (M)");
        }
    }

    private void renderPreviewStrip(float x, float y, float w, float h, Identifier texId, int baseA, GuiLayout g) {
        float half = w * 0.5f;
        Ui.fill(x, y, half, h, g.radiusChip, UiTheme.alpha(0xFF181A20, baseA));
        Ui.fill(x + half, y, w - half, h, g.radiusChip, UiTheme.alpha(0xFF828FA3, baseA));
        Ui.hairline(x, y, w, h, g.radiusChip, UiTheme.lineSoft(baseA));

        float s1 = Math.min(h - g.scaled(9f), g.scaled(16f));
        float s2 = Math.min(h - g.scaled(4f), g.scaled(26f));
        Render2D.flushRects();
        Render2D.textureNearest(texId, x + half * 0.5f - s1 * 0.5f, y + (h - s1) * 0.5f, s1, s1, UiTheme.alpha(0xFFFFFFFF, baseA));
        Render2D.textureNearest(texId, x + half + (w - half) * 0.5f - s2 * 0.5f, y + (h - s2) * 0.5f, s2, s2, UiTheme.alpha(0xFFFFFFFF, baseA));
        Render2D.flushTextures();

        Ui.textRow("1x", x + g.scaled(4f), y + g.scaled(2f), g.scaled(8f), g.scaled(4.6f), UiTheme.textGhost(baseA));
        Ui.textRow("2x", x + half + g.scaled(4f), y + g.scaled(2f), g.scaled(8f), g.scaled(4.6f), UiTheme.alpha(0xFF181A20, (int) (baseA * 0.72f)));
    }

    private float renderCategoryChips(float x, float y, float w, float mx, float my, int baseA, GuiLayout g) {
        TextureStudioManager.Category[] cats = TextureStudioManager.Category.values();
        float chipH = g.scaled(13.5f);
        float gap = g.scaled(2.5f);
        float cx = x;
        float cy = y;
        float textSize = g.scaled(4.9f);
        for (TextureStudioManager.Category cat : cats) {
            String label = cat == TextureStudioManager.Category.MODIFIED && TextureStudioManager.overrideCount() > 0
                    ? cat.label + " " + TextureStudioManager.overrideCount()
                    : cat.label;
            float bw = Ui.titleWidth(label, textSize) + g.scaled(8f);
            if (cx > x && cx + bw > x + w) {
                cx = x;
                cy += chipH + gap;
            }
            boolean active = texCategory == cat;
            boolean hov = inside(mx, my, cx, cy, bw, chipH);
            if (active) {
                Ui.selection(cx, cy, bw, chipH, g.radiusChip, baseA);
                Ui.hairline(cx, cy, bw, chipH, g.radiusChip, UiTheme.line(baseA));
            } else {
                Ui.chip(cx, cy, bw, chipH, g.radiusChip, (int) (baseA * 0.65f), 0f);
                if (hov) Ui.hover(cx, cy, bw, chipH, g.radiusChip, baseA, 0.9f);
            }
            int tc = active ? UiTheme.text(baseA)
                    : UiTheme.mix(UiTheme.textFaint(baseA), UiTheme.text(baseA), hov ? 0.9f : 0.25f);
            Ui.titleCenteredRow(label, cx, cy, bw, chipH, textSize, tc);
            cx += bw + gap;
        }
        return (cy - y) + chipH;
    }

    private void renderTextureList(float mx, float my, int baseA, GuiLayout g) {
        Ui.inset(listX, listY, listW, listH, g.radiusControl, (int) (baseA * 0.65f));
        Ui.hairline(listX, listY, listW, listH, g.radiusControl, UiTheme.lineSoft(baseA));
        float rowH = g.scaled(21f);
        float rowGap = g.scaled(2f);
        float contentH = cachedList.size() * (rowH + rowGap) + g.scaled(4f);
        listMaxScroll = Math.max(0f, contentH - listH);
        targetListScroll = Math.clamp(targetListScroll, -listMaxScroll, 0f);
        listScroll = Math.clamp(listScroll, -listMaxScroll, 0f);

        boolean scrollable = listMaxScroll > 0.5f;
        float leftPad = g.scaled(3f);
        float rightPad = scrollable ? g.scaled(8.5f) : g.scaled(3f);
        float rowX = listX + leftPad;
        float rowW = Math.max(g.scaled(30f), listW - leftPad - rightPad);

        Ui.clipStart(listX + g.scaled(1f), listY + g.scaled(1f), listW - g.scaled(2f), listH - g.scaled(2f));
        if (cachedList.isEmpty()) {
            Ui.textCentered("Ничего не найдено", listX + listW * 0.5f, listY + listH * 0.5f, g.metaSize, UiTheme.textFaint(baseA));
        } else {
            float cy = listY + g.scaled(2.5f) + listScroll;
            for (TextureStudioManager.Entry e : cachedList) {
                if (cy + rowH >= listY && cy <= listY + listH) {
                    boolean sel = e.id().equals(selectedTexId);
                    boolean hov = inside(mx, my, rowX, cy, rowW, rowH);
                    if (sel) {
                        Ui.selection(rowX, cy, rowW, rowH, g.radiusRow, baseA);
                        Ui.hairline(rowX, cy, rowW, rowH, g.radiusRow, UiTheme.lineSoft(baseA));
                    } else if (hov) {
                        Ui.hover(rowX, cy, rowW, rowH, g.radiusRow, baseA, 0.85f);
                    }

                    float thumb = rowH - g.scaled(6f);
                    float tx = rowX + g.scaled(3.5f);
                    float ty = cy + (rowH - thumb) * 0.5f;
                    Ui.fill(tx - 1f, ty - 1f, thumb + 2f, thumb + 2f, g.scaled(2.5f), UiTheme.alpha(0xFF343842, baseA));
                    float[] uv = TextureStudioManager.listThumbnailUv(e.id(), e.animated());
                    Render2D.flushRects();
                    Render2D.textureNearest(e.id(), tx, ty, thumb, thumb, uv[0], uv[1], uv[2], uv[3], UiTheme.alpha(0xFFFFFFFF, baseA));
                    Render2D.flushTextures();

                    float badgeReserve = 0f;
                    if (e.modified()) {
                        String tag = "Своя";
                        float pillW = Ui.titleWidth(tag, g.scaled(4.6f)) + g.scaled(7f);
                        float pillH = g.scaled(9.5f);
                        float pillX = rowX + rowW - pillW - g.scaled(4f);
                        float pillY = cy + (rowH - pillH) * 0.5f;
                        Ui.fill(pillX, pillY, pillW, pillH, g.radiusChip, UiTheme.good((int) (baseA * 0.16f)));
                        Ui.hairline(pillX, pillY, pillW, pillH, g.radiusChip, UiTheme.good((int) (baseA * 0.42f)));
                        Ui.titleCenteredRow(tag, pillX, pillY, pillW, pillH, g.scaled(4.6f), UiTheme.good(baseA));
                        badgeReserve = pillW + g.scaled(7f);
                    } else if (e.animated()) {
                        String tag = "Аним";
                        float pillW = Ui.titleWidth(tag, g.scaled(4.6f)) + g.scaled(7f);
                        float pillH = g.scaled(9.5f);
                        float pillX = rowX + rowW - pillW - g.scaled(4f);
                        float pillY = cy + (rowH - pillH) * 0.5f;
                        Ui.fill(pillX, pillY, pillW, pillH, g.radiusChip, UiTheme.alpha(0xFF38BDF8, (int) (baseA * 0.14f)));
                        Ui.hairline(pillX, pillY, pillW, pillH, g.radiusChip, UiTheme.alpha(0xFF38BDF8, (int) (baseA * 0.36f)));
                        Ui.titleCenteredRow(tag, pillX, pillY, pillW, pillH, g.scaled(4.6f), UiTheme.alpha(0xFF7DD3FC, baseA));
                        badgeReserve = pillW + g.scaled(7f);
                    }

                    float textX = tx + thumb + g.scaled(5f);
                    float textW = Math.max(g.scaled(18f), (rowX + rowW - g.scaled(4f) - badgeReserve) - textX);
                    Ui.titleClipRow(e.shortName(), textX, cy + g.scaled(2.5f), g.scaled(8.5f), textW, g.scaled(5.3f),
                            sel ? UiTheme.text(baseA) : UiTheme.textDim(baseA));
                    Ui.textClipRow(e.pathHint(), textX, cy + g.scaled(11.2f), g.scaled(7f), textW, g.scaled(4.5f),
                            UiTheme.textGhost(baseA));
                    if (hov) ClickGui.INSTANCE.setTooltip(e.id().toString() + (e.animated() ? " (анимированная)" : ""));
                }
                cy += rowH + rowGap;
            }
        }
        Ui.clipEnd();
        if (scrollable) {
            Ui.scrollbar(listX + listW - g.scaled(3.2f), listY + g.scaled(3f), listH - g.scaled(6f),
                    contentH, -listScroll, g.scaled(1.8f), baseA);
        }
    }

    private void renderBackdropRect(int tilesX, int tilesY, int baseA) {
        switch (backdrop) {
            case NEUTRAL -> Ui.fill(canvasX, canvasY, canvasW, canvasH, 0f, UiTheme.alpha(0xFF363942, baseA));
            case LIGHT -> Ui.fill(canvasX, canvasY, canvasW, canvasH, 0f, UiTheme.alpha(0xFFBCC3CE, baseA));
            case DARK -> Ui.fill(canvasX, canvasY, canvasW, canvasH, 0f, UiTheme.alpha(0xFF17191F, baseA));
            case CHECKER -> {
                float tw = canvasW / tilesX;
                float th = canvasH / tilesY;
                int colA = UiTheme.alpha(0xFF2F323B, baseA);
                int colB = UiTheme.alpha(0xFF373B46, baseA);
                for (int ty = 0; ty < tilesY; ty++) {
                    for (int tx = 0; tx < tilesX; tx++) {
                        Ui.fill(canvasX + tx * tw, canvasY + ty * th, tw + 0.25f, th + 0.25f, 0f, ((tx + ty) & 1) == 0 ? colA : colB);
                    }
                }
            }
        }
    }

    private void renderStripCanvas(AnimatedTexture tex, float mx, float my, int baseA, GuiLayout g) {
        int fw = tex.frameWidth();
        int fh = tex.frameHeight();
        int totalH = tex.stripHeight();
        int count = tex.frameCount();

        renderBackdropRect(Math.min(16, Math.max(4, fw)), Math.min(64, Math.max(4, count * 4)), baseA);

        Render2D.flushRects();
        Render2D.textureNearest(TextureStudioManager.STRIP_ID, canvasX, canvasY, canvasW, canvasH, UiTheme.alpha(0xFFFFFFFF, baseA));
        Render2D.flushTextures();

        float cellW = canvasW / fw;
        float cellH = canvasH / totalH;
        if (showGrid && cellW >= g.scaled(4.2f) && cellH >= g.scaled(4.2f)) {
            int gridCol = backdrop == Backdrop.LIGHT ? UiTheme.alpha(0x18000000, baseA) : UiTheme.alpha(0x13FFFFFF, baseA);
            for (int i = 1; i < fw; i++) {
                Ui.fill(canvasX + i * cellW, canvasY, 0.5f, canvasH, 0f, gridCol);
            }
            for (int j = 1; j < totalH; j++) {
                Ui.fill(canvasX, canvasY + j * cellH, canvasW, 0.5f, 0f, gridCol);
            }
        }

        float frameScreenH = canvasH / count;
        int sepCol = UiTheme.alpha(0x55FFFFFF, baseA);
        for (int f = 1; f < count; f++) {
            Ui.fill(canvasX, canvasY + f * frameScreenH, canvasW, 0.75f, 0f, sepCol);
        }
        int active = tex.activeIndex();
        Ui.outline(canvasX, canvasY + active * frameScreenH, canvasW, frameScreenH, 0f, 1.1f, UiTheme.accent(baseA));

        if (inside(mx, my, viewX, viewY, viewW, viewH) && inside(mx, my, canvasX, canvasY, canvasW, canvasH)) {
            int gx = Math.clamp((int) ((mx - canvasX) / cellW), 0, fw - 1);
            int gy = Math.clamp((int) ((my - canvasY) / cellH), 0, totalH - 1);
            int ly = gy % fh;
            hoverGx = gx;
            hoverGy = ly;
            if (tool != Tool.PAN && !spaceDown()) {
                int frameCol = backdrop == Backdrop.LIGHT ? UiTheme.alpha(0xCC14161C, baseA) : UiTheme.alpha(0xD8FFFFFF, baseA);
                Ui.outline(canvasX + gx * cellW, canvasY + gy * cellH, cellW, cellH, 0f, 1f, frameCol);
            }
        }
        Ui.hairline(canvasX, canvasY, canvasW, canvasH, 0f, UiTheme.line(baseA));
    }

    private void renderCanvas(PixelCanvas c, Identifier texId, boolean showOnion, boolean showCenter,
                              float mx, float my, int baseA, GuiLayout g) {
        if (c == null) return;
        renderBackdropRect(Math.min(16, Math.max(4, c.width())), Math.min(16, Math.max(4, c.height())), baseA);

        Render2D.flushRects();
        if (showOnion) {
            Render2D.textureNearest(TextureStudioManager.ONION_ID, canvasX, canvasY, canvasW, canvasH,
                    UiTheme.alpha(0xFFFFFFFF, (int) (baseA * 0.28f)));
        }
        Render2D.textureNearest(texId, canvasX, canvasY, canvasW, canvasH, UiTheme.alpha(0xFFFFFFFF, baseA));
        Render2D.flushTextures();

        float cellW = canvasW / c.width();
        float cellH = canvasH / c.height();
        if (showGrid && cellW >= g.scaled(4.2f) && cellH >= g.scaled(4.2f)) {
            int gridCol = backdrop == Backdrop.LIGHT
                    ? UiTheme.alpha(0x18000000, baseA)
                    : UiTheme.alpha(0x13FFFFFF, baseA);
            for (int i = 1; i < c.width(); i++) {
                Ui.fill(canvasX + i * cellW, canvasY, 0.5f, canvasH, 0f, gridCol);
            }
            for (int j = 1; j < c.height(); j++) {
                Ui.fill(canvasX, canvasY + j * cellH, canvasW, 0.5f, 0f, gridCol);
            }
        }

        if (showCenter) {
            int cx = c.width() / 2;
            int cy = c.height() / 2;
            int guide = backdrop == Backdrop.LIGHT
                    ? UiTheme.alpha(0x1C000000, baseA)
                    : UiTheme.alpha(0x16FFFFFF, baseA);
            Ui.fill(canvasX + cx * cellW, canvasY, cellW, canvasH, 0f, guide);
            Ui.fill(canvasX, canvasY + cy * cellH, canvasW, cellH, 0f, guide);
        }

        if (dragKind == DragKind.LINE && lineStartX >= 0 && lineEndX >= 0) {
            renderLinePreview(c, cellW, cellH, baseA);
        }

        if (inside(mx, my, viewX, viewY, viewW, viewH) && inside(mx, my, canvasX, canvasY, canvasW, canvasH)) {
            int gx = Math.clamp((int) ((mx - canvasX) / cellW), 0, c.width() - 1);
            int gy = Math.clamp((int) ((my - canvasY) / cellH), 0, c.height() - 1);
            hoverGx = gx;
            hoverGy = gy;
            if (tool != Tool.PAN && !(mode == Mode.TEXTURES && spaceDown())) {
                int start = brushSize <= 1 ? 0 : (brushSize == 2 ? 0 : -(brushSize / 2));
                int bx0 = Math.clamp(gx + start, 0, c.width() - 1);
                int by0 = Math.clamp(gy + start, 0, c.height() - 1);
                int bx1 = Math.clamp(gx + start + brushSize - 1, 0, c.width() - 1);
                int by1 = Math.clamp(gy + start + brushSize - 1, 0, c.height() - 1);
                int frameCol = backdrop == Backdrop.LIGHT ? UiTheme.alpha(0xCC14161C, baseA) : UiTheme.alpha(0xD8FFFFFF, baseA);
                Ui.outline(canvasX + bx0 * cellW, canvasY + by0 * cellH,
                        (bx1 - bx0 + 1) * cellW, (by1 - by0 + 1) * cellH, 0f, 1f, frameCol);
            }
        }
        Ui.hairline(canvasX, canvasY, canvasW, canvasH, 0f, UiTheme.line(baseA));
    }

    private void renderLinePreview(PixelCanvas c, float cellW, float cellH, int baseA) {
        int col = currentColor();
        int draw = UiTheme.alpha(col | 0xFF000000, Math.max(90, (int) (((col >>> 24) & 0xFF) * (baseA / 255f))));
        int x0 = lineStartX, y0 = lineStartY, x1 = lineEndX, y1 = lineEndY;
        int dx = Math.abs(x1 - x0), dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;
        while (true) {
            Ui.fill(canvasX + x0 * cellW, canvasY + y0 * cellH, cellW, cellH, 0f, draw);
            if (x0 == x1 && y0 == y1) break;
            int e2 = err * 2;
            if (e2 > -dy) { err -= dy; x0 += sx; }
            if (e2 < dx) { err += dx; y0 += sy; }
        }
    }

    private void renderColorStudio(float x, float y, float w, float h, float mx, float my,
                                   int baseA, GuiLayout g, boolean fullHeight) {
        float gap = g.scaled(4f);
        swRowH = fullHeight ? g.scaled(11f) : g.scaled(9.5f);
        float swatchBlockH = swRowH * 2f + g.scaled(2.5f);
        boolean showRecent = fullHeight;
        float recentRowH = showRecent ? g.scaled(9.5f) : 0f;
        float recentGap = showRecent ? g.scaled(3.5f) : 0f;
        float infoH = g.scaled(13f);
        float pickerH = Math.max(g.scaled(28f), h - swatchBlockH - infoH - recentRowH - recentGap - gap * 2f);

        float barW = g.scaled(9.5f);
        svX = x;
        svY = y;
        svW = Math.max(g.scaled(36f), w - barW * 2f - gap * 2f);
        svH = pickerH;

        int pureHue = Color.HSBtoRGB(hue, 1f, 1f) | 0xFF000000;
        Render2D.gradientRect(svX, svY, svW, svH,
                UiTheme.alpha(0xFFFFFFFF, baseA), UiTheme.alpha(pureHue, baseA),
                UiTheme.alpha(pureHue, baseA), UiTheme.alpha(0xFFFFFFFF, baseA), g.scaled(3f));
        Render2D.gradientRect(svX, svY, svW, svH,
                0x00000000, 0x00000000,
                UiTheme.alpha(0xFF000000, baseA), UiTheme.alpha(0xFF000000, baseA), g.scaled(3f));
        Ui.hairline(svX, svY, svW, svH, g.scaled(3f), UiTheme.lineSoft(baseA));
        float knobX = Math.clamp(svX + sat * svW, svX + g.scaled(2f), svX + svW - g.scaled(2f));
        float knobY = Math.clamp(svY + (1f - val) * svH, svY + g.scaled(2f), svY + svH - g.scaled(2f));
        Ui.outline(knobX - g.scaled(2.4f), knobY - g.scaled(2.4f), g.scaled(4.8f), g.scaled(4.8f),
                g.scaled(2.4f), 1.1f, UiTheme.alpha(0xFFFFFFFF, baseA));

        hueX = svX + svW + gap;
        hueY = svY;
        hueW = barW;
        hueH = pickerH;
        float segH = hueH / 6f;
        for (int i = 0; i < 6; i++) {
            int top = UiTheme.alpha(HUE_STOPS[i], baseA);
            int bot = UiTheme.alpha(HUE_STOPS[i + 1], baseA);
            Render2D.gradientRect(hueX, hueY + i * segH, hueW, segH + 0.4f, top, top, bot, bot, 0f);
        }
        Ui.hairline(hueX, hueY, hueW, hueH, g.scaled(2f), UiTheme.lineSoft(baseA));
        float hueKnobY = Math.clamp(hueY + hue * hueH, hueY + 1f, hueY + hueH - 1f);
        Ui.fill(hueX - 1f, hueKnobY - 1f, hueW + 2f, 2f, 1f, UiTheme.alpha(0xFFFFFFFF, baseA));

        alpX = hueX + hueW + gap;
        alpY = svY;
        alpW = barW;
        alpH = pickerH;
        Ui.fill(alpX, alpY, alpW, alpH, g.scaled(2f), UiTheme.alpha(0xFF2B2E36, baseA));
        int opaqueRgb = currentRgbOnly() | 0xFF000000;
        Render2D.gradientRect(alpX, alpY, alpW, alpH,
                UiTheme.alpha(opaqueRgb, baseA), UiTheme.alpha(opaqueRgb, baseA),
                0x00000000, 0x00000000, g.scaled(2f));
        Ui.hairline(alpX, alpY, alpW, alpH, g.scaled(2f), UiTheme.lineSoft(baseA));
        float alpKnobY = Math.clamp(alpY + (1f - alphaVal) * alpH, alpY + 1f, alpY + alpH - 1f);
        Ui.fill(alpX - 1f, alpKnobY - 1f, alpW + 2f, 2f, 1f, UiTheme.alpha(0xFFFFFFFF, baseA));

        float infoY = svY + pickerH + g.scaled(3.5f);
        int cur = currentColor();
        float chipW = g.scaled(16f);
        float chipH = infoH - g.scaled(2f);
        Ui.fill(x, infoY + g.scaled(1f), chipW, chipH, g.scaled(2.5f), UiTheme.alpha(0xFF2B2E36, baseA));
        if (((cur >>> 24) & 0xFF) > 0) {
            Ui.fill(x, infoY + g.scaled(1f), chipW, chipH, g.scaled(2.5f),
                    UiTheme.alpha(opaqueRgb, (int) (((cur >>> 24) & 0xFF) * (baseA / 255f))));
        }
        Ui.hairline(x, infoY + g.scaled(1f), chipW, chipH, g.scaled(2.5f), UiTheme.line(baseA));

        hexX = x + chipW + g.scaled(4f);
        hexY = infoY;
        hexW = Math.max(g.scaled(30f), w - chipW - g.scaled(4f));
        hexH = infoH;
        boolean hexHov = inside(mx, my, hexX, hexY, hexW, hexH);
        if (hexHov) {
            Ui.hover(hexX, hexY, hexW, hexH, g.radiusChip, baseA, 0.7f);
            ClickGui.INSTANCE.setTooltip("Скопировать HEX-код цвета");
        }
        String hex = String.format(Locale.ROOT, "#%06X  %d%%", currentRgbOnly(), Math.round(alphaVal * 100f));
        Ui.textClipRow(hex, hexX + g.scaled(2f), hexY, hexH, hexW - g.scaled(12f), g.scaled(5f),
                hexHov ? UiTheme.text(baseA) : UiTheme.textDim(baseA));
        Icon.COPY.drawInRow(hexX + hexW - g.scaled(9.5f), hexY, hexH, g.scaled(7f),
                hexHov ? UiTheme.iconOn(baseA) : UiTheme.textGhost(baseA));

        float cursorY = infoY + infoH + g.scaled(3f);
        int cols = 8;
        float sGap = g.scaled(2.5f);
        float cell = (w - sGap * (cols - 1)) / cols;

        if (showRecent) {
            recX = x;
            recY = cursorY;
            recW = w;
            recH = recentRowH;
            for (int i = 0; i < cols; i++) {
                float sx = recX + i * (cell + sGap);
                if (i < recentCount) {
                    int rCol = recentColors[i];
                    boolean hov = inside(mx, my, sx, recY, cell, recH);
                    boolean same = rCol == cur;
                    Ui.fill(sx, recY, cell, recH, g.scaled(2f), UiTheme.alpha(rCol | 0xFF000000, baseA));
                    Ui.hairline(sx, recY, cell, recH, g.scaled(2f),
                            same ? UiTheme.alpha(0xFFFFFFFF, baseA) : hov ? UiTheme.accent(baseA) : UiTheme.lineSoft(baseA));
                    if (hov) ClickGui.INSTANCE.setTooltip("Недавний цвет #" + String.format(Locale.ROOT, "%06X", rCol & 0xFFFFFF));
                } else {
                    Ui.fill(sx, recY, cell, recH, g.scaled(2f), UiTheme.inset((int) (baseA * 0.55f)));
                    Ui.hairline(sx, recY, cell, recH, g.scaled(2f), UiTheme.lineSoft((int) (baseA * 0.55f)));
                }
            }
            cursorY += recentRowH + recentGap;
        } else {
            recW = 0f;
            recH = 0f;
        }

        swX = x;
        swY = cursorY;
        swW = w;
        for (int i = 0; i < SWATCHES.length; i++) {
            int col = i % cols;
            int row = i / cols;
            float sx = swX + col * (cell + sGap);
            float sy = swY + row * (swRowH + sGap);
            int swCol = SWATCHES[i];
            boolean hov = inside(mx, my, sx, sy, cell, swRowH);
            boolean same = swCol == cur;
            if (((swCol >>> 24) & 0xFF) > 0) {
                Ui.fill(sx, sy, cell, swRowH, g.scaled(2.2f), UiTheme.alpha(swCol, baseA));
            } else {
                Ui.fill(sx, sy, cell, swRowH, g.scaled(2.2f), UiTheme.alpha(0xFF2C3039, baseA));
                Ui.fill(sx + cell * 0.5f, sy, cell * 0.5f, swRowH * 0.5f, 0f, UiTheme.alpha(0xFF3E4350, baseA));
                Ui.fill(sx, sy + swRowH * 0.5f, cell * 0.5f, swRowH * 0.5f, 0f, UiTheme.alpha(0xFF3E4350, baseA));
            }
            Ui.hairline(sx, sy, cell, swRowH, g.scaled(2.2f),
                    same ? UiTheme.alpha(0xFFFFFFFF, baseA) : hov ? UiTheme.accent(baseA) : UiTheme.lineSoft(baseA));
            if (hov && swCol == 0) ClickGui.INSTANCE.setTooltip("Прозрачный цвет (ластик)");
        }
    }

    public boolean clickDock(float mx, float my, int button) {
        if (lastG == null || !inDock(mx, my)) return false;
        search.setFocused(false);
        GuiLayout g = lastG;
        if (button == 0 && scopeW > 0f && inside(mx, my, scopeX, scopeY, scopeW, scopeH)) {
            applyAllFrames = !applyAllFrames;
            notifyUser(applyAllFrames ? "Режим: действия ко всем кадрам" : "Режим: действия к текущему кадру", true);
            return true;
        }
        float pad = g.scaled(7f);
        float bodyY = dockY + g.headerH + g.scaled(5f);
        float bodyH = Math.max(g.scaled(80f), dockH - g.headerH - g.scaled(11f));
        return handleDockContentClick(mx, my, button, dockX + pad, bodyY, dockW - pad * 2f, bodyH, g, true);
    }

    public boolean click(float mx, float my, int button) {
        if (lastG == null) return false;
        GuiLayout g = lastG;

        if (inside(mx, my, headX, headY, headW, headH)) {
            search.setFocused(false);
            return handleHeaderClick(mx, my, button, g);
        }

        if (dockExternal && inDock(mx, my)) {
            return clickDock(mx, my, button);
        }

        if (!inside(mx, my, px, py, pw, ph)) {
            search.setFocused(false);
            return false;
        }

        if (!dockExternal && inside(mx, my, dockX, dockY, dockW, dockH)) {
            search.setFocused(false);
            return handleDockContentClick(mx, my, button, dockX + g.scaled(5f), dockY + g.scaled(5f),
                    dockW - g.scaled(10f), dockH - g.scaled(10f), g, false);
        }

        if (mode == Mode.TEXTURES) {
            if (search.mouseClicked(mx, my, button, searchX, searchY, searchW, searchH, g)) {
                return true;
            }
            search.setFocused(false);
        }

        if (mode == Mode.TEXTURES && animBarW > 0f && inside(mx, my, animBarX, animBarY, animBarW, animBarH)) {
            return handleAnimationBarClick(mx, my, button, g);
        }

        if (mode == Mode.TEXTURES && button == 0) {
            boolean shifted = texZoom > 1.02f || Math.abs(texPanX) > 2f || Math.abs(texPanY) > 2f;
            if (shifted) {
                String zTxt = texZoom > 1.02f ? String.format(Locale.ROOT, "%.1fx · Центр", texZoom) : "Центр";
                float zw = Ui.textWidth(zTxt, g.scaled(5f)) + g.scaled(10f);
                float zh = g.scaled(12.5f);
                float zx = stageBoxX + stageBoxW - zw - g.scaled(6.5f);
                float zy = stageBoxY + stageBoxH - zh - g.scaled(6.5f);
                if (inside(mx, my, zx, zy, zw, zh)) {
                    resetViewTransform();
                    return true;
                }
            }
        }

        if (mode == Mode.TEXTURES && inside(mx, my, viewX, viewY, viewW, viewH)) {
            if (button == 2 || (button == 0 && (tool == Tool.PAN || spaceDown()))) {
                startPan(mx, my);
                return true;
            }
        }

        if (inside(mx, my, viewX, viewY, viewW, viewH) && inside(mx, my, canvasX, canvasY, canvasW, canvasH)) {
            return handleCanvasClick(mx, my, button);
        }

        float stageW = dockExternal ? pw : Math.max(g.scaled(120f), pw - dockW - g.scaled(6f));
        if (mode == Mode.CROSSHAIR) {
            return handleCrosshairStageClick(mx, my, button, px, py, stageW, ph, g);
        }
        return handleTexturesStageClick(mx, my, button, px, py, stageW, ph, g);
    }

    private boolean handleHeaderClick(float mx, float my, int button, GuiLayout g) {
        if (button != 0) return false;
        float btnH = g.scaled(16.5f);
        float btnY = headY + (headH - btnH) * 0.5f;
        float gap = g.scaled(4f);
        float rightEdge = headX + headW;

        float actionLeft;
        if (mode == Mode.CROSSHAIR) {
            Crosshair mod = Crosshair.getInstance();
            boolean active = mod != null && mod.isState() && mod.isCustom();
            String label = active ? "Активен" : "В Crosshair";
            float applyW = Math.max(g.scaled(64f), Ui.titleWidth(label, g.scaled(5.3f)) + g.scaled(14f));
            float applyX = rightEdge - applyW;
            if (inside(mx, my, applyX, btnY, applyW, btnH)) {
                CustomCrosshairStore.save();
                if (mod != null) {
                    mod.selectCustom();
                    notifyUser("Crosshair переключён на ваш рисунок", true);
                }
                return true;
            }
            actionLeft = applyX;
        } else {
            int count = TextureStudioManager.overrideCount();
            float folderW = btnH;
            float folderX = rightEdge - folderW;
            String label = count > 0 ? "Применить · " + count : "Применить";
            float applyW = Math.max(g.scaled(68f), Ui.titleWidth(label, g.scaled(5.3f)) + g.scaled(16f));
            float applyX = folderX - applyW - g.scaled(3f);
            if (inside(mx, my, applyX, btnY, applyW, btnH)) {
                if (selectedTexId != null && animTexture != null && animTexture.dirty()) {
                    TextureStudioManager.saveOverride(selectedTexId, animTexture);
                    catalogDirty = true;
                }
                TextureStudioManager.applyToGame();
                notifyUser("Применяю текстуры в игру...", true);
                return true;
            }
            if (inside(mx, my, folderX, btnY, folderW, btnH)) {
                TextureStudioManager.ensurePackMeta();
                AxelotolPaths.open(AxelotolPaths.texturePack());
                return true;
            }
            actionLeft = applyX;
        }

        float segPad = g.scaled(1.8f);
        float tab1W = g.scaled(46f);
        float tab2W = g.scaled(56f);
        float segW = tab1W + tab2W + segPad * 3f;
        float segX = actionLeft - segW - gap;
        if (inside(mx, my, segX + segPad, btnY + segPad, tab1W, btnH - segPad * 2f)) {
            mode = Mode.CROSSHAIR;
            if (tool == Tool.PAN) tool = Tool.BRUSH;
            return true;
        }
        if (inside(mx, my, segX + segPad * 2f + tab1W, btnY + segPad, tab2W, btnH - segPad * 2f)) {
            mode = Mode.TEXTURES;
            catalogDirty = true;
            return true;
        }
        return false;
    }

    private boolean handleAnimationBarClick(float mx, float my, int button, GuiLayout g) {
        if (animTexture == null || animTexture.frameCount() <= 1) return false;
        float pad = g.scaled(1.6f);
        float bh = animBarH - pad * 2f;
        float by = animBarY + pad;
        float gap = g.scaled(2f);

        float cx = animBarX + pad;
        if (button == 0 && inside(mx, my, cx, by, bh, bh)) {
            animPlaying = !animPlaying;
            return true;
        }
        cx += bh + gap;

        if (button == 0 && inside(mx, my, cx, by, bh, bh)) {
            animPlaying = false;
            if (shiftDown()) {
                if (animTexture.moveCurrentFrame(-1)) {
                    markTextureVisualsDirty();
                    notifyUser("Кадр сдвинут влево", true);
                }
            } else {
                animTexture.stepFrame(-1);
                markTextureVisualsDirty();
            }
            return true;
        }
        cx += bh + gap;

        String counter = (animTexture.activeIndex() + 1) + "/" + animTexture.frameCount();
        float cntW = Math.max(g.scaled(24f), Ui.titleWidth(counter, g.scaled(5f)) + g.scaled(6f));
        if (button == 0 && inside(mx, my, cx, by, cntW, bh)) {
            animPlaying = !animPlaying;
            return true;
        }
        cx += cntW + gap;

        if (button == 0 && inside(mx, my, cx, by, bh, bh)) {
            animPlaying = false;
            if (shiftDown()) {
                if (animTexture.moveCurrentFrame(1)) {
                    markTextureVisualsDirty();
                    notifyUser("Кадр сдвинут вправо", true);
                }
            } else {
                animTexture.stepFrame(1);
                markTextureVisualsDirty();
            }
            return true;
        }
        cx += bh + gap;

        if ((button == 0 || button == 1) && inside(mx, my, cx, by, bh, bh)) {
            animPlaying = false;
            if (button == 1) {
                animTexture.addBlankFrame();
                notifyUser("Добавлен пустой кадр " + (animTexture.activeIndex() + 1) + "/" + animTexture.frameCount(), true);
            } else {
                animTexture.duplicateCurrentFrame();
                notifyUser("Кадр продублирован (" + animTexture.frameCount() + ")", true);
            }
            markTextureVisualsDirty();
            return true;
        }
        cx += bh + gap;

        if (button == 0 && inside(mx, my, cx, by, bh, bh)) {
            animPlaying = false;
            if (animTexture.deleteCurrentFrame()) {
                if (animTexture.frameCount() <= 1) stripView = false;
                markTextureVisualsDirty();
                notifyUser("Кадр удалён (осталось " + animTexture.frameCount() + ")", true);
            }
            return true;
        }

        float rx = animBarX + animBarW - pad;
        rx -= bh;
        if (button == 0 && inside(mx, my, rx, by, bh, bh)) {
            stripView = !stripView;
            if (stripView) {
                animPlaying = false;
                stripDirty = true;
            }
            resetViewTransform();
            return true;
        }
        rx -= gap;

        float interpW = g.scaled(31f);
        rx -= interpW;
        if (button == 0 && inside(mx, my, rx, by, interpW, bh)) {
            animTexture.setInterpolate(!animTexture.interpolate());
            notifyUser(animTexture.interpolate() ? "Плавный переход: ВКЛ" : "Плавный переход: ВЫКЛ", true);
            return true;
        }
        rx -= gap;

        String speedTxt = animTexture.frametime() + "t";
        float speedW = Math.max(g.scaled(19f), Ui.titleWidth(speedTxt, g.scaled(4.9f)) + g.scaled(7f));
        rx -= speedW;
        if ((button == 0 || button == 1) && inside(mx, my, rx, by, speedW, bh)) {
            cycleFrametime(button == 1 ? -1 : 1);
            return true;
        }
        rx -= gap;

        rx -= bh;
        if (button == 0 && rx > cx + bh + g.scaled(4f) && inside(mx, my, rx, by, bh, bh)) {
            onionSkin = !onionSkin;
            lastOnionIdx = -1;
            return true;
        }
        return false;
    }

    private void cycleFrametime(int dir) {
        if (animTexture == null) return;
        int cur = animTexture.frametime();
        int idx = 0;
        for (int i = 0; i < FRAMETIMES.length; i++) {
            if (FRAMETIMES[i] >= cur) {
                idx = i;
                break;
            }
        }
        int next = FRAMETIMES[Math.floorMod(idx + dir, FRAMETIMES.length)];
        animTexture.setFrametime(next);
        notifyUser("Скорость анимации: " + next + " тик.", true);
    }

    private boolean handleCrosshairStageClick(float mx, float my, int button, float x, float y, float w, float h, GuiLayout g) {
        if (button != 0) return false;
        PixelCanvas c = CustomCrosshairStore.canvas();
        float barH = g.scaled(16.5f);
        float footH = g.scaled(16.5f);

        if (inside(mx, my, x, y, w, barH)) {
            float tGap = g.scaled(2.5f);
            float iconBtn = barH;
            float bgW = g.scaled(40f);
            float rightTotal = iconBtn * 3f + bgW + tGap * 3f;
            if (handleCanvasActionsRightClick(mx, my, x + w - rightTotal, y, iconBtn, bgW, tGap, c)) {
                return true;
            }
            float titleW = Ui.titleWidth("Прицел", g.scaled(5.8f));
            float segX = x + titleW + g.scaled(9f);
            float segW = g.scaled(74f);
            if (segX + segW < x + w - rightTotal - g.scaled(6f) && inside(mx, my, segX, y, segW, barH)) {
                float sPad = g.scaled(1.5f);
                float cellW = (segW - sPad * 2f) / CROSSHAIR_SIZES.length;
                int idx = Math.clamp((int) ((mx - (segX + sPad)) / cellW), 0, CROSSHAIR_SIZES.length - 1);
                int next = CROSSHAIR_SIZES[idx];
                if (c.width() != next) {
                    c.resizeCentered(next, next);
                    CustomCrosshairStore.save();
                    notifyUser("Холст прицела: " + next + "x" + next, true);
                }
                return true;
            }
            return false;
        }

        float footY = y + h - footH;
        if (inside(mx, my, x, footY, w, footH)) {
            String[] presets = CustomCrosshairStore.PRESET_NAMES;
            float pGap = g.scaled(2.5f);
            float cellW = (w - pGap * (presets.length - 1)) / presets.length;
            for (int i = 0; i < presets.length; i++) {
                float bx = x + i * (cellW + pGap);
                if (inside(mx, my, bx, footY, cellW, footH)) {
                    activePreset = i;
                    CustomCrosshairStore.applyPreset(c, i);
                    CustomCrosshairStore.save();
                    notifyUser("Шаблон: " + presets[i], true);
                    return true;
                }
            }
        }
        return false;
    }

    private boolean handleTexturesStageClick(float mx, float my, int button, float x, float y, float w, float h, GuiLayout g) {
        if (button != 0) return false;
        float gap = g.scaled(6.5f);
        float leftW = Math.max(g.scaled(124f), Math.min(g.scaled(182f), w * (dockExternal ? 0.37f : 0.41f)));
        float midX = x + leftW + gap;
        float midW = Math.max(g.scaled(120f), w - leftW - gap);

        float catY = y + searchH + g.scaled(4f);
        TextureStudioManager.Category[] cats = TextureStudioManager.Category.values();
        float chipH = g.scaled(13.5f);
        float cGap = g.scaled(2.5f);
        float cx = x, cy = catY;
        float textSize = g.scaled(4.9f);
        for (TextureStudioManager.Category cat : cats) {
            String label = cat == TextureStudioManager.Category.MODIFIED && TextureStudioManager.overrideCount() > 0
                    ? cat.label + " " + TextureStudioManager.overrideCount()
                    : cat.label;
            float bw = Ui.titleWidth(label, textSize) + g.scaled(8f);
            if (cx > x && cx + bw > x + leftW) {
                cx = x;
                cy += chipH + cGap;
            }
            if (inside(mx, my, cx, cy, bw, chipH)) {
                texCategory = cat;
                targetListScroll = listScroll = 0f;
                catalogDirty = true;
                return true;
            }
            cx += bw + cGap;
        }

        if (inside(mx, my, listX, listY, listW, listH)) {
            float rowH = g.scaled(21f);
            float rowGap = g.scaled(2f);
            float ry = listY + g.scaled(2.5f) + listScroll;
            for (TextureStudioManager.Entry e : cachedList) {
                if (ry + rowH >= listY && ry <= listY + listH && inside(mx, my, listX, ry, listW, rowH)) {
                    selectTexture(e.id(), e.shortName(), false);
                    return true;
                }
                ry += rowH + rowGap;
            }
            return false;
        }

        if (selectedTexId == null || animTexture == null) return false;

        float barH = g.scaled(16.5f);
        float footH = g.scaled(16.5f);
        if (inside(mx, my, midX, y, midW, barH)) {
            float tGap = g.scaled(2.5f);
            float iconBtn = barH;
            float bgW = g.scaled(40f);
            float rightTotal = iconBtn * 3f + bgW + tGap * 3f;
            return handleCanvasActionsRightClick(mx, my, midX + midW - rightTotal, y, iconBtn, bgW, tGap, animTexture.active());
        }

        float footY = y + h - footH;
        if (inside(mx, my, midX, footY, midW, footH)) {
            float fGap = g.scaled(3.5f);
            float origW = g.scaled(48f);
            float delW = g.scaled(48f);
            float saveW = g.scaled(62f);
            if (inside(mx, my, midX, footY, origW, footH)) {
                selectTexture(selectedTexId, selectedTexName, true);
                notifyUser("Загружен оригинал текстуры", true);
                return true;
            }
            if (inside(mx, my, midX + origW + fGap, footY, delW, footH)) {
                if (TextureStudioManager.deleteOverride(selectedTexId)) {
                    selectTexture(selectedTexId, selectedTexName, true);
                    catalogDirty = true;
                    notifyUser("Замена удалена — нажми Применить", true);
                }
                return true;
            }
            if (animTexture.frameCount() == 1) {
                float addX = midX + origW + delW + fGap * 2f;
                float addW = g.scaled(46f);
                if (addX + addW < midX + midW - saveW - fGap && inside(mx, my, addX, footY, addW, footH)) {
                    animTexture.duplicateCurrentFrame();
                    markTextureVisualsDirty();
                    notifyUser("Текстура теперь анимирована (2 кадра)", true);
                    return true;
                }
            }
            if (inside(mx, my, midX + midW - saveW, footY, saveW, footH)) {
                if (TextureStudioManager.saveOverride(selectedTexId, animTexture)) {
                    catalogDirty = true;
                    notifyUser(animTexture.isAnimated()
                            ? "Сохранено: " + selectedTexName + ".png + .mcmeta"
                            : "Сохранено: " + selectedTexName + ".png", true);
                }
                return true;
            }
        }
        return false;
    }

    private boolean handleCanvasActionsRightClick(float mx, float my, float bx, float y,
                                                  float iconBtn, float bgW, float gap, PixelCanvas c) {
        if (inside(mx, my, bx, y, iconBtn, iconBtn)) {
            if (c != null && c.undo()) syncActiveCanvas(true);
            return true;
        }
        bx += iconBtn + gap;
        if (inside(mx, my, bx, y, iconBtn, iconBtn)) {
            if (c != null && c.redo()) syncActiveCanvas(true);
            return true;
        }
        bx += iconBtn + gap;
        if (inside(mx, my, bx, y, iconBtn, iconBtn)) {
            showGrid = !showGrid;
            return true;
        }
        bx += iconBtn + gap;
        if (inside(mx, my, bx, y, bgW, iconBtn)) {
            backdrop = backdrop.next();
            return true;
        }
        return false;
    }

    private boolean handleDockContentClick(float mx, float my, int button, float x, float y, float w, float h,
                                           GuiLayout g, boolean fullHeight) {
        if (button != 0) return false;
        if (handleColorClick(mx, my, g)) return true;

        boolean isTex = mode == Mode.TEXTURES;
        float cy = y + (fullHeight ? g.scaled(36f) : g.scaled(28f)) + g.scaled(5.5f);
        float tGap = g.scaled(2.5f);
        float toolH = fullHeight ? g.scaled(20f) : g.scaled(17f);
        float w6 = (w - tGap * 5f) / 6f;

        if (inside(mx, my, x, cy, w6, toolH)) { tool = Tool.BRUSH; return true; }
        if (inside(mx, my, x + (w6 + tGap), cy, w6, toolH)) { tool = Tool.ERASER; return true; }
        if (inside(mx, my, x + (w6 + tGap) * 2f, cy, w6, toolH)) { tool = Tool.FILL; return true; }
        if (inside(mx, my, x + (w6 + tGap) * 3f, cy, w6, toolH)) { tool = Tool.LINE; return true; }
        if (inside(mx, my, x + (w6 + tGap) * 4f, cy, w6, toolH)) { tool = Tool.PICKER; return true; }
        if (inside(mx, my, x + (w6 + tGap) * 5f, cy, w6, toolH)) {
            if (isTex) {
                tool = Tool.PAN;
            } else {
                PixelCanvas c = activeCanvas();
                if (c != null) {
                    c.clear();
                    CustomCrosshairStore.save();
                    notifyUser("Холст прицела очищен", true);
                }
            }
            return true;
        }
        cy += toolH + g.scaled(5.5f);

        float ctrlH = fullHeight ? g.scaled(14.5f) : g.scaled(13.5f);
        float labelW = g.scaled(42f);
        float segX = x + labelW;
        float segW = w - labelW;
        if (inside(mx, my, segX, cy, segW, ctrlH)) {
            float pad = g.scaled(1.4f);
            float cellW = (segW - pad * 2f) / 3f;
            brushSize = Math.clamp((int) ((mx - (segX + pad)) / cellW) + 1, 1, 3);
            return true;
        }
        cy += ctrlH + g.scaled(2.5f);

        if (inside(mx, my, segX, cy, segW, ctrlH)) {
            float pad = g.scaled(1.4f);
            PixelCanvas.Symmetry[] syms = PixelCanvas.Symmetry.values();
            float cellW = (segW - pad * 2f) / syms.length;
            int idx = Math.clamp((int) ((mx - (segX + pad)) / cellW), 0, syms.length - 1);
            setActiveSymmetry(syms[idx]);
            return true;
        }
        cy += ctrlH + g.scaled(5f);

        float actH = fullHeight ? g.scaled(17.5f) : g.scaled(15f);
        PixelCanvas c = activeCanvas();
        if (c == null) return false;
        boolean all = isTex && animTexture != null && animTexture.frameCount() > 1 && (applyAllFrames || shiftDown());

        if (isTex) {
            float aGap = g.scaled(2.5f);
            float w5 = (w - aGap * 4f) / 5f;
            if (inside(mx, my, x, cy, w5, actH)) {
                int col = currentColor();
                applyCanvasOp(all, canvas -> canvas.adjustTint(col, 0.72f));
                notifyUser(all ? "Оттенок применён ко всем кадрам" : "Оттенок применён", true);
                return true;
            }
            if (inside(mx, my, x + w5 + aGap, cy, w5, actH)) {
                applyCanvasOp(all, canvas -> canvas.addOutline(0xEE101218));
                return true;
            }
            if (inside(mx, my, x + (w5 + aGap) * 2f, cy, w5, actH)) {
                applyCanvasOp(all, PixelCanvas::flipHorizontal);
                return true;
            }
            if (inside(mx, my, x + (w5 + aGap) * 3f, cy, w5, actH)) {
                applyCanvasOp(all, PixelCanvas::flipVertical);
                return true;
            }
            if (inside(mx, my, x + (w5 + aGap) * 4f, cy, w5, actH)) {
                applyCanvasOp(all, PixelCanvas::rotate90);
                return true;
            }
        } else {
            float w4 = (w - tGap * 3f) / 4f;
            if (inside(mx, my, x, cy, w4, actH)) {
                c.addOutline(0xCC0C0C0E);
                CustomCrosshairStore.save();
                return true;
            }
            if (inside(mx, my, x + w4 + tGap, cy, w4, actH)) {
                c.flipHorizontal();
                CustomCrosshairStore.save();
                return true;
            }
            if (inside(mx, my, x + (w4 + tGap) * 2f, cy, w4, actH)) {
                c.flipVertical();
                CustomCrosshairStore.save();
                return true;
            }
            if (inside(mx, my, x + (w4 + tGap) * 3f, cy, w4, actH)) {
                c.rotate90();
                CustomCrosshairStore.save();
                return true;
            }
        }
        return false;
    }

    private void applyCanvasOp(boolean allFrames, java.util.function.Consumer<PixelCanvas> op) {
        if (mode == Mode.TEXTURES && animTexture != null) {
            if (allFrames) animTexture.applyToAllFrames(op);
            else if (animTexture.active() != null) op.accept(animTexture.active());
            syncActiveCanvas(false);
        } else if (activeCanvas() != null) {
            op.accept(activeCanvas());
            syncActiveCanvas(true);
        }
    }

    private void startPan(float mx, float my) {
        dragKind = DragKind.PAN;
        panStartX = mx;
        panStartY = my;
        panBaseX = texPanX;
        panBaseY = texPanY;
    }

    private void resetViewTransform() {
        texZoom = 1f;
        texPanX = 0f;
        texPanY = 0f;
    }

    private boolean handleCanvasClick(float mx, float my, int button) {
        if (mode == Mode.TEXTURES && (button == 2 || (button == 0 && (tool == Tool.PAN || spaceDown())))) {
            startPan(mx, my);
            return true;
        }
        if (mode == Mode.TEXTURES && animPlaying) {
            animPlaying = false;
        }

        boolean drawStrip = mode == Mode.TEXTURES && stripView && animTexture != null && animTexture.frameCount() > 1;
        PixelCanvas c;
        int gx, gy;
        if (drawStrip) {
            int fw = animTexture.frameWidth();
            int fh = animTexture.frameHeight();
            int totalH = animTexture.stripHeight();
            gx = Math.clamp((int) ((mx - canvasX) / (canvasW / fw)), 0, fw - 1);
            int fullY = Math.clamp((int) ((my - canvasY) / (canvasH / totalH)), 0, totalH - 1);
            int fi = Math.clamp(fullY / fh, 0, animTexture.frameCount() - 1);
            animTexture.setActiveIndex(fi);
            gy = fullY % fh;
            c = animTexture.active();
        } else {
            c = activeCanvas();
            if (c == null) return false;
            gx = Math.clamp((int) ((mx - canvasX) / (canvasW / c.width())), 0, c.width() - 1);
            gy = Math.clamp((int) ((my - canvasY) / (canvasH / c.height())), 0, c.height() - 1);
        }
        if (c == null) return false;

        if (button == 1) {
            c.pushUndo();
            c.paintBrush(gx, gy, brushSize, 0, activeSymmetry());
            lastPx = gx;
            lastPy = gy;
            dragKind = DragKind.ERASE;
            syncActiveCanvas(false);
            return true;
        }
        if (button != 0) return false;

        switch (tool) {
            case BRUSH -> {
                int col = currentColor();
                c.pushUndo();
                c.paintBrush(gx, gy, brushSize, col, activeSymmetry());
                recordRecentColor(col);
                lastPx = gx;
                lastPy = gy;
                dragKind = DragKind.PAINT;
                syncActiveCanvas(false);
            }
            case ERASER -> {
                c.pushUndo();
                c.paintBrush(gx, gy, brushSize, 0, activeSymmetry());
                lastPx = gx;
                lastPy = gy;
                dragKind = DragKind.ERASE;
                syncActiveCanvas(false);
            }
            case FILL -> {
                int col = currentColor();
                c.floodFill(gx, gy, col);
                recordRecentColor(col);
                syncActiveCanvas(true);
            }
            case LINE -> {
                if (drawStrip) {
                    int col = currentColor();
                    c.pushUndo();
                    c.paintBrush(gx, gy, brushSize, col, activeSymmetry());
                    recordRecentColor(col);
                    syncActiveCanvas(false);
                } else {
                    lineStartX = lineEndX = gx;
                    lineStartY = lineEndY = gy;
                    dragKind = DragKind.LINE;
                }
            }
            case PICKER -> {
                int picked = c.get(gx, gy);
                setColorFromArgb(picked);
                recordRecentColor(picked);
                tool = Tool.BRUSH;
                notifyUser("Цвет взят пипеткой", true);
            }
            case PAN -> startPan(mx, my);
        }
        return true;
    }

    private boolean handleColorClick(float mx, float my, GuiLayout g) {
        if (inside(mx, my, svX, svY, svW, svH)) {
            dragKind = DragKind.SV;
            updateSv(mx, my);
            return true;
        }
        if (inside(mx, my, hueX, hueY, hueW, hueH)) {
            dragKind = DragKind.HUE;
            updateHue(my);
            return true;
        }
        if (inside(mx, my, alpX, alpY, alpW, alpH)) {
            dragKind = DragKind.ALPHA;
            updateAlpha(my);
            return true;
        }
        if (hexW > 0f && inside(mx, my, hexX, hexY, hexW, hexH)) {
            String hex = String.format(Locale.ROOT, "#%06X", currentRgbOnly());
            GLFW.glfwSetClipboardString(MinecraftClient.getInstance().getWindow().getHandle(), hex);
            notifyUser("Скопировано: " + hex, true);
            return true;
        }
        float sGap = g.scaled(2.5f);
        int cols = 8;
        if (recW > 0f && recH > 0f && inside(mx, my, recX, recY, recW, recH)) {
            float cell = (recW - sGap * (cols - 1)) / cols;
            for (int i = 0; i < recentCount; i++) {
                float sx = recX + i * (cell + sGap);
                if (inside(mx, my, sx, recY, cell, recH)) {
                    setColorFromArgb(recentColors[i]);
                    return true;
                }
            }
        }
        float cell = (swW - sGap * (cols - 1)) / cols;
        for (int i = 0; i < SWATCHES.length; i++) {
            int col = i % cols;
            int row = i / cols;
            float sx = swX + col * (cell + sGap);
            float sy = swY + row * (swRowH + sGap);
            if (inside(mx, my, sx, sy, cell, swRowH)) {
                setColorFromArgb(SWATCHES[i]);
                return true;
            }
        }
        return false;
    }

    public boolean drag(float mx, float my, GuiLayout g) {
        if (mode == Mode.TEXTURES && search.mouseDragged(mx, searchX, g)) return true;
        switch (dragKind) {
            case SV -> { updateSv(mx, my); return true; }
            case HUE -> { updateHue(my); return true; }
            case ALPHA -> { updateAlpha(my); return true; }
            case PAINT, ERASE -> {
                boolean drawStrip = mode == Mode.TEXTURES && stripView && animTexture != null && animTexture.frameCount() > 1;
                PixelCanvas c;
                int gx, gy;
                if (drawStrip) {
                    int fw = animTexture.frameWidth();
                    int fh = animTexture.frameHeight();
                    int totalH = animTexture.stripHeight();
                    gx = Math.clamp((int) ((mx - canvasX) / (canvasW / fw)), 0, fw - 1);
                    int fullY = Math.clamp((int) ((my - canvasY) / (canvasH / totalH)), 0, totalH - 1);
                    int fi = Math.clamp(fullY / fh, 0, animTexture.frameCount() - 1);
                    if (fi != animTexture.activeIndex()) {
                        animTexture.setActiveIndex(fi);
                        lastPx = lastPy = -1;
                    }
                    gy = fullY % fh;
                    c = animTexture.active();
                } else {
                    c = activeCanvas();
                    if (c == null || canvasW <= 0f || canvasH <= 0f) return false;
                    gx = Math.clamp((int) ((mx - canvasX) / (canvasW / c.width())), 0, c.width() - 1);
                    gy = Math.clamp((int) ((my - canvasY) / (canvasH / c.height())), 0, c.height() - 1);
                }
                if (c == null) return false;
                int col = dragKind == DragKind.ERASE ? 0 : currentColor();
                if (lastPx >= 0 && lastPy >= 0) {
                    c.drawBrushLine(lastPx, lastPy, gx, gy, brushSize, col, activeSymmetry());
                } else {
                    c.paintBrush(gx, gy, brushSize, col, activeSymmetry());
                }
                lastPx = gx;
                lastPy = gy;
                syncActiveCanvas(false);
                return true;
            }
            case LINE -> {
                PixelCanvas c = activeCanvas();
                if (c == null || canvasW <= 0f || canvasH <= 0f) return false;
                lineEndX = Math.clamp((int) ((mx - canvasX) / (canvasW / c.width())), 0, c.width() - 1);
                lineEndY = Math.clamp((int) ((my - canvasY) / (canvasH / c.height())), 0, c.height() - 1);
                return true;
            }
            case PAN -> {
                texPanX = panBaseX + (mx - panStartX);
                texPanY = panBaseY + (my - panStartY);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    public boolean scroll(float mx, float my, double vertical, GuiLayout g) {
        if (mode == Mode.TEXTURES && inside(mx, my, listX, listY, listW, listH)) {
            targetListScroll = Math.clamp(targetListScroll + (float) vertical * g.scaled(26f), -listMaxScroll, 0f);
            return true;
        }
        if (mode == Mode.TEXTURES && animBarW > 0f && inside(mx, my, animBarX, animBarY, animBarW, animBarH)) {
            if (animTexture != null && animTexture.frameCount() > 1) {
                animPlaying = false;
                animTexture.stepFrame(vertical > 0 ? -1 : 1);
                markTextureVisualsDirty();
                return true;
            }
        }
        if (mode == Mode.TEXTURES && inside(mx, my, viewX, viewY, viewW, viewH)) {
            float oldZoom = texZoom;
            float factor = vertical > 0 ? 1.25f : 0.8f;
            float nextZoom = Math.clamp(oldZoom * factor, 1f, 16f);
            if (nextZoom <= 1.01f) {
                resetViewTransform();
            } else {
                float cx = stageBoxX + stageBoxW * 0.5f;
                float cy = stageBoxY + stageBoxH * 0.5f;
                float ratio = nextZoom / Math.max(0.01f, oldZoom);
                texPanX = (mx - cx) - ((mx - cx) - texPanX) * ratio;
                texPanY = (my - cy) - ((my - cy) - texPanY) * ratio;
                texZoom = nextZoom;
            }
            return true;
        }
        return false;
    }

    public boolean key(int keyCode, int modifiers) {
        if (mode == Mode.TEXTURES && search.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                search.setFocused(false);
                return true;
            }
            String before = search.query();
            search.keyPressed(keyCode, modifiers);
            if (!before.equals(search.query())) {
                targetListScroll = listScroll = 0f;
                catalogDirty = true;
            }
            return true;
        }
        boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
        boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
        if (ctrl && keyCode == GLFW.GLFW_KEY_F && mode == Mode.TEXTURES) {
            search.selectAll();
            search.setFocused(true);
            return true;
        }
        PixelCanvas c = activeCanvas();
        if (ctrl && keyCode == GLFW.GLFW_KEY_Z && c != null) {
            if (c.undo()) syncActiveCanvas(true);
            return true;
        }
        if (ctrl && keyCode == GLFW.GLFW_KEY_Y && c != null) {
            if (c.redo()) syncActiveCanvas(true);
            return true;
        }
        if (ctrl && keyCode == GLFW.GLFW_KEY_S) {
            if (mode == Mode.CROSSHAIR) {
                CustomCrosshairStore.save();
                notifyUser("Прицел сохранён", true);
            } else if (selectedTexId != null && animTexture != null) {
                if (TextureStudioManager.saveOverride(selectedTexId, animTexture)) {
                    catalogDirty = true;
                    notifyUser(animTexture.isAnimated()
                            ? "Сохранено: " + selectedTexName + ".png + .mcmeta"
                            : "Сохранено: " + selectedTexName + ".png", true);
                }
            }
            return true;
        }
        if (!ctrl) {
            boolean all = mode == Mode.TEXTURES && animTexture != null && animTexture.frameCount() > 1 && (applyAllFrames || shift);
            switch (keyCode) {
                case GLFW.GLFW_KEY_B -> { tool = Tool.BRUSH; return true; }
                case GLFW.GLFW_KEY_E -> { tool = Tool.ERASER; return true; }
                case GLFW.GLFW_KEY_G -> { tool = Tool.FILL; return true; }
                case GLFW.GLFW_KEY_L -> { tool = Tool.LINE; return true; }
                case GLFW.GLFW_KEY_I -> { tool = Tool.PICKER; return true; }
                case GLFW.GLFW_KEY_H -> { if (mode == Mode.TEXTURES) tool = Tool.PAN; return true; }
                case GLFW.GLFW_KEY_M -> { cycleSymmetry(); return true; }
                case GLFW.GLFW_KEY_R -> { if (mode == Mode.TEXTURES) resetViewTransform(); return true; }
                case GLFW.GLFW_KEY_LEFT_BRACKET -> { brushSize = Math.max(1, brushSize - 1); return true; }
                case GLFW.GLFW_KEY_RIGHT_BRACKET -> { brushSize = Math.min(3, brushSize + 1); return true; }
                case GLFW.GLFW_KEY_COMMA -> {
                    if (mode == Mode.TEXTURES && animTexture != null && animTexture.frameCount() > 1) {
                        animPlaying = false;
                        animTexture.stepFrame(-1);
                        markTextureVisualsDirty();
                        return true;
                    }
                }
                case GLFW.GLFW_KEY_PERIOD -> {
                    if (mode == Mode.TEXTURES && animTexture != null && animTexture.frameCount() > 1) {
                        animPlaying = false;
                        animTexture.stepFrame(1);
                        markTextureVisualsDirty();
                        return true;
                    }
                }
                case GLFW.GLFW_KEY_LEFT -> {
                    if (c != null) {
                        applyCanvasOp(all, canvas -> canvas.shift(-1, 0, true));
                        return true;
                    }
                }
                case GLFW.GLFW_KEY_RIGHT -> {
                    if (c != null) {
                        applyCanvasOp(all, canvas -> canvas.shift(1, 0, true));
                        return true;
                    }
                }
                case GLFW.GLFW_KEY_UP -> {
                    if (c != null) {
                        applyCanvasOp(all, canvas -> canvas.shift(0, -1, true));
                        return true;
                    }
                }
                case GLFW.GLFW_KEY_DOWN -> {
                    if (c != null) {
                        applyCanvasOp(all, canvas -> canvas.shift(0, 1, true));
                        return true;
                    }
                }
                default -> {
                }
            }
        }
        return false;
    }

    public boolean typed(char chr) {
        if (mode == Mode.TEXTURES && search.charTyped(chr)) {
            targetListScroll = listScroll = 0f;
            catalogDirty = true;
            return true;
        }
        return false;
    }

    private void recordRecentColor(int argb) {
        if (((argb >>> 24) & 0xFF) == 0) return;
        int idx = -1;
        for (int i = 0; i < recentCount; i++) {
            if (recentColors[i] == argb) {
                idx = i;
                break;
            }
        }
        if (idx == 0) return;
        int limit = idx > 0 ? idx : Math.min(recentCount, recentColors.length - 1);
        for (int i = limit; i > 0; i--) {
            recentColors[i] = recentColors[i - 1];
        }
        recentColors[0] = argb;
        if (idx < 0 && recentCount < recentColors.length) {
            recentCount++;
        }
    }

    private void selectTexture(Identifier id, String shortName, boolean originalOnly) {
        selectedTexId = id;
        selectedTexName = shortName;
        resetViewTransform();
        animPlaying = false;
        stripView = false;
        animTexture = TextureStudioManager.loadTexture(id, originalOnly);
        markTextureVisualsDirty();
    }

    private void markTextureVisualsDirty() {
        previewDirty = true;
        stripDirty = true;
        lastAnimPreviewIdx = -1;
        lastOnionIdx = -1;
    }

    private void refreshCatalogIfNeeded() {
        String q = search.query();
        if (!catalogDirty && texCategory == lastCategory && q.equals(lastQuery)) return;
        catalogDirty = false;
        lastCategory = texCategory;
        lastQuery = q;
        cachedList = TextureStudioManager.entries(texCategory, q);
    }

    private PixelCanvas activeCanvas() {
        if (mode == Mode.CROSSHAIR) return CustomCrosshairStore.canvas();
        return animTexture != null ? animTexture.active() : null;
    }

    private PixelCanvas.Symmetry activeSymmetry() {
        return mode == Mode.CROSSHAIR ? crosshairSym : textureSym;
    }

    private void setActiveSymmetry(PixelCanvas.Symmetry sym) {
        if (mode == Mode.CROSSHAIR) crosshairSym = sym;
        else textureSym = sym;
    }

    private void cycleSymmetry() {
        if (mode == Mode.CROSSHAIR) crosshairSym = crosshairSym.next();
        else textureSym = textureSym.next();
    }

    private void syncActiveCanvas(boolean saveCrosshair) {
        if (mode == Mode.CROSSHAIR) {
            if (saveCrosshair) CustomCrosshairStore.save();
            else CustomCrosshairStore.upload();
        } else if (animTexture != null) {
            markTextureVisualsDirty();
            TextureStudioManager.uploadPreview(animTexture.active());
            if (stripView && animTexture.frameCount() > 1) {
                stripDirty = false;
                TextureStudioManager.uploadStrip(animTexture);
            }
        }
    }

    private void updateSv(float mx, float my) {
        sat = Math.clamp((mx - svX) / Math.max(1f, svW), 0f, 1f);
        val = 1f - Math.clamp((my - svY) / Math.max(1f, svH), 0f, 1f);
    }

    private void updateHue(float my) {
        hue = Math.clamp((my - hueY) / Math.max(1f, hueH), 0f, 0.9999f);
    }

    private void updateAlpha(float my) {
        alphaVal = 1f - Math.clamp((my - alpY) / Math.max(1f, alpH), 0f, 1f);
    }

    private int currentRgbOnly() {
        return Color.HSBtoRGB(hue, sat, val) & 0x00FFFFFF;
    }

    private int currentColor() {
        int a = Math.clamp(Math.round(alphaVal * 255f), 0, 255);
        return (a << 24) | currentRgbOnly();
    }

    private void setColorFromArgb(int argb) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        alphaVal = a / 255f;
        if (a > 0) {
            float[] hsb = Color.RGBtoHSB(r, g, b, null);
            hue = hsb[0];
            sat = hsb[1];
            val = hsb[2];
        }
    }

    private static boolean spaceDown() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null) return false;
        return GLFW.glfwGetKey(mc.getWindow().getHandle(), GLFW.GLFW_KEY_SPACE) == GLFW.GLFW_PRESS;
    }

    private static boolean shiftDown() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null) return false;
        long h = mc.getWindow().getHandle();
        return GLFW.glfwGetKey(h, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(h, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
    }

    private void drawSegmentedTab(String label, float x, float y, float w, float h, boolean active,
                                  float mx, float my, int baseA, GuiLayout g) {
        boolean hov = inside(mx, my, x, y, w, h);
        if (active) {
            Ui.selection(x, y, w, h, g.radiusChip, baseA);
            Ui.hairline(x, y, w, h, g.radiusChip, UiTheme.line(baseA));
        } else if (hov) {
            Ui.hover(x, y, w, h, g.radiusChip, baseA, 0.85f);
        }
        int tc = active ? UiTheme.text(baseA)
                : UiTheme.mix(UiTheme.textFaint(baseA), UiTheme.text(baseA), hov ? 0.9f : 0.3f);
        Ui.titleCenteredRow(label, x, y, w, h, g.scaled(5.3f), tc);
    }

    private void drawSoftBtn(String label, float x, float y, float w, float h, boolean selected,
                             float mx, float my, int baseA, GuiLayout g, String tip) {
        boolean hov = inside(mx, my, x, y, w, h);
        if (selected) {
            Ui.selection(x, y, w, h, g.radiusChip, baseA);
            Ui.hairline(x, y, w, h, g.radiusChip, UiTheme.line(baseA));
        } else {
            Ui.chip(x, y, w, h, g.radiusChip, (int) (baseA * 0.78f), 0f);
            if (hov) Ui.hover(x, y, w, h, g.radiusChip, baseA, 0.95f);
        }
        int tc = selected ? UiTheme.text(baseA)
                : UiTheme.mix(UiTheme.textDim(baseA), UiTheme.text(baseA), hov ? 1f : 0.35f);
        Ui.titleCenteredRow(label, x, y, w, h, g.scaled(4.9f), tc);
        if (hov && tip != null) ClickGui.INSTANCE.setTooltip(tip);
    }

    private void drawPrimaryBtn(String label, float x, float y, float w, float h, boolean goodTone,
                                float mx, float my, int baseA, GuiLayout g, String tip) {
        boolean hov = inside(mx, my, x, y, w, h);
        if (goodTone) {
            Ui.fill(x, y, w, h, g.radiusChip, UiTheme.good((int) (baseA * (hov ? 0.28f : 0.18f))));
            Ui.hairline(x, y, w, h, g.radiusChip, UiTheme.good((int) (baseA * 0.55f)));
            Ui.titleCenteredRow(label, x, y, w, h, g.scaled(5.3f), UiTheme.good(baseA));
        } else {
            Ui.fill(x, y, w, h, g.radiusChip, hov ? UiTheme.accentLift(baseA) : UiTheme.accent(baseA));
            Ui.titleCenteredRow(label, x, y, w, h, g.scaled(5.3f), UiTheme.onAccent(baseA));
        }
        if (hov && tip != null) ClickGui.INSTANCE.setTooltip(tip);
    }

    private void drawIconBtn(Icon icon, float x, float y, float size, boolean active, boolean muted,
                             float mx, float my, int baseA, GuiLayout g, String tip) {
        boolean hov = inside(mx, my, x, y, size, size);
        int a = muted ? (int) (baseA * 0.45f) : baseA;
        if (active) {
            Ui.selection(x, y, size, size, g.radiusChip, a);
            Ui.hairline(x, y, size, size, g.radiusChip, UiTheme.line(a));
        } else {
            Ui.chip(x, y, size, size, g.radiusChip, (int) (a * 0.78f), 0f);
            if (hov && !muted) Ui.hover(x, y, size, size, g.radiusChip, a, 0.95f);
        }
        int col = active ? UiTheme.text(a) : (hov && !muted ? UiTheme.iconOn(a) : UiTheme.icon(a));
        icon.drawInBox(x, y, size, size, g.iconSm, col);
        if (hov && tip != null) ClickGui.INSTANCE.setTooltip(tip);
    }

    private void drawStudioIconBtn(StudioIcons icon, float x, float y, float w, float h, float iconSize,
                                   boolean active, float mx, float my, int baseA, GuiLayout g, String tip) {
        boolean hov = inside(mx, my, x, y, w, h);
        if (active) {
            Ui.selection(x, y, w, h, g.radiusChip, baseA);
            Ui.hairline(x, y, w, h, g.radiusChip, UiTheme.line(baseA));
        } else {
            Ui.chip(x, y, w, h, g.radiusChip, (int) (baseA * 0.78f), 0f);
            if (hov) Ui.hover(x, y, w, h, g.radiusChip, baseA, 0.95f);
        }
        int col = active ? UiTheme.text(baseA) : (hov ? UiTheme.iconOn(baseA) : UiTheme.icon(baseA));
        Render2D.flushRects();
        icon.drawInBox(x, y, w, h, iconSize, col);
        Render2D.flushTextures();
        if (hov && tip != null) ClickGui.INSTANCE.setTooltip(tip);
    }

    private void notifyUser(String msg, boolean good) {
        if (notifier != null) notifier.accept(msg, good);
    }

    private static boolean inside(float mx, float my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
