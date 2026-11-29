package axelotol.screens.clickgui.impl.settingsrender;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import axelotol.modules.module.setting.implement.TextSetting;
import axelotol.modules.module.setting.implement.PasswordSetting;
import axelotol.screens.hud.NotificationCenter;
import axelotol.util.interfaces.AbstractSettingComponent;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import org.lwjgl.glfw.GLFW;

public class TextComponent extends AbstractSettingComponent {

    private final TextSetting textSetting;
    private final Spring focusAnim = new Spring(0f, 18f);
    private boolean focused;
    private String text;
    private boolean selected, hasPassword;
    private long revision;
    private long caretOrigin = System.currentTimeMillis();

    public TextComponent(TextSetting setting) {
        super(setting);
        this.textSetting = setting;
        this.text = stored();
        if (secret()) this.text = "";
    }

    @Override
    public boolean isCapturingKeys() {
        return focused;
    }

    @Override
    public void collapse() {
        releaseFocus();
    }

    @Override
    public void releaseFocus() {
        if (!focused) return;
        apply();
        focused = false;
        selected = false;
        if (secret()) text = "";
    }

    private String display() {
        if (secret()) return focused ? PasswordSetting.mask(text) : hasPassword ? "••••••••" : "Не задано";
        if (focused) return text;
        return text.isEmpty() ? "Не задано" : text;
    }

    private boolean secret() { return textSetting instanceof PasswordSetting; }

    private String stored() {
        try {
            String value = textSetting.getText();
            hasPassword = value != null && !value.isEmpty();
            return value == null ? "" : value;
        } catch (IllegalStateException e) {
            NotificationCenter.get().error("AutoAuth: не удалось открыть сохранённый пароль");
            return "";
        }
    }

    private float boxWidth() {
        return Math.min(width * 0.56f, Math.max(layout().scaled(46f),
                Ui.textWidth(display(), valueSize()) + layout().scaled(12f)));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (!focused && textSetting instanceof PasswordSetting password && password.revision() != revision) {
            revision = password.revision();
            stored();
        }
        boolean hovered = overRow(mouseX, mouseY);
        float hover = updateHover(hovered);
        focusAnim.toward(focused).update(delta);

        float boxW = boxWidth();
        float boxH = controlBarHeight();
        float boxX = controlRight(boxW);
        float boxY = controlMidY(boxH);
        boolean overBox = mouseX >= boxX && mouseX <= boxX + boxW && mouseY >= boxY && mouseY <= boxY + boxH;

        drawRowSurface(hover);
        drawLabel(textSetting.getDisplayName(), boxW + layout().scaled(6f), hover);

        float focus = focusAnim.get();
        Ui.chip(boxX, boxY, boxW, boxH, layout().radiusChip, alpha(),
                Math.max(focus, overBox ? 0.75f : hover * 0.4f));

        float inner = boxW - layout().scaled(8f);
        String shown = Ui.clip(display(), inner, valueSize());
        int color = text.isEmpty() && !focused
                ? UiTheme.textFaint(alpha())
                : UiTheme.mix(UiTheme.textDim(alpha()), UiTheme.text(alpha()), Math.max(focus, 0.6f));
        Ui.textRow(shown, boxX + layout().scaled(4f), boxY, boxH, valueSize(), color);

        if (focused && ((System.currentTimeMillis() - caretOrigin) / 520L) % 2L == 0L) {
            float caretX = boxX + layout().scaled(4f) + Ui.textWidth(shown, valueSize()) + layout().scaled(0.8f);
            float caretH = Ui.textHeight(valueSize());
            Ui.fill(caretX, boxY + (boxH - caretH) * 0.5f, layout().scaled(0.7f), caretH, 0f,
                    UiTheme.accent(alpha(0.9f)));
        }
    }

    private boolean overBox(double mouseX, double mouseY) {
        float boxW = boxWidth();
        float boxH = controlBarHeight();
        float boxX = controlRight(boxW);
        float boxY = controlMidY(boxH);
        return mouseX >= boxX && mouseX <= boxX + boxW && mouseY >= boxY && mouseY <= boxY + boxH;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && overBox(mouseX, mouseY)) {
            if (!focused) text = stored();
            focused = true;
            caretOrigin = System.currentTimeMillis();
            return true;
        }
        if (focused) {
            releaseFocus();
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!focused) return false;
        boolean control = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;

        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            if (apply()) {
                focused = false;
                selected = false;
                if (secret()) text = "";
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            text = secret() ? "" : stored();
            focused = false;
            selected = false;
            return true;
        }
        if (control && keyCode == GLFW.GLFW_KEY_A) { selected = true; return true; }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            if (control || selected) text = "";
            else if (!text.isEmpty()) text = text.substring(0, text.offsetByCodePoints(text.length(), -1));
            selected = false;
            caretOrigin = System.currentTimeMillis();
            applyWhileTyping();
            return true;
        }
        if (control && keyCode == GLFW.GLFW_KEY_V) {
            String clipboard = MinecraftClient.getInstance().keyboard.getClipboard();
            if (clipboard != null) append(clipboard.replace("\n", "").replace("\r", ""));
            return true;
        }
        return true;
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (!focused) return false;
        if (chr >= 32 && chr != 127) {
            append(String.valueOf(chr));
            caretOrigin = System.currentTimeMillis();
            return true;
        }
        return false;
    }

    private void append(String value) {
        if (selected) text = "";
        selected = false;
        String next = text + value;
        text = secret() && next.length() > 128 ? next.substring(0, 128) : next;
        applyWhileTyping();
    }

    private void applyWhileTyping() {
        if (textSetting.isApplyOnType()) apply();
    }

    private boolean apply() {
        try {
            textSetting.setText(text);
            hasPassword = !text.isEmpty();
            return true;
        } catch (IllegalArgumentException | IllegalStateException e) {
            NotificationCenter.get().error(e.getMessage());
            return false;
        }
    }
}
