package axelotol.screens.clickgui.impl.settingsrender;

import net.minecraft.client.gui.DrawContext;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.interfaces.AbstractSettingComponent;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import org.lwjgl.glfw.GLFW;

public class SliderComponent extends AbstractSettingComponent {

    private final SliderSettings sliderSettings;
    private final Spring progress;
    private final Spring lift = new Spring(0f, 18f);
    private boolean dragging;
    private boolean editing;
    private String buffer = "";
    private long caretOrigin = System.currentTimeMillis();

    public SliderComponent(SliderSettings setting) {
        super(setting);
        this.sliderSettings = setting;
        this.progress = new Spring(percent(), 20f);
    }

    private float percent() {
        float range = sliderSettings.getMax() - sliderSettings.getMin();
        return range > 0f ? (sliderSettings.getValue() - sliderSettings.getMin()) / range : 0f;
    }

    private String valueText() {
        return sliderSettings.isInteger()
                ? String.valueOf((int) sliderSettings.getValue())
                : String.format("%.1f", sliderSettings.getValue());
    }

    private String displayText() {
        return editing ? buffer : valueText();
    }

    @Override
    public float getTotalHeight() {
        return layout().scaled(26f);
    }

    private float chipWidth() {
        float text = Math.max(Ui.titleWidth(displayText(), valueSize()),
                Ui.titleWidth(valueText(), valueSize()));
        return Math.max(layout().scaled(18f), text + layout().scaled(8f));
    }

    private float chipX() {
        return x + width - rowPad() + layout().scaled(2.5f) - chipWidth();
    }

    private float chipY() {
        return y + layout().scaled(2.5f);
    }

    private float chipH() {
        return layout().scaled(11f);
    }

    private float trackX() {
        return labelX();
    }

    private float trackW() {
        return Math.max(layout().scaled(16f), width - rowPad() * 2f);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        boolean hovered = isHover(mouseX, mouseY);
        float hover = updateHover(hovered);
        if (dragging) apply(mouseX);

        progress.set(percent()).update(delta);
        lift.toward(dragging || hovered || editing).update(delta);

        drawRowSurface(hover);

        float liftAmount = lift.get();
        float highlight = Math.max(hover, liftAmount);
        float chipW = chipWidth();
        float chipH = chipH();
        float chipX = chipX();
        float chipY = chipY();
        int nameColor = searchMatched
                ? UiTheme.accentLift(alpha())
                : UiTheme.mix(UiTheme.textDim(alpha()), UiTheme.text(alpha()), Math.max(0.75f, hover));
        Ui.titleClipRow(sliderSettings.getDisplayName(), labelX(), chipY, chipH,
                chipX - layout().scaled(4f) - labelX(), nameSize(), nameColor);

        float trackH = layout().scaled(2.4f) + layout().scaled(0.6f) * liftAmount;
        float tx = trackX();
        float tw = trackW();
        float ty = y + layout().scaled(18.5f) - trackH * 0.5f;
        Ui.sliderTrack(tx, ty, tw, trackH, progress.get(), alpha());
        if (sliderSettings.isModified()) {
            float range = sliderSettings.getMax() - sliderSettings.getMin();
            if (range > 0f) {
                float defRatio = Math.max(0f, Math.min(1f, (sliderSettings.getDefaultValue() - sliderSettings.getMin()) / range));
                float tickW = layout().scaled(1.2f);
                float tickH = trackH + layout().scaled(2.2f);
                Ui.fill(tx + tw * defRatio - tickW * 0.5f, ty - layout().scaled(1.1f), tickW, tickH,
                        tickW * 0.5f, UiTheme.textGhost(alpha(0.75f)));
            }
        }
        Ui.sliderKnob(tx + tw * progress.get(), ty + trackH * 0.5f,
                layout().scaled(5f), alpha(), liftAmount);

        boolean chipHovered = overChip(mouseX, mouseY);
        if (editing) {
            Ui.field(chipX, chipY, chipW, chipH, layout().radiusChip, alpha(), 1f, hovered);
        } else if (chipHovered || hover > 0.05f) {
            Ui.chip(chipX, chipY, chipW, chipH, layout().radiusChip, alpha(),
                    chipHovered ? 0.85f : hover * 0.45f);
        }

        String shown = displayText();
        Ui.titleCenteredRow(shown, chipX, chipY, chipW, chipH, valueSize(),
                editing ? UiTheme.text(alpha()) : valueColor(highlight));

        if (editing && ((System.currentTimeMillis() - caretOrigin) / 520L) % 2L == 0L) {
            float caretX = chipX + (chipW + Ui.titleWidth(shown, valueSize())) * 0.5f + layout().scaled(0.8f);
            float caretH = Ui.textHeight(valueSize());
            Ui.fill(caretX, chipY + (chipH - caretH) * 0.5f, layout().scaled(0.7f), caretH, 0f,
                    UiTheme.accent(alpha(0.9f)));
        }
    }

    private void apply(double mouseX) {
        float tx = trackX();
        float tw = trackW();
        float ratio = (float) Math.max(0d, Math.min(1d, (mouseX - tx) / tw));
        float value = sliderSettings.getMin() + (sliderSettings.getMax() - sliderSettings.getMin()) * ratio;
        if (sliderSettings.isInteger()) sliderSettings.setValue(Math.round(value));
        else sliderSettings.setValue(value);
    }

    private void stepValue(int direction) {
        float step = sliderSettings.isInteger()
                ? 1f
                : Math.max(0.1f, Math.round((sliderSettings.getMax() - sliderSettings.getMin()) * 0.2f) / 10f);
        float next = sliderSettings.getValue() + direction * step;
        sliderSettings.setValue(sliderSettings.isInteger() ? Math.round(next) : Math.round(next * 10f) / 10f);
        if (editing) buffer = valueText();
    }

    private boolean shiftHeld() {
        long handle = net.minecraft.client.MinecraftClient.getInstance().getWindow().getHandle();
        return GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
    }

    private boolean overChip(double mouseX, double mouseY) {
        float chipX = chipX();
        float chipY = chipY();
        return mouseX >= chipX && mouseX <= chipX + chipWidth() && mouseY >= chipY && mouseY <= chipY + chipH();
    }

    private void commit() {
        if (!editing) return;
        editing = false;
        String raw = buffer.trim().replace(',', '.');
        if (raw.isEmpty()) return;
        try {
            float parsed = Float.parseFloat(raw);
            sliderSettings.setValue(sliderSettings.isInteger() ? Math.round(parsed) : parsed);
        } catch (NumberFormatException ignored) {
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (!isHover(mouseX, mouseY) || (!editing && !shiftHeld())) return false;
        stepValue(amount > 0 ? 1 : -1);
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if ((button == 1 || button == 2) && isHover(mouseX, mouseY)) {
            editing = false;
            dragging = false;
            sliderSettings.reset();
            return true;
        }
        if (button == 0 && overChip(mouseX, mouseY)) {
            editing = true;
            buffer = valueText();
            caretOrigin = System.currentTimeMillis();
            return true;
        }
        if (editing) commit();
        if (button == 0 && isHover(mouseX, mouseY)) {
            dragging = true;
            apply(mouseX);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && dragging) {
            dragging = false;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (dragging && button == 0) {
            apply(mouseX);
            return true;
        }
        return false;
    }

    @Override
    public boolean isCapturingKeys() {
        return editing;
    }

    @Override
    public void collapse() {
        commit();
    }

    @Override
    public void releaseFocus() {
        commit();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!editing) return false;
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            commit();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            editing = false;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_UP || keyCode == GLFW.GLFW_KEY_RIGHT) {
            stepValue(1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_DOWN || keyCode == GLFW.GLFW_KEY_LEFT) {
            stepValue(-1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            if (!buffer.isEmpty()) buffer = buffer.substring(0, buffer.length() - 1);
            caretOrigin = System.currentTimeMillis();
            return true;
        }
        return true;
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (!editing) return false;
        boolean digit = chr >= '0' && chr <= '9';
        boolean separator = (chr == '.' || chr == ',') && !sliderSettings.isInteger()
                && buffer.indexOf('.') < 0 && buffer.indexOf(',') < 0;
        boolean sign = chr == '-' && buffer.isEmpty() && sliderSettings.getMin() < 0f;
        if (!digit && !separator && !sign) return true;
        if (buffer.length() >= 7) return true;
        buffer += chr;
        caretOrigin = System.currentTimeMillis();
        return true;
    }
}
