package axelotol.screens.clickgui.impl.settingsrender;

import net.minecraft.client.gui.DrawContext;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.util.interfaces.AbstractSettingComponent;
import axelotol.util.render.Render2D;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.awt.Color;

public class ColorComponent extends AbstractSettingComponent {

    private enum Drag {
        NONE, PALETTE, HUE, ALPHA
    }

    private static final String CLIENT_MODE = ColorSetting.CLIENT_MODE;
    private static final String CUSTOM_MODE = ColorSetting.CUSTOM_MODE;

    private final ColorSetting colorSetting;
    private final Spring expand = new Spring(0f, 16f);
    private final Spring modePill = new Spring(0f, 20f);
    private boolean expanded;
    private Drag drag = Drag.NONE;
    private boolean editingHex;
    private String hexBuffer = "";
    private long copiedAt;
    private long caretOrigin = System.currentTimeMillis();

    public ColorComponent(ColorSetting setting) {
        super(setting);
        this.colorSetting = setting;
        this.modePill.snap(setting.isClientMode() ? 0f : 1f);
    }

    private float panelPad() {
        return layout().scaled(5f);
    }

    private float tabHeight() {
        return layout().scaled(13f);
    }

    private float paletteHeight() {
        return layout().scaled(48f);
    }

    private float barHeight() {
        return layout().scaled(7f);
    }

    private float hexRowHeight() {
        return layout().scaled(13f);
    }

    private float gap() {
        return layout().scaled(3.5f);
    }

    private float presetsHeight() {
        return colorSetting.getPresets().length > 0 ? layout().scaled(12f) : 0f;
    }

    private float panelHeight() {
        float height = panelPad() * 2f + tabHeight();
        if (colorSetting.isClientMode()) {
            height += gap() + layout().scaled(17f);
        } else {
            height += gap() + paletteHeight() + gap() + barHeight() + gap() + barHeight() + gap() + hexRowHeight();
            if (presetsHeight() > 0f) height += gap() + presetsHeight();
        }
        return height;
    }

    @Override
    public float getTotalHeight() {
        return rowHeight() + (panelHeight() + layout().scaled(2.5f)) * expand.get();
    }

    private float panelTop() {
        return y + rowHeight() + layout().scaled(2.5f);
    }

    private float panelX() {
        return x + layout().scaled(2f);
    }

    private float panelW() {
        return width - layout().scaled(4f);
    }

    private float contentX() {
        return panelX() + panelPad();
    }

    private float contentW() {
        return panelW() - panelPad() * 2f;
    }

    private float tabY() {
        return panelTop() + panelPad();
    }

    private float paletteY() {
        return tabY() + tabHeight() + gap();
    }

    private float hueY() {
        return paletteY() + paletteHeight() + gap();
    }

    private float alphaY() {
        return hueY() + barHeight() + gap();
    }

    private float hexY() {
        return alphaY() + barHeight() + gap();
    }

    private float presetsY() {
        return hexY() + hexRowHeight() + gap();
    }

    private String currentHex() {
        return String.format("#%06X", colorSetting.getColorNoAlpha() & 0xFFFFFF);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        expand.toward(expanded).update(delta);
        modePill.toward(!colorSetting.isClientMode()).update(delta);
        boolean headerHovered = overRow(mouseX, mouseY);
        float hover = updateHover(headerHovered);
        if (drag != Drag.NONE) applyDrag(mouseX, mouseY);

        float previewW = layout().scaled(28f);
        float previewH = controlBarHeight();
        drawRowSurface(hover);
        drawLabel(colorSetting.getDisplayName(), previewW + layout().scaled(6f), hover);

        float previewX = controlRight(previewW);
        float previewY = controlMidY(previewH);
        float radius = layout().radiusChip;
        Ui.inset(previewX, previewY, previewW, previewH, radius, alpha(0.9f));
        Ui.fill(previewX + layout().scaled(1.2f), previewY + layout().scaled(1.2f),
                previewW - layout().scaled(2.4f), previewH - layout().scaled(2.4f),
                Math.max(0.6f, radius - layout().scaled(0.6f)),
                UiTheme.alpha(colorSetting.getColorNoAlpha(), alpha()));
        if (expanded) Icon.CHECK.drawInBox(previewX, previewY, previewW, previewH, layout().iconSm,
                UiTheme.onColor(colorSetting.getColorNoAlpha(), alpha()));

        float progress = expand.get();
        if (progress <= 0.01f) return;

        float fullHeight = panelHeight();
        Ui.clipStart(panelX(), panelTop(), panelW(), fullHeight * progress);
        Ui.inset(panelX(), panelTop(), panelW(), fullHeight, layout().radiusRow, alpha(0.98f));

        renderModeTabs(mouseX, mouseY);

        if (colorSetting.isClientMode()) {
            float hintY = tabY() + tabHeight() + gap();
            Ui.textCenteredRow("Цвет берётся из темы клиента", contentX(), hintY, contentW(),
                    layout().scaled(17f), valueSize(), UiTheme.textFaint(alpha(0.95f)));
        } else {
            renderPalette();
            renderHueBar();
            renderAlphaBar();
            renderHexRow(mouseX, mouseY);
            renderPresets(mouseX, mouseY);
        }
        Ui.clipEnd();
    }

    private void renderHexRow(float mouseX, float mouseY) {
        float rx = contentX();
        float ry = hexY();
        float rw = contentW();
        float rh = hexRowHeight();
        float btnSize = rh;
        float copyX = rx + rw - btnSize;
        float fieldW = rw - btnSize - layout().scaled(3f);
        boolean overField = mouseX >= rx && mouseX <= rx + fieldW && mouseY >= ry && mouseY <= ry + rh;
        boolean overCopy = mouseX >= copyX && mouseX <= copyX + btnSize && mouseY >= ry && mouseY <= ry + rh;
        boolean copied = System.currentTimeMillis() - copiedAt < 1100L;

        if (editingHex) {
            Ui.field(rx, ry, fieldW, rh, layout().radiusChip, alpha(), 1f, overField);
        } else {
            Ui.chip(rx, ry, fieldW, rh, layout().radiusChip, alpha(), overField ? 0.75f : 0.25f);
        }

        String shown = editingHex ? "#" + hexBuffer : currentHex() + " · " + Math.round(colorSetting.getAlpha() * 100f) + "%";
        Ui.titleCenteredRow(shown, rx, ry, fieldW, rh, layout().metaSize,
                editingHex ? UiTheme.text(alpha()) : UiTheme.textDim(alpha()));

        if (editingHex && ((System.currentTimeMillis() - caretOrigin) / 520L) % 2L == 0L) {
            float caretX = rx + (fieldW + Ui.titleWidth(shown, layout().metaSize)) * 0.5f + layout().scaled(0.8f);
            float caretH = Ui.textHeight(layout().metaSize);
            Ui.fill(caretX, ry + (rh - caretH) * 0.5f, layout().scaled(0.7f), caretH, 0f,
                    UiTheme.accent(alpha(0.9f)));
        }

        Ui.chip(copyX, ry, btnSize, rh, layout().radiusChip, alpha(), copied ? 0.9f : (overCopy ? 0.75f : 0.25f));
        (copied ? Icon.CHECK : Icon.COPY).drawInBox(copyX, ry, btnSize, rh, layout().iconSm,
                copied ? UiTheme.good(alpha()) : (overCopy ? UiTheme.iconOn(alpha()) : UiTheme.icon(alpha())));
    }

    private void commitHex() {
        if (!editingHex) return;
        editingHex = false;
        String raw = hexBuffer.trim();
        if (raw.startsWith("#")) raw = raw.substring(1);
        if (raw.length() == 6 || raw.length() == 8) {
            try {
                int parsed = (int) Long.parseLong(raw, 16);
                if (raw.length() == 6) {
                    int a = Math.round(colorSetting.getAlpha() * 255f);
                    parsed = (a << 24) | (parsed & 0xFFFFFF);
                }
                colorSetting.setColor(parsed);
            } catch (NumberFormatException ignored) {
            }
        }
    }

    private void renderModeTabs(float mouseX, float mouseY) {
        float tabsX = contentX();
        float tabsW = contentW();
        float tabW = (tabsW - layout().scaled(2f)) * 0.5f;
        float tabsY = tabY();
        float height = tabHeight();

        Ui.fill(tabsX, tabsY, tabsW, height, layout().radiusChip, UiTheme.sink(alpha(0.18f)));
        float pillX = tabsX + (tabW + layout().scaled(2f)) * modePill.get();
        Ui.activeFill(pillX, tabsY, tabW, height, layout().radiusChip, alpha(0.92f));

        boolean client = colorSetting.isClientMode();
        int activeColor = UiTheme.onAccent(alpha());
        int idleColor = UiTheme.textDim(alpha(0.9f));
        Ui.textCenteredRow("Клиент", tabsX, tabsY, tabW, height, valueSize(),
                client ? activeColor : idleColor);
        Ui.textCenteredRow("Кастом", tabsX + tabW + layout().scaled(2f), tabsY, tabW, height, valueSize(),
                client ? idleColor : activeColor);
    }

    private void renderPalette() {
        float px = contentX();
        float py = paletteY();
        float pw = contentW();
        float ph = paletteHeight();
        float radius = layout().radiusControl;

        int pure = UiTheme.alpha(Color.HSBtoRGB(colorSetting.getHue(), 1f, 1f) | 0xFF000000, alpha());
        int white = UiTheme.alpha(0xFFFFFFFF, alpha());
        Render2D.gradientRect(px, py, pw, ph, new int[]{white, pure, pure, white}, radius);
        int shade = UiTheme.shade(alpha());
        int clear = UiTheme.shade(0);
        Render2D.gradientRect(px, py, pw, ph, new int[]{clear, clear, shade, shade}, radius);

        float markerX = px + colorSetting.getSaturation() * pw;
        float markerY = py + (1f - colorSetting.getBrightness()) * ph;
        float size = layout().scaled(4.6f);
        Ui.outline(markerX - size * 0.5f, markerY - size * 0.5f, size, size, size * 0.5f, 0.9f,
                UiTheme.alpha(0xFF000000, alpha(0.55f)));
        Ui.outline(markerX - size * 0.5f + 0.5f, markerY - size * 0.5f + 0.5f, size - 1f, size - 1f,
                (size - 1f) * 0.5f, 0.8f, UiTheme.alpha(0xFFFFFFFF, alpha()));
    }

    private void renderHueBar() {
        float bx = contentX();
        float by = hueY();
        float bw = contentW();
        float bh = barHeight();
        float radius = bh * 0.5f;
        float segment = bw / 6f;

        for (int i = 0; i < 6; i++) {
            int from = UiTheme.alpha(Color.HSBtoRGB(i / 6f, 1f, 1f) | 0xFF000000, alpha());
            int to = UiTheme.alpha(Color.HSBtoRGB((i + 1) / 6f, 1f, 1f) | 0xFF000000, alpha());
            float sx = bx + segment * i;
            float left = i == 0 ? radius : 0f;
            float right = i == 5 ? radius : 0f;
            Render2D.gradientRect(sx, by, segment + (i == 5 ? 0f : 0.5f), bh,
                    new int[]{from, to, to, from}, left, right, right, left);
        }
        drawBarKnob(bx + colorSetting.getHue() * bw, by, bh);
    }

    private void renderAlphaBar() {
        float bx = contentX();
        float by = alphaY();
        float bw = contentW();
        float bh = barHeight();
        float radius = bh * 0.5f;

        int base = colorSetting.getColorNoAlpha();
        int transparent = UiTheme.alpha(base, 0);
        int opaque = UiTheme.alpha(base, alpha());
        Ui.fill(bx, by, bw, bh, radius, UiTheme.inset(alpha(0.9f)));
        Render2D.gradientRect(bx, by, bw, bh, new int[]{transparent, opaque, opaque, transparent}, radius);
        drawBarKnob(bx + colorSetting.getAlpha() * bw, by, bh);
    }

    private void drawBarKnob(float centerX, float barY, float barHeight) {
        float width = layout().scaled(2.4f);
        float height = barHeight + layout().scaled(3f);
        Ui.fill(centerX - width * 0.5f, barY - layout().scaled(1.5f), width, height, width * 0.5f,
                UiTheme.text(alpha()));
    }

    private void renderPresets(float mouseX, float mouseY) {
        int[] presets = colorSetting.getPresets();
        if (presets.length == 0) return;
        float size = layout().scaled(9f);
        float py = presetsY() + (presetsHeight() - size) * 0.5f;
        float cursor = contentX();
        for (int preset : presets) {
            boolean hovered = mouseX >= cursor && mouseX <= cursor + size && mouseY >= py && mouseY <= py + size;
            Ui.fill(cursor, py, size, size, layout().radiusControl, UiTheme.alpha(preset | 0xFF000000, alpha()));
            if (hovered) Icon.CHECK.drawInBox(cursor, py, size, size, layout().iconSm, UiTheme.onColor(preset, alpha()));
            cursor += size + layout().scaled(3f);
            if (cursor + size > contentX() + contentW()) break;
        }
    }

    private void applyDrag(double mouseX, double mouseY) {
        float cx = contentX();
        float cw = contentW();
        switch (drag) {
            case PALETTE -> {
                colorSetting.setSaturation((float) clamp01((mouseX - cx) / cw));
                colorSetting.setBrightness(1f - (float) clamp01((mouseY - paletteY()) / paletteHeight()));
            }
            case HUE -> colorSetting.setHue((float) clamp01((mouseX - cx) / cw));
            case ALPHA -> colorSetting.setAlpha((float) clamp01((mouseX - cx) / cw));
            default -> {
            }
        }
    }

    private double clamp01(double value) {
        return value < 0d ? 0d : (value > 1d ? 1d : value);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (overRow(mouseX, mouseY)) {
            if (editingHex) commitHex();
            if (button == 2) {
                colorSetting.reset();
                return true;
            }
            if (button == 1) {
                colorSetting.setColorMode(colorSetting.isClientMode() ? CUSTOM_MODE : CLIENT_MODE);
                return true;
            }
            if (button == 0) {
                expanded = !expanded;
                drag = Drag.NONE;
                return true;
            }
            return false;
        }
        if (button != 0 || !expanded || expand.get() < 0.6f) return false;

        float cx = contentX();
        float cw = contentW();
        float tabW = (cw - layout().scaled(2f)) * 0.5f;
        if (mouseY >= tabY() && mouseY <= tabY() + tabHeight()) {
            if (editingHex) commitHex();
            if (mouseX >= cx && mouseX <= cx + tabW) {
                colorSetting.setColorMode(CLIENT_MODE);
                return true;
            }
            if (mouseX >= cx + tabW + layout().scaled(2f) && mouseX <= cx + cw) {
                colorSetting.setColorMode(CUSTOM_MODE);
                return true;
            }
        }
        if (colorSetting.isClientMode()) return false;

        float hy = hexY();
        float hh = hexRowHeight();
        if (mouseY >= hy && mouseY <= hy + hh && mouseX >= cx && mouseX <= cx + cw) {
            float copyX = cx + cw - hh;
            if (mouseX >= copyX) {
                if (editingHex) commitHex();
                net.minecraft.client.MinecraftClient.getInstance().keyboard.setClipboard(currentHex());
                copiedAt = System.currentTimeMillis();
                return true;
            }
            editingHex = true;
            hexBuffer = currentHex().substring(1);
            caretOrigin = System.currentTimeMillis();
            return true;
        }
        if (editingHex) commitHex();

        if (mouseX >= cx && mouseX <= cx + cw) {
            if (mouseY >= paletteY() && mouseY <= paletteY() + paletteHeight()) {
                drag = Drag.PALETTE;
                applyDrag(mouseX, mouseY);
                return true;
            }
            if (mouseY >= hueY() - 1f && mouseY <= hueY() + barHeight() + 1f) {
                drag = Drag.HUE;
                applyDrag(mouseX, mouseY);
                return true;
            }
            if (mouseY >= alphaY() - 1f && mouseY <= alphaY() + barHeight() + 1f) {
                drag = Drag.ALPHA;
                applyDrag(mouseX, mouseY);
                return true;
            }
        }

        int[] presets = colorSetting.getPresets();
        if (presets.length > 0 && presetsHeight() > 0f) {
            float size = layout().scaled(9f);
            float py = presetsY() + (presetsHeight() - size) * 0.5f;
            float cursor = cx;
            for (int preset : presets) {
                if (mouseX >= cursor && mouseX <= cursor + size && mouseY >= py && mouseY <= py + size) {
                    colorSetting.setColor(preset | 0xFF000000);
                    return true;
                }
                cursor += size + layout().scaled(3f);
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!editingHex) return false;
        boolean control = (modifiers & org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL) != 0;
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER) {
            commitHex();
            return true;
        }
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            editingHex = false;
            return true;
        }
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE) {
            if (control) hexBuffer = "";
            else if (!hexBuffer.isEmpty()) hexBuffer = hexBuffer.substring(0, hexBuffer.length() - 1);
            caretOrigin = System.currentTimeMillis();
            return true;
        }
        if (control && keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_V) {
            String clip = net.minecraft.client.MinecraftClient.getInstance().keyboard.getClipboard();
            if (clip != null) {
                String cleaned = clip.trim().replace("#", "");
                StringBuilder valid = new StringBuilder();
                for (int i = 0; i < cleaned.length() && valid.length() < 8; i++) {
                    char c = Character.toUpperCase(cleaned.charAt(i));
                    if ((c >= '0' && c <= '9') || (c >= 'A' && c <= 'F')) valid.append(c);
                }
                if (valid.length() > 0) {
                    hexBuffer = valid.toString();
                    commitHex();
                }
            }
            return true;
        }
        return true;
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (!editingHex) return false;
        char up = Character.toUpperCase(chr);
        if ((up >= '0' && up <= '9') || (up >= 'A' && up <= 'F')) {
            if (hexBuffer.length() < 8) {
                hexBuffer += up;
                caretOrigin = System.currentTimeMillis();
            }
        }
        return true;
    }

    @Override
    public boolean isCapturingKeys() {
        return editingHex;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && drag != Drag.NONE) {
            drag = Drag.NONE;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (button == 0 && drag != Drag.NONE) {
            applyDrag(mouseX, mouseY);
            return true;
        }
        return false;
    }

    public boolean isExpanded() {
        return expanded;
    }

    @Override
    public void collapse() {
        commitHex();
        expanded = false;
        drag = Drag.NONE;
    }

    @Override
    public void releaseFocus() {
        commitHex();
        expanded = false;
        drag = Drag.NONE;
    }
}
