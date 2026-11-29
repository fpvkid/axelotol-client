package axelotol.screens.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import axelotol.AxelotolClient;
import axelotol.modules.impl.render.Hud;
import axelotol.util.render.icon.Icon;
import axelotol.util.config.impl.drag.DragConfig;
import axelotol.util.lang.LangDict;
import axelotol.util.lang.Language;
import axelotol.util.render.Render2D;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Drag {

    private static final Set<String> SKIP_FRAME = Set.of("Notifications", "StatusBar");

    private static final float SNAP_RADIUS = 4f;
    private static final float EDGE_PAD = 2f;
    private static final float FRAME_INSET = 2f;
    private static final float BADGE_H = HudKit.BADGE_H;
    private static final float BADGE_GAP = 2.5f;

    private static HudElement dragging;
    private static int grabDX;
    private static int grabDY;

    private static float targetGuideX = Float.NaN;
    private static float renderGuideX = Float.NaN;
    private static float guideVAlpha;
    private static float guideVProgress;
    private static float guideOriginY;
    private static float targetGuideY = Float.NaN;
    private static float renderGuideY = Float.NaN;
    private static float guideHAlpha;
    private static float guideHProgress;
    private static float guideOriginX;
    private static float dragGlow;
    private static float hintReveal;
    private static float dragMinX = Float.NaN, dragMinY = Float.NaN;
    private static float dragMaxX = Float.NaN, dragMaxY = Float.NaN;
    private static final Map<String, Float> hoverAlpha = new HashMap<>();

    private static final HudSettingsPopup POPUP = new HudSettingsPopup();

    private static final Map<String, Float> badgeWidth = new HashMap<>();

    private static Hud cachedHud;
    private static long lastHudCheck;

    private static String hintText;
    private static Language hintLang;
    private static float hintWidth;

    private static String activeLabel;
    private static Anchor activeAnchor;
    private static String activeName;
    private static float activeWidth;

    private Drag() {}

    public static HudSettingsPopup popup() {
        return POPUP;
    }

    private static Hud hud() {
        long now = System.currentTimeMillis();
        if (cachedHud == null || now - lastHudCheck > 5000L) {
            cachedHud = Hud.getInstance();
            lastHudCheck = now;
        }
        return cachedHud;
    }

    public static void renderElements(DrawContext context, int mouseX, int mouseY, float delta,
                                      boolean chatScreen) {
        HudManager manager = manager();
        if (manager == null) return;

        Hud hud = hud();
        if (hud == null || !hud.isState()) return;

        if (chatScreen) NotificationCenter.get().chatHint();
        else NotificationCenter.get().dismissChatHint();

        if (!chatScreen) {
            if (dragging != null) commit();
            if (POPUP.isVisible()) POPUP.close();
        }

        boolean ownOverlay = !Render2D.isInOverlayMode();
        if (ownOverlay) Render2D.beginOverlay();
        manager.render(context, delta, mouseX, mouseY);
        if (ownOverlay) Render2D.endOverlay();
    }

    public static void renderDragOverlay(DrawContext context, int mouseX, int mouseY, float delta) {
        HudManager manager = manager();
        if (manager == null) return;

        Hud hud = hud();
        if (hud == null || !hud.isState()) return;

        float dt = Math.min(0.05f, delta * 0.05f + 0.016f);

        boolean ownOverlay = !Render2D.isInOverlayMode();
        if (ownOverlay) Render2D.beginOverlay();

        if (dragging != null) {
            snap(manager, dragging, mouseX - grabDX, mouseY - grabDY, dt);
        } else {
            targetGuideX = Float.NaN;
            targetGuideY = Float.NaN;
            guideVProgress = Ease.damp(guideVProgress, 0f, dt, 14f);
            guideHProgress = Ease.damp(guideHProgress, 0f, dt, 14f);
            guideVAlpha = Ease.damp(guideVAlpha, 0f, dt, 14f);
            guideHAlpha = Ease.damp(guideHAlpha, 0f, dt, 14f);
            if (guideVAlpha < 0.005f) renderGuideX = Float.NaN;
            if (guideHAlpha < 0.005f) renderGuideY = Float.NaN;
            if (guideVAlpha < 0.005f && guideHAlpha < 0.005f) {
                dragMinX = Float.NaN;
                dragMinY = Float.NaN;
                dragMaxX = Float.NaN;
                dragMaxY = Float.NaN;
            }
        }

        dragGlow = Ease.damp(dragGlow, dragging != null ? 1f : 0f, dt, 15f);

        renderGuides();

        boolean chat = MinecraftClient.getInstance().currentScreen instanceof ChatScreen;
        for (HudElement element : manager.getInteractionElements()) {
            String key = element.getName();
            if (SKIP_FRAME.contains(key)) continue;
            if (!chat && !element.visible()) continue;

            boolean hovered = element != dragging && hovered(element, mouseX, mouseY);
            Float previous = hoverAlpha.get(key);
            if (previous == null && !hovered) continue;
            float amount = Ease.damp(previous == null ? 0f : previous, hovered ? 1f : 0f, dt, 18f);
            if (amount < 0.004f) {
                hoverAlpha.remove(key);
                continue;
            }
            hoverAlpha.put(key, amount);
            frame(element, amount, false);
        }

        if (dragging != null && dragGlow > 0.004f) {
            frame(dragging, Math.min(1f, dragGlow * 1.2f), true);
        }

        hintReveal = Ease.damp(hintReveal, 1f, dt, 10f);
        hint(manager);

        POPUP.render(context, mouseX, mouseY);
        if (ownOverlay) Render2D.endOverlay();
    }

    private static float[][] collectObstacleBoxes() {
        HudManager manager = manager();
        List<HudElement> elements = manager != null ? manager.getInteractionElements() : List.of();
        List<float[]> list = new ArrayList<>(elements.size() + 2);
        float pad = 2f;

        if (dragging != null && !Float.isNaN(dragMinX)) {
            list.add(new float[] { dragMinX - pad, dragMinY - pad, dragMaxX + pad, dragMaxY + pad });
            if (activeLabel != null) {
                float bx = Math.max(2f, dragMinX - FRAME_INSET);
                float by = (dragMinY - FRAME_INSET) - BADGE_H - BADGE_GAP;
                if (by >= 2f) {
                    list.add(new float[] { bx - pad, by - pad, bx + activeWidth + pad, by + BADGE_H + pad });
                }
            }
        }

        for (HudElement el : elements) {
            if (el == dragging || SKIP_FRAME.contains(el.getName()) || !el.visible()) continue;
            float w = el.getWidth();
            float h = el.getHeight();
            if (w <= 0f || h <= 0f) continue;
            float ex = el.getX() - FRAME_INSET - pad;
            float ey = el.getY() - FRAME_INSET - pad;
            list.add(new float[] { ex, ey, ex + w + (FRAME_INSET + pad) * 2f, ey + h + (FRAME_INSET + pad) * 2f });
        }
        return list.toArray(new float[list.size()][]);
    }

    private static int cutInterval(float[] segs, int count, float cut0, float cut1) {
        int write = 0;
        float[] temp = new float[segs.length + 8];
        for (int i = 0; i < count; i += 2) {
            float a = segs[i];
            float b = segs[i + 1];
            if (cut1 <= a || cut0 >= b) {
                temp[write++] = a;
                temp[write++] = b;
            } else {
                if (cut0 > a) {
                    temp[write++] = a;
                    temp[write++] = cut0;
                }
                if (cut1 < b) {
                    temp[write++] = cut1;
                    temp[write++] = b;
                }
            }
        }
        System.arraycopy(temp, 0, segs, 0, write);
        return write;
    }

    private static void drawHLine(float x0, float x1, float y, float[][] boxes, int boxCount, int col) {
        if (x1 <= x0) return;
        float[] segs = new float[128];
        segs[0] = x0;
        segs[1] = x1;
        int count = 2;
        for (int i = 0; i < boxCount; i++) {
            float[] b = boxes[i];
            if (y >= b[1] && y <= b[3]) {
                count = cutInterval(segs, count, b[0], b[2]);
                if (count == 0) return;
            }
        }
        for (int i = 0; i < count; i += 2) {
            float a = segs[i], b = segs[i + 1];
            if (b - a > 0.5f) Render2D.rect(a, y - 0.5f, b - a, 1.0f, col);
        }
    }

    private static void drawVLine(float x, float y0, float y1, float[][] boxes, int boxCount, int col) {
        if (y1 <= y0) return;
        float[] segs = new float[128];
        segs[0] = y0;
        segs[1] = y1;
        int count = 2;
        for (int i = 0; i < boxCount; i++) {
            float[] b = boxes[i];
            if (x >= b[0] && x <= b[2]) {
                count = cutInterval(segs, count, b[1], b[3]);
                if (count == 0) return;
            }
        }
        for (int i = 0; i < count; i += 2) {
            float a = segs[i], b = segs[i + 1];
            if (b - a > 0.5f) Render2D.rect(x - 0.5f, a, 1.0f, b - a, col);
        }
    }

    private static void hint(HudManager manager) {
        float anim = Ease.outCubic(hintReveal);
        if (anim <= 0.01f) return;

        int sw = Render2D.getFixedScaledWidth();
        int sh = Render2D.getFixedScaledHeight();
        int alpha = (int) (255 * anim * 0.94f);

        Language language = Language.active();
        if (hintText == null || hintLang != language) {
            hintLang = language;
            hintText = LangDict.tr("ЛКМ перенос · ПКМ настройки · колесо меняет значение");
            hintWidth = HudKit.capsuleWidth(Icon.DRAG, hintText);
        }
        float x = (sw - hintWidth) / 2f;
        float y = sh - 16f;
        List<HudElement> elements = manager.getInteractionElements();
        for (int pass = 0; pass < elements.size(); pass++) {
            float prev = y;
            for (HudElement element : elements) {
                float ex = element instanceof AbstractHudElement own ? own.shownX() : element.getX();
                float ey = element instanceof AbstractHudElement own ? own.shownY() : element.getY();
                if (ex < x + hintWidth + 4f && ex + element.getWidth() > x - 4f
                        && ey < y + BADGE_H + 4f && ey + element.getHeight() > y - 4f) y = ey - BADGE_H - 4f;
            }
            if (y == prev) break;
        }
        if (y < 4f) return;
        HudKit.capsule(x, y, Icon.DRAG, hintText, alpha);
    }

    private static void frame(HudElement element, float strength, boolean active) {
        float x = (element instanceof AbstractHudElement own ? own.shownX() : element.getX()) - FRAME_INSET;
        float y = (element instanceof AbstractHudElement own ? own.shownY() : element.getY()) - FRAME_INSET;
        float w = element.getWidth() + FRAME_INSET * 2f;
        float h = element.getHeight() + FRAME_INSET * 2f;
        if (w <= 0f || h <= 0f) return;

        int alpha = (int) (255 * Ease.outCubic(Math.min(1f, strength)));
        Ui.hairline(x, y, w, h, element.getRoundingRadius() * element.scale(),
                active ? UiTheme.accent(HudKit.fade(alpha, 0.6f)) : UiTheme.line(alpha));
        badge(element, x, y, alpha, active);
    }

    private static void badge(HudElement element, float frameX, float frameY, int alpha, boolean active) {
        String label;
        float w;
        if (active) {
            Anchor anchor = element.anchor();
            String name = element.getDisplayName();
            if (activeLabel == null || anchor != activeAnchor || !name.equals(activeName)) {
                activeAnchor = anchor;
                activeName = name;
                activeLabel = name + " · " + zoneName(anchor);
                activeWidth = Ui.textWidth(activeLabel, HudKit.LABEL) + HudKit.PAD * 2f;
            }
            label = activeLabel;
            w = activeWidth;
        } else {
            label = element.getDisplayName();
            Float hit = badgeWidth.get(label);
            if (hit == null) {
                if (badgeWidth.size() >= 128) badgeWidth.clear();
                hit = Ui.textWidth(label, HudKit.LABEL) + HudKit.PAD * 2f;
                badgeWidth.put(label, hit);
            }
            w = hit;
        }

        float x = Math.max(2f, frameX);
        float y = frameY - BADGE_H - BADGE_GAP;
        if (y < 2f) y = frameY + BADGE_H * 0.2f;

        int badgeAlpha = HudKit.fade(alpha, active ? 1f : 0.9f);
        Ui.softShadow(x, y, w, BADGE_H, HudKit.R_SM, HudKit.fade(badgeAlpha, 0.5f), 1.1f);
        HudKit.chip(x, y, w, BADGE_H, badgeAlpha, active ? 0.7f : 0.2f);
        Ui.textCenteredRow(label, x, y, w, BADGE_H, HudKit.LABEL,
                active ? UiTheme.accentLift(badgeAlpha) : UiTheme.text(badgeAlpha));
    }

    private static String zoneName(Anchor anchor) {
        return LangDict.tr(switch (anchor) {
            case TOP_LEFT -> "верх-лево";
            case TOP -> "верх";
            case TOP_RIGHT -> "верх-право";
            case LEFT -> "лево";
            case CENTER -> "центр";
            case RIGHT -> "право";
            case BOTTOM_LEFT -> "низ-лево";
            case BOTTOM -> "низ";
            case BOTTOM_RIGHT -> "низ-право";
        });
    }

    private static void snap(HudManager manager, HudElement self, int tx, int ty, float dt) {
        int sw = Render2D.getFixedScaledWidth();
        int sh = Render2D.getFixedScaledHeight();

        int w = self.getWidth();
        int h = self.getHeight();

        float bestDX = Float.MAX_VALUE;
        float bestDY = Float.MAX_VALUE;
        float snapX = tx;
        float snapY = ty;
        float guideX = Float.NaN;
        float guideY = Float.NaN;

        boolean chat = MinecraftClient.getInstance().currentScreen instanceof ChatScreen;
        for (HudElement element : manager.getInteractionElements()) {
            if (element == self) continue;
            if (!chat && !element.visible()) continue;
            float ex = element.getX();
            float ey = element.getY();
            float ew = element.getWidth();
            float eh = element.getHeight();

            float d = Math.abs(ex - tx);
            if (d < bestDX && d < SNAP_RADIUS) { bestDX = d; snapX = ex; guideX = ex; }
            d = Math.abs((ex + ew) - (tx + w));
            if (d < bestDX && d < SNAP_RADIUS) { bestDX = d; snapX = ex + ew - w; guideX = ex + ew; }
            d = Math.abs((ex + ew / 2f) - (tx + w / 2f));
            if (d < bestDX && d < SNAP_RADIUS) { bestDX = d; snapX = ex + ew / 2f - w / 2f; guideX = ex + ew / 2f; }
            d = Math.abs((ex + ew) - tx);
            if (d < bestDX && d < SNAP_RADIUS) { bestDX = d; snapX = ex + ew; guideX = ex + ew; }
            d = Math.abs(ex - (tx + w));
            if (d < bestDX && d < SNAP_RADIUS) { bestDX = d; snapX = ex - w; guideX = ex; }

            d = Math.abs(ey - ty);
            if (d < bestDY && d < SNAP_RADIUS) { bestDY = d; snapY = ey; guideY = ey; }
            d = Math.abs((ey + eh) - (ty + h));
            if (d < bestDY && d < SNAP_RADIUS) { bestDY = d; snapY = ey + eh - h; guideY = ey + eh; }
            d = Math.abs((ey + eh / 2f) - (ty + h / 2f));
            if (d < bestDY && d < SNAP_RADIUS) { bestDY = d; snapY = ey + eh / 2f - h / 2f; guideY = ey + eh / 2f; }
            d = Math.abs((ey + eh) - ty);
            if (d < bestDY && d < SNAP_RADIUS) { bestDY = d; snapY = ey + eh; guideY = ey + eh; }
            d = Math.abs(ey - (ty + h));
            if (d < bestDY && d < SNAP_RADIUS) { bestDY = d; snapY = ey - h; guideY = ey; }
        }

        float d = Math.abs(EDGE_PAD - tx);
        if (d < bestDX && d < SNAP_RADIUS) { bestDX = d; snapX = EDGE_PAD; guideX = EDGE_PAD; }
        d = Math.abs((sw - EDGE_PAD) - (tx + w));
        if (d < bestDX && d < SNAP_RADIUS) { bestDX = d; snapX = sw - EDGE_PAD - w; guideX = sw - EDGE_PAD; }
        d = Math.abs((sw / 2f) - (tx + w / 2f));
        if (d < bestDX && d < SNAP_RADIUS) { bestDX = d; snapX = sw / 2f - w / 2f; guideX = sw / 2f; }

        d = Math.abs(EDGE_PAD - ty);
        if (d < bestDY && d < SNAP_RADIUS) { bestDY = d; snapY = EDGE_PAD; guideY = EDGE_PAD; }
        d = Math.abs((sh - EDGE_PAD) - (ty + h));
        if (d < bestDY && d < SNAP_RADIUS) { bestDY = d; snapY = sh - EDGE_PAD - h; guideY = sh - EDGE_PAD; }
        d = Math.abs((sh / 2f) - (ty + h / 2f));
        if (d < bestDY && d < SNAP_RADIUS) { bestDY = d; snapY = sh / 2f - h / 2f; guideY = sh / 2f; }

        self.setX((int) snapX);
        self.setY((int) snapY);

        dragMinX = snapX;
        dragMinY = snapY;
        dragMaxX = snapX + w;
        dragMaxY = snapY + h;

        float cy = snapY + h * 0.5f;
        float cx = snapX + w * 0.5f;

        if (!Float.isNaN(guideX)) {
            if (Float.isNaN(renderGuideX)) {
                renderGuideX = guideX;
                guideVProgress = 0f;
            }
            targetGuideX = guideX;
            guideOriginY = cy;
            renderGuideX = Ease.damp(renderGuideX, guideX, dt, 32f);
            guideVProgress = Ease.damp(guideVProgress, 1f, dt, 10f);
            guideVAlpha = 1f;
        } else {
            targetGuideX = Float.NaN;
            guideVProgress = Ease.damp(guideVProgress, 0f, dt, 12f);
            guideVAlpha = Ease.damp(guideVAlpha, 0f, dt, 16f);
            if (guideVAlpha < 0.005f) renderGuideX = Float.NaN;
        }

        if (!Float.isNaN(guideY)) {
            if (Float.isNaN(renderGuideY)) {
                renderGuideY = guideY;
                guideHProgress = 0f;
            }
            targetGuideY = guideY;
            guideOriginX = cx;
            renderGuideY = Ease.damp(renderGuideY, guideY, dt, 32f);
            guideHProgress = Ease.damp(guideHProgress, 1f, dt, 10f);
            guideHAlpha = 1f;
        } else {
            targetGuideY = Float.NaN;
            guideHProgress = Ease.damp(guideHProgress, 0f, dt, 12f);
            guideHAlpha = Ease.damp(guideHAlpha, 0f, dt, 16f);
            if (guideHAlpha < 0.005f) renderGuideY = Float.NaN;
        }

        self.anchor(Anchor.nearest(snapX, snapY, w, h, sw, sh));
    }

    private static int white(float a) {
        int alpha = (int) (Math.clamp(a, 0f, 1f) * 255f);
        return (alpha << 24) | 0x00FFFFFF;
    }

    private static void renderGuides() {
        int sw = Render2D.getFixedScaledWidth();
        int sh = Render2D.getFixedScaledHeight();
        float[][] boxes = null;
        int boxCount = 0;

        if (guideVAlpha > 0.005f && !Float.isNaN(renderGuideX)) {
            float progress = Ease.outCubic(guideVProgress);
            if (progress > 0.002f) {
                boxes = collectObstacleBoxes();
                boxCount = boxes.length;
                float gx = renderGuideX;
                float cy = guideOriginY;
                float yTop = cy - cy * progress;
                float yBottom = cy + (sh - cy) * progress;
                int col = white(guideVAlpha);
                drawVLine(gx, yTop, yBottom, boxes, boxCount, col);
            }
        }

        if (guideHAlpha > 0.005f && !Float.isNaN(renderGuideY)) {
            float progress = Ease.outCubic(guideHProgress);
            if (progress > 0.002f) {
                if (boxes == null) {
                    boxes = collectObstacleBoxes();
                    boxCount = boxes.length;
                }
                float gy = renderGuideY;
                float cx = guideOriginX;
                float xLeft = cx - cx * progress;
                float xRight = cx + (sw - cx) * progress;
                int col = white(guideHAlpha);
                drawHLine(xLeft, xRight, gy, boxes, boxCount, col);
            }
        }
    }

    public static void onMouseClick(Click click) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!(client.currentScreen instanceof ChatScreen)) return;

        HudManager manager = manager();
        if (manager == null) return;

        if (POPUP.isVisible() && POPUP.mouseClicked(click.x(), click.y(), click.button())) return;

        if (click.button() == 0) {
            HudElement element = manager.getElementAt(click.x(), click.y());
            if (element != null && element.draggable()) {
                dragging = element;
                grabDX = (int) click.x() - element.getX();
                grabDY = (int) click.y() - element.getY();
            }
        } else if (click.button() == 1) {
            HudElement element = manager.getElementAt(click.x(), click.y());
            if (element != null && (element.draggable() || !element.getSettings().isEmpty())) {
                POPUP.open(element, (float) click.x() + 5f, (float) click.y() + 5f);
            } else if (POPUP.isVisible()) {
                POPUP.close();
            }
        }
    }

    public static void onMouseRelease(Click click) {
        if (click.button() == 0) POPUP.mouseReleased();
        if (click.button() == 0 && dragging != null) commit();
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.currentScreen instanceof ChatScreen) {
            HudManager manager = manager();
            if (manager != null) manager.mouseReleased(click.x(), click.y(), click.button());
        }
    }

    public static void onMouseDragged(Click click, double deltaX, double deltaY) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!(client.currentScreen instanceof ChatScreen)) return;
        if (click.button() == 0 && POPUP.mouseDragged(click.x(), click.y())) return;
        HudManager manager = manager();
        if (manager != null) {
            manager.mouseDragged(click.x(), click.y(), click.button(), deltaX, deltaY);
        }
    }

    public static boolean onMouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!(client.currentScreen instanceof ChatScreen)) return false;
        return POPUP.mouseScrolled(mouseX, mouseY, vertical);
    }

    public static void resetDragging() {
        if (dragging != null) commit();
        POPUP.close();
        guideVAlpha = 0f;
        guideHAlpha = 0f;
        guideVProgress = 0f;
        guideHProgress = 0f;
        renderGuideX = Float.NaN;
        renderGuideY = Float.NaN;
        targetGuideX = Float.NaN;
        targetGuideY = Float.NaN;
        dragMinX = Float.NaN;
        dragMinY = Float.NaN;
        dragMaxX = Float.NaN;
        dragMaxY = Float.NaN;
        dragGlow = 0f;
        hintReveal = 0f;
        hoverAlpha.clear();
    }

    public static boolean isDragging() {
        return dragging != null;
    }

    static boolean held(HudElement element) {
        return dragging == element;
    }

    public static void tick() {
        HudManager manager = manager();
        if (manager != null) manager.tick();
    }

    private static void commit() {
        HudElement element = dragging;
        int sw = Render2D.getFixedScaledWidth();
        int sh = Render2D.getFixedScaledHeight();
        element.anchor(Anchor.nearest(element.getX(), element.getY(), element.getWidth(), element.getHeight(), sw, sh));
        saveLayout();
        dragging = null;
    }

    public static void saveLayout() {
        DragConfig.getInstance().markDirty();
    }

    private static boolean hovered(HudElement element, double mouseX, double mouseY) {
        return mouseX >= element.getX() && mouseX <= element.getX() + element.getWidth()
                && mouseY >= element.getY() && mouseY <= element.getY() + element.getHeight();
    }

    private static HudManager manager() {
        AxelotolClient client = AxelotolClient.getInstance();
        if (client == null || client.getCore() == null) return null;
        return client.getCore().getHudManager();
    }
}
