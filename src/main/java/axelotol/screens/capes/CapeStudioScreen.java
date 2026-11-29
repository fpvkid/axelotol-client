package axelotol.screens.capes;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.Text;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;
import axelotol.modules.impl.render.Cape;
import axelotol.screens.clickgui.impl.preview.CapePreview;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.screens.clickgui.impl.v2.Zones;
import axelotol.screens.menu.Backdrop;
import axelotol.util.config.ConfigSystem;
import axelotol.util.lang.Lang;
import axelotol.util.render.PreviewHook;
import axelotol.util.render.Render2D;
import axelotol.util.render.studio.CapeArt;
import axelotol.util.render.studio.CustomCapeStore;
import axelotol.util.render.studio.PixelCanvas;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

public final class CapeStudioScreen extends Screen {
    private enum Tool { BRUSH, ERASER, FILL, PICKER }
    private static final Identifier DRAFT = Identifier.of("axelotol", "textures/studio/cape_draft.png");
    private static final Identifier SOURCE = Identifier.of("axelotol", "studio/cape_source");
    private static final AssetInfo.TextureAssetInfo DRAFT_ASSET = new AssetInfo.TextureAssetInfo(Identifier.of("axelotol", "studio/cape_draft"));
    private static final int[] COLORS = {0xFFFFFFFF, 0xFFBBBAC5, 0xFF62616E, 0xFF191A20,
            0xFFB8ACF0, 0xFF8E84CE, 0xFF76A8DA, 0xFF7DD3CA,
            0xFF91BD8C, 0xFFE3D092, 0xFFE8AF88, 0xFFE391A0};
    private static final int[] HUES = {0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000};
    private final Screen parent;
    private final Zones zones = new Zones();
    private final GuiLayout layout = GuiLayout.preview();
    private final PixelCanvas front = new PixelCanvas(CapeArt.W, CapeArt.H);
    private final PixelCanvas back = new PixelCanvas(CapeArt.W, CapeArt.H);
    private final CapePreview preview = new CapePreview(() -> DRAFT_ASSET);
    private NativeImageBackedTexture draftTexture, sourceTexture;
    private BufferedImage source;
    private Tool tool = Tool.BRUSH;
    private boolean reverse, grid = true, dirty, refresh = true, busy, closed, leave, colorFocus;
    private boolean painting, turning, moving, sizing;
    private int brush = 1, color = 0xFFB8ACF0, lastX, lastY;
    private float hue = 0.70f, sat = 0.28f, value = 0.94f, opacity = 1f;
    private String hex = "B8ACF0", message = "";
    private float u = 1f, x, y, w, h, mx, my, cell, cx, cy, cw, ch, rx, ry, rw, rh;
    private float ix, iy, iw, ih, cropX, cropY, cropW, cropH, startX, startY, baseX, baseY, baseW;
    private float svX, svY, svW, svH, hueY, alphaY, colorX, colorY, colorW;
    private int colorDrag;

    public CapeStudioScreen(Screen parent) {
        super(Text.literal(Lang.t("cape.studio")));
        this.parent = parent;
        for (int py = 0; py < CapeArt.H; py++) for (int px = 0; px < CapeArt.W; px++) {
            int c = px < 4 || px >= CapeArt.W - 4 ? 0xFF8E84CE : 0xFF191A20;
            front.setRaw(px, py, c);
            back.setRaw(px, py, c);
        }
    }

    @Override
    protected void init() {
        closed = false;
        CustomCapeStore.load().whenComplete((image, error) -> client.execute(() -> {
            if (closed || dirty || image == null) return;
            load(front, CapeArt.face(image, false));
            load(back, CapeArt.face(image, true));
            refresh = true;
        }));
    }

    private float s(float n) { return n * u; }
    private PixelCanvas canvas() { return reverse ? back : front; }
    private static String label(String key) { return Lang.t("cape." + key); }

    private void layout() {
        float vw = Render2D.getFixedScaledWidth(), vh = Render2D.getFixedScaledHeight();
        u = Math.min(0.82f, Math.min(vw * 0.80f / 690f, vh * 0.86f / 402f));
        w = s(690f);
        h = s(402f);
        x = Ui.snap((vw - w) * 0.5f);
        y = Ui.snap((vh - h) * 0.5f);
        cx = x + s(100f);
        cy = y + s(70f);
        cw = s(364f);
        ch = s(284f);
        cell = Math.min(cw / CapeArt.W, ch / CapeArt.H);
        cx += (cw - cell * CapeArt.W) * 0.5f;
        cy += (ch - cell * CapeArt.H) * 0.5f;
        cw = cell * CapeArt.W;
        ch = cell * CapeArt.H;
        rx = x + s(486f);
        ry = y + s(61f);
        rw = s(184f);
        rh = s(153f);
        svX = rx;
        svY = ry + rh + s(24f);
        svW = rw;
        svH = s(52f);
        hueY = svY + svH + s(7f);
        alphaY = hueY + s(14f);
        colorX = rx;
        colorY = alphaY + s(18f);
        colorW = rw;
        layout.update(vw, vh);
        layout.s = u;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        layout();
        mx = (float) Render2D.toFixedX(mouseX);
        my = (float) Render2D.toFixedY(mouseY);
        if (refresh) {
            draftTexture = CustomCapeStore.upload(DRAFT, draftTexture, CapeArt.atlas(image(front), image(back)));
            refresh = false;
        }
        Render2D.beginOverlay();
        try {
            Backdrop.get().renderScene(1f, mx, my, delta);
            Ui.softShadow(x, y, w, h, s(Ui.R_XL), 255, s(4f));
            Ui.plate(x, y, w, h, s(Ui.R_XL), 255);
            zones.begin(y, y + h);
            Ui.titleRow(Lang.t("cape.studio"), x + s(18f), y + s(14f), s(19f), s(12f), UiTheme.text(255));
            Ui.textRow(label("hint"), x + s(18f), y + s(34f), s(12f), s(7f), UiTheme.textFaint(255));
            button("import", label("import"), x + w - s(202f), y + s(18f), s(104f), s(24f), false);
            button("save", busy ? label("saving") : label("save"), x + w - s(90f), y + s(18f), s(72f), s(24f), true);
            Ui.divider(x + s(18f), y + s(53f), w - s(36f), 255);
            tools();
            Ui.fill(x + s(100f), y + s(61f), s(364f), s(301f), s(Ui.R), UiTheme.insetDeep(255));
            checker(cx, cy, cw, ch);
            float u0 = (reverse ? 12f : 1f) / 64f, u1 = u0 + 10f / 64f;
            Render2D.texture(DRAFT, cx, cy, cw, ch, u0, 1f / 32f, u1, 17f / 32f, UiTheme.sheen(255));
            if (grid && cell >= s(3f)) {
                for (int i = 1; i < CapeArt.W; i++) Ui.fill(cx + i * cell, cy, 0.25f, ch, 0f, UiTheme.sheen(28));
                for (int i = 1; i < CapeArt.H; i++) Ui.fill(cx, cy + i * cell, cw, 0.25f, 0f, UiTheme.sheen(28));
            }
            if (Ui.hit(mx, my, cx, cy, cw, ch) && source == null && !leave) {
                int px = pixelX(mx), py = pixelY(my);
                Ui.hairline(cx + px * cell, cy + py * cell, cell, cell, 0f, UiTheme.sheen(180));
            }
            Ui.textRow(label("preview"), rx, y + s(43f), s(16f), s(7f), UiTheme.textFaint(255));
            PreviewHook.mark("Плащи");
            preview.render(context, Cape.getInstance(), rx, ry, rw, rh, mx, my, 255, layout);
            colors();
            Ui.divider(x + s(18f), y + h - s(31f), w - s(36f), 255);
            Ui.textClipRow(busy ? label("working") : message.isEmpty() ? label("keys") : message,
                    x + s(18f), y + h - s(25f), s(18f), w - s(120f), s(6.5f), UiTheme.textFaint(255));
            button("back", label("back"), x + w - s(88f), y + h - s(26f), s(70f), s(20f), false);
            if (source != null) crop();
            if (leave) leaveSheet();
        } finally {
            Render2D.endOverlay();
        }
    }

    private void tools() {
        float tx = x + s(14f), ty = y + s(65f), tw = s(74f);
        for (Tool item : Tool.values()) {
            button("tool", item.ordinal(), label(item.name().toLowerCase(java.util.Locale.ROOT)), tx, ty, tw, s(25f), item == tool);
            ty += s(27f);
        }
        Ui.textRow(label("size"), tx + s(3f), ty + s(9f), s(14f), s(7f), UiTheme.textFaint(255));
        button("smaller", "−", tx, ty + s(28f), s(22f), s(22f), false);
        Ui.textCenteredRow(Integer.toString(brush), tx + s(23f), ty + s(28f), s(28f), s(22f), s(8f), UiTheme.text(255));
        button("larger", "+", tx + s(52f), ty + s(28f), s(22f), s(22f), false);
        ty += s(55f);
        button("side", 0, label("front"), tx, ty, tw, s(24f), !reverse);
        button("side", 1, label("reverse"), tx, ty + s(28f), tw, s(24f), reverse);
        button("copy", label("copy"), tx, ty + s(60f), tw, s(24f), false);
        button("grid", label("grid"), tx, ty + s(88f), tw, s(24f), grid);
        button("undo", label("undo"), tx, ty + s(116f), s(35f), s(22f), false);
        button("redo", label("redo"), tx + s(39f), ty + s(116f), s(35f), s(22f), false);
    }

    private void colors() {
        Ui.textRow(label("color"), rx, svY - s(19f), s(15f), s(7f), UiTheme.textFaint(255));
        int hueColor = Color.HSBtoRGB(hue, 1f, 1f);
        Render2D.gradientRect(svX, svY, svW, svH, 0xFFFFFFFF, hueColor, 0xFFFFFFFF, hueColor, 0f);
        Ui.gradientV(svX, svY, svW, svH, 0f, 0x00000000, 0xFF000000);
        Ui.hairline(svX + sat * svW - s(2.5f), svY + (1f - value) * svH - s(2.5f), s(5f), s(5f), 0f, UiTheme.sheen(255));
        for (int i = 0; i < 6; i++) Render2D.gradientRect(svX + svW * i / 6f, hueY, svW / 6f, s(7f), HUES[i], HUES[i + 1], HUES[i], HUES[i + 1], 0f);
        Ui.fill(svX + hue * svW - s(1f), hueY - s(1f), s(2f), s(9f), 0f, UiTheme.sheen(255));
        checker(svX, alphaY, svW, s(7f));
        Render2D.gradientRect(svX, alphaY, svW, s(7f), color & 0xFFFFFF, color | 0xFF000000, color & 0xFFFFFF, color | 0xFF000000, 0f);
        Ui.fill(svX + opacity * svW - s(1f), alphaY - s(1f), s(2f), s(9f), 0f, UiTheme.sheen(255));
        Ui.field(colorX, colorY, colorW, s(20f), s(Ui.R), 255, colorFocus ? 1f : 0f, Ui.hit(mx, my, colorX, colorY, colorW, s(20f)));
        Ui.textRow("# " + hex, colorX + s(7f), colorY, s(20f), s(7f), UiTheme.text(255));
        for (int i = 0; i < COLORS.length; i++) {
            float bx = rx + i * (rw / COLORS.length), by = colorY + s(26f), size = rw / COLORS.length - s(2f);
            Ui.fill(bx, by, size, s(12f), s(1f), COLORS[i]);
            if ((color & 0xFFFFFF) == (COLORS[i] & 0xFFFFFF)) Ui.hairline(bx - s(1f), by - s(1f), size + s(2f), s(14f), s(1f), UiTheme.text(255));
            zones.add("swatch", i, bx, by, rw / COLORS.length, s(14f));
        }
    }

    private void button(String id, String text, float bx, float by, float bw, float bh, boolean primary) {
        button(id, 0, text, bx, by, bw, bh, primary);
    }

    private void button(String id, int arg, String text, float bx, float by, float bw, float bh, boolean primary) {
        boolean over = !busy && Ui.hit(mx, my, bx, by, bw, bh);
        boolean action = primary && (id.equals("save") || id.equals("save.exit") || id.equals("crop.apply"));
        int alpha = busy ? 135 : 255;
        if (action) Ui.activeFill(bx, by, bw, bh, s(Ui.R), alpha);
        else Ui.chip(bx, by, bw, bh, s(Ui.R), alpha, 0f);
        if (over) Ui.hover(bx, by, bw, bh, s(Ui.R), alpha, 1f);
        if (primary && !action) Ui.nav(bx, by, bw, bh, s(Ui.R), busy ? 135 : 255);
        Ui.titleCenteredRow(Ui.clipTitle(text, bw - s(6f), s(7f)), bx, by, bw, bh, s(7f), action ? UiTheme.onAccent(255)
                : primary ? UiTheme.accentLift(255) : UiTheme.textDim(255));
        zones.add(id, arg, bx, by, bw, bh);
    }

    private void checker(float bx, float by, float bw, float bh) {
        float step = s(8f);
        for (int py = 0; py * step < bh; py++) for (int px = 0; px * step < bw; px++) {
            Ui.fill(bx + px * step, by + py * step, Math.min(step, bw - px * step), Math.min(step, bh - py * step), 0f,
                    (px + py) % 2 == 0 ? 0xFF202126 : 0xFF28292F);
        }
    }

    private void crop() {
        Ui.fill(x, y, w, h, s(Ui.R_XL), UiTheme.bg(255));
        zones.begin(y, y + h);
        Ui.titleRow(label("crop"), x + s(18f), y + s(15f), s(20f), s(12f), UiTheme.text(255));
        Ui.textRow(label("crop.hint"), x + s(18f), y + s(39f), s(15f), s(7f), UiTheme.textFaint(255));
        float fit = Math.min(s(500f) / source.getWidth(), s(280f) / source.getHeight());
        iw = source.getWidth() * fit;
        ih = source.getHeight() * fit;
        ix = x + (w - iw) * 0.5f;
        iy = y + s(65f) + (s(280f) - ih) * 0.5f;
        Render2D.textureSmooth(SOURCE, ix, iy, iw, ih, UiTheme.sheen(255));
        float bx = ix + cropX * fit, by = iy + cropY * fit, bw = cropW * fit, bh = cropH * fit;
        Ui.fill(ix, iy, iw, by - iy, 0f, UiTheme.shade(160));
        Ui.fill(ix, by + bh, iw, iy + ih - by - bh, 0f, UiTheme.shade(160));
        Ui.fill(ix, by, bx - ix, bh, 0f, UiTheme.shade(160));
        Ui.fill(bx + bw, by, ix + iw - bx - bw, bh, 0f, UiTheme.shade(160));
        Ui.outline(bx, by, bw, bh, 0f, s(1f), UiTheme.sheen(255));
        Ui.fill(bx + bw - s(3f), by + bh - s(3f), s(6f), s(6f), 0f, UiTheme.sheen(255));
        button("crop.cancel", label("cancel"), x + s(190f), y + h - s(38f), s(145f), s(24f), false);
        button("crop.apply", label("crop.apply"), x + s(345f), y + h - s(38f), s(145f), s(24f), true);
    }

    private void leaveSheet() {
        Ui.fill(x, y, w, h, s(Ui.R_XL), UiTheme.shade(190));
        float bx = x + (w - s(330f)) * 0.5f, by = y + (h - s(138f)) * 0.5f;
        Ui.plate(bx, by, s(330f), s(138f), s(Ui.R_LG), 255);
        zones.begin(by, by + s(138f));
        Ui.titleRow(label("unsaved"), bx + s(16f), by + s(14f), s(20f), s(11f), UiTheme.text(255));
        Ui.textRow(label("unsaved.hint"), bx + s(16f), by + s(42f), s(16f), s(7f), UiTheme.textFaint(255));
        button("save.exit", label("save"), bx + s(16f), by + s(74f), s(144f), s(24f), true);
        button("discard", label("discard"), bx + s(170f), by + s(74f), s(144f), s(24f), false);
        button("stay", label("cancel"), bx + s(114f), by + s(106f), s(102f), s(20f), false);
    }

    private int pixelX(float px) { return Math.clamp((int) ((px - cx) / cell), 0, CapeArt.W - 1); }
    private int pixelY(float py) { return Math.clamp((int) ((py - cy) / cell), 0, CapeArt.H - 1); }
    private void changed() { dirty = refresh = true; message = ""; }

    private void paint(float px, float py, boolean erase) {
        int ax = pixelX(px), ay = pixelY(py);
        canvas().drawBrushLine(lastX, lastY, ax, ay, brush, erase || tool == Tool.ERASER ? 0 : color, PixelCanvas.Symmetry.NONE);
        lastX = ax;
        lastY = ay;
        changed();
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        float px = (float) Render2D.toFixedX(click.x()), py = (float) Render2D.toFixedY(click.y());
        if (busy) return true;
        colorFocus = false;
        Zones.Zone zone = zones.at(px, py);
        if (zone != null && click.button() == 0) {
            switch (zone.id()) {
                case "tool" -> tool = Tool.values()[zone.arg()];
                case "side" -> reverse = zone.arg() == 1;
                case "swatch" -> setColor(COLORS[zone.arg()]);
                case "smaller" -> brush = Math.max(1, brush - 1);
                case "larger" -> brush = Math.min(8, brush + 1);
                case "grid" -> grid = !grid;
                case "undo" -> { if (canvas().undo()) changed(); }
                case "redo" -> { if (canvas().redo()) changed(); }
                case "copy" -> { PixelCanvas other = reverse ? front : back; other.pushUndo(); load(other, image(canvas())); changed(); }
                case "import" -> importPng();
                case "save" -> save(false);
                case "save.exit" -> save(true);
                case "back" -> close();
                case "stay" -> leave = false;
                case "discard" -> client.setScreen(parent);
                case "crop.cancel" -> clearSource();
                case "crop.apply" -> {
                    canvas().pushUndo();
                    load(canvas(), CapeArt.crop(source, (int) cropX, (int) cropY, Math.max(1, (int) cropW), Math.max(1, (int) cropH)));
                    changed();
                    clearSource();
                }
            }
            return true;
        }
        if (leave) return true;
        if (source != null) {
            float fit = iw / source.getWidth();
            float bx = ix + cropX * fit, by = iy + cropY * fit, bw = cropW * fit, bh = cropH * fit;
            sizing = Ui.hit(px, py, bx + bw - s(6f), by + bh - s(6f), s(12f), s(12f));
            moving = !sizing && Ui.hit(px, py, ix, iy, iw, ih);
            startX = px;
            startY = py;
            baseX = cropX;
            baseY = cropY;
            baseW = cropW;
            if (moving && !Ui.hit(px, py, bx, by, bw, bh)) {
                cropX = baseX = Math.clamp((px - ix) / fit - cropW * 0.5f, 0f, source.getWidth() - cropW);
                cropY = baseY = Math.clamp((py - iy) / fit - cropH * 0.5f, 0f, source.getHeight() - cropH);
            }
            return true;
        }
        if (Ui.hit(px, py, colorX, colorY, colorW, s(20f))) { colorFocus = true; hex = ""; return true; }
        if (click.button() == 0) {
            colorDrag = Ui.hit(px, py, svX, svY, svW, svH) ? 1
                    : Ui.hit(px, py, svX, hueY, svW, s(9f)) ? 2
                    : Ui.hit(px, py, svX, alphaY, svW, s(9f)) ? 3 : 0;
            if (colorDrag != 0) { pickColor(px, py); return true; }
        }
        if (Ui.hit(px, py, rx, ry, rw, rh)) {
            turning = preview.click(px - rx, py - ry, click.button(), rw, rh, layout);
            return true;
        }
        if (Ui.hit(px, py, cx, cy, cw, ch)) {
            lastX = pixelX(px);
            lastY = pixelY(py);
            if (tool == Tool.PICKER && click.button() == 0) setColor(canvas().get(lastX, lastY));
            else if (tool == Tool.FILL && click.button() == 0) { canvas().floodFill(lastX, lastY, color); changed(); }
            else if (click.button() == 0 || click.button() == 1) {
                canvas().pushUndo();
                painting = true;
                paint(px, py, click.button() == 1);
            }
        }
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        float px = (float) Render2D.toFixedX(click.x()), py = (float) Render2D.toFixedY(click.y());
        if (colorDrag != 0) pickColor(px, py);
        if (painting) paint(px, py, click.button() == 1);
        if (turning) preview.drag((float) deltaX / Render2D.getScaleMultiplier(), (float) deltaY / Render2D.getScaleMultiplier());
        if (source != null) {
            float fit = iw / source.getWidth();
            if (sizing) {
                float max = Math.min(source.getWidth() - cropX, (source.getHeight() - cropY) * 10f / 16f);
                cropW = Math.clamp(baseW + (px - startX) / fit, Math.min(1f, max), max);
                cropH = cropW * 16f / 10f;
            } else if (moving) {
                cropX = Math.clamp(baseX + (px - startX) / fit, 0f, source.getWidth() - cropW);
                cropY = Math.clamp(baseY + (py - startY) / fit, 0f, source.getHeight() - cropH);
            }
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        painting = turning = moving = sizing = false;
        colorDrag = 0;
        preview.release();
        return true;
    }

    @Override
    public boolean mouseScrolled(double px, double py, double horizontal, double vertical) {
        if (source != null && !busy) {
            float max = Math.min(source.getWidth(), source.getHeight() * 10f / 16f);
            float centerX = cropX + cropW * 0.5f, centerY = cropY + cropH * 0.5f;
            cropW = Math.clamp(cropW * (float) Math.pow(0.9, vertical), Math.min(1f, max), max);
            cropH = cropW * 16f / 10f;
            cropX = Math.clamp(centerX - cropW * 0.5f, 0f, source.getWidth() - cropW);
            cropY = Math.clamp(centerY - cropH * 0.5f, 0f, source.getHeight() - cropH);
        } else brush = Math.clamp(brush + (int) vertical, 1, 8);
        return true;
    }

    private void setColor(int c) {
        color = c;
        float[] hsv = Color.RGBtoHSB((c >> 16) & 255, (c >> 8) & 255, c & 255, null);
        hue = hsv[0]; sat = hsv[1]; value = hsv[2]; opacity = (c >>> 24) / 255f;
        hex = String.format(java.util.Locale.ROOT, "%06X", c & 0xFFFFFF);
    }

    private void pickColor(float px, float py) {
        if (colorDrag == 1) { sat = Math.clamp((px - svX) / svW, 0f, 1f); value = 1f - Math.clamp((py - svY) / svH, 0f, 1f); }
        if (colorDrag == 2) hue = Math.clamp((px - svX) / svW, 0f, 1f);
        if (colorDrag == 3) opacity = Math.clamp((px - svX) / svW, 0f, 1f);
        color = (Math.round(opacity * 255f) << 24) | (Color.HSBtoRGB(hue, sat, value) & 0xFFFFFF);
        hex = String.format(java.util.Locale.ROOT, "%06X", color & 0xFFFFFF);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (!busy && colorFocus && input.codepoint() < 128 && Character.digit((char) input.codepoint(), 16) >= 0 && hex.length() < 6) {
            hex += Character.toUpperCase((char) input.codepoint());
            if (hex.length() == 6) color = (Math.round(opacity * 255f) << 24) | Integer.parseInt(hex, 16);
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (busy) return true;
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (source != null) clearSource();
            else if (leave) leave = false;
            else if (colorFocus) { colorFocus = false; setColor(color); }
            else close();
            return true;
        }
        if (colorFocus) {
            if (key == GLFW.GLFW_KEY_BACKSPACE && !hex.isEmpty()) hex = hex.substring(0, hex.length() - 1);
            if (key == GLFW.GLFW_KEY_ENTER && hex.length() == 6) { setColor((Math.round(opacity * 255f) << 24) | Integer.parseInt(hex, 16)); colorFocus = false; }
            return true;
        }
        if (leave || source != null) return true;
        boolean ctrl = (input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0;
        if (ctrl && key == GLFW.GLFW_KEY_S) save(false);
        else if (ctrl && key == GLFW.GLFW_KEY_Z) { if (((input.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0 ? canvas().redo() : canvas().undo())) changed(); }
        else if (ctrl && key == GLFW.GLFW_KEY_Y) { if (canvas().redo()) changed(); }
        else switch (key) {
            case GLFW.GLFW_KEY_B -> tool = Tool.BRUSH;
            case GLFW.GLFW_KEY_E -> tool = Tool.ERASER;
            case GLFW.GLFW_KEY_G -> tool = Tool.FILL;
            case GLFW.GLFW_KEY_I -> tool = Tool.PICKER;
        }
        return true;
    }

    private void importPng() {
        busy = true;
        openImage(CompletableFuture.supplyAsync(() -> {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                var filters = stack.mallocPointer(1);
                filters.put(stack.UTF8("*.png")).flip();
                String file = TinyFileDialogs.tinyfd_openFileDialog(label("import"), "", filters, "PNG", false);
                return file == null ? null : CapeArt.read(Path.of(file));
            } catch (Exception error) {
                throw new java.util.concurrent.CompletionException(error);
            }
        }));
    }

    public void importFile(Path file) {
        if (busy) return;
        busy = true;
        openImage(CompletableFuture.supplyAsync(() -> {
            try { return CapeArt.read(file); }
            catch (java.io.IOException error) { throw new java.util.concurrent.CompletionException(error); }
        }));
    }

    @Override
    public void onFilesDropped(java.util.List<Path> files) {
        if (!files.isEmpty()) importFile(files.get(0));
    }

    private void openImage(CompletableFuture<BufferedImage> future) {
        future.whenComplete((image, error) -> client.execute(() -> {
            if (closed) return;
            busy = false;
            if (error != null) { message = label("import.error") + ": " + error.getCause().getMessage(); return; }
            if (image == null) return;
            source = image;
            cropW = Math.min(image.getWidth(), image.getHeight() * 10f / 16f);
            cropH = cropW * 16f / 10f;
            cropX = (image.getWidth() - cropW) * 0.5f;
            cropY = (image.getHeight() - cropH) * 0.5f;
            sourceTexture = CustomCapeStore.upload(SOURCE, sourceTexture, CapeArt.preview(image));
        }));
    }

    private void clearSource() {
        source = null;
        moving = sizing = false;
        if (sourceTexture != null) client.getTextureManager().destroyTexture(SOURCE);
        sourceTexture = null;
    }

    private static BufferedImage image(PixelCanvas canvas) {
        BufferedImage image = new BufferedImage(CapeArt.W, CapeArt.H, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < CapeArt.H; y++) for (int x = 0; x < CapeArt.W; x++) image.setRGB(x, y, canvas.get(x, y));
        return image;
    }

    private static void load(PixelCanvas canvas, BufferedImage image) {
        for (int y = 0; y < CapeArt.H; y++) for (int x = 0; x < CapeArt.W; x++) canvas.setRaw(x, y, image.getRGB(x, y));
    }

    private void save(boolean exit) {
        busy = true;
        BufferedImage atlas = CapeArt.atlas(image(front), image(back));
        CompletableFuture.runAsync(() -> {
            try { CustomCapeStore.save(atlas); }
            catch (java.io.IOException error) { throw new java.util.concurrent.CompletionException(error); }
        }).whenComplete((result, error) -> client.execute(() -> {
            if (closed) return;
            busy = false;
            if (error != null) { leave = false; message = label("save.error"); return; }
            dirty = false;
            Cape cape = Cape.getInstance();
            if (cape != null) { cape.cape.setSelected("Свой"); cape.setState(true); }
            ConfigSystem.getInstance().saveSoon();
            message = label("saved");
            if (exit) client.setScreen(parent);
        }));
    }

    @Override
    public void close() {
        if (busy) return;
        if (dirty) leave = true;
        else client.setScreen(parent);
    }

    @Override
    public void removed() {
        closed = true;
        preview.release();
        clearSource();
        if (draftTexture != null) client.getTextureManager().destroyTexture(DRAFT);
        draftTexture = null;
        refresh = true;
    }

    @Override
    public boolean shouldPause() { return false; }
}
