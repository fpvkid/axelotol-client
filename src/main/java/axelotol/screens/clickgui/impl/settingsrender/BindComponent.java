package axelotol.screens.clickgui.impl.settingsrender;

import net.minecraft.client.gui.DrawContext;
import axelotol.modules.module.setting.implement.BindSetting;
import axelotol.util.interfaces.AbstractSettingComponent;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import org.lwjgl.glfw.GLFW;

public class BindComponent extends AbstractSettingComponent {

    public static final int SCROLL_UP_BIND = 1000;
    public static final int SCROLL_DOWN_BIND = 1001;
    public static final int MIDDLE_MOUSE_BIND = 1002;

    private final Spring listenAnim = new Spring(0f, 16f);
    private boolean listening;

    public BindComponent(BindSetting setting) {
        super(setting);
    }

    private BindSetting bind() {
        return (BindSetting) getSetting();
    }

    public static String label(int key) {
        if (key == GLFW.GLFW_KEY_UNKNOWN || key == -1) return axelotol.util.lang.Lang.t("bind.none");
        if (key == SCROLL_UP_BIND) return axelotol.util.lang.Lang.t("bind.scroll.up");
        if (key == SCROLL_DOWN_BIND) return axelotol.util.lang.Lang.t("bind.scroll.down");
        if (key == MIDDLE_MOUSE_BIND || key == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) return axelotol.util.lang.Lang.t("bind.middle");
        return axelotol.util.string.KeyHelper.getKeyName(key);
    }

    private String bindText() {
        return listening ? "..." : label(bind().getKey());
    }

    private float boxWidth() {
        return Math.min(width * 0.56f, Math.max(layout().scaled(34f),
                Ui.textWidth(bindText(), valueSize()) + layout().iconSm + layout().scaled(14f)));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        boolean hovered = overRow(mouseX, mouseY);
        float hover = updateHover(hovered);
        listenAnim.toward(listening).update(delta);

        float boxW = boxWidth();
        float boxH = controlBarHeight();
        float boxX = controlRight(boxW);
        float boxY = controlMidY(boxH);
        boolean overBox = mouseX >= boxX && mouseX <= boxX + boxW && mouseY >= boxY && mouseY <= boxY + boxH;

        drawRowSurface(hover);
        drawLabel(getSetting().getDisplayName(), boxW + layout().scaled(6f), hover);

        float listen = listenAnim.get();
        Ui.chip(boxX, boxY, boxW, boxH, layout().radiusChip, alpha(),
                Math.max(listen, overBox ? 0.8f : hover * 0.5f));

        float iconSize = layout().iconSm;
        String text = bindText();
        float contentW = Ui.iconLabelWidth(Icon.KEYBOARD, text, iconSize, valueSize(), layout().scaled(3f));
        int textColor = UiTheme.mix(UiTheme.textDim(alpha()), UiTheme.text(alpha()),
                Math.max(listen, overBox ? 1f : 0.55f));
        int iconColor = UiTheme.mix(UiTheme.icon(alpha()), UiTheme.iconOn(alpha()),
                Math.max(listen, overBox ? 0.9f : 0.35f));
        Ui.iconLabel(Icon.KEYBOARD, text, boxX + (boxW - contentW) * 0.5f, boxY, boxH,
                iconSize, valueSize(), layout().scaled(3f), iconColor, textColor);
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
        if (listening) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
                bind().setKey(GLFW.GLFW_MOUSE_BUTTON_MIDDLE);
                bind().setType(0);
            } else if (overBox(mouseX, mouseY) || button != 1) {
                bind().setKey(button);
                bind().setType(0);
            }
            listening = false;
            return true;
        }
        if (overBox(mouseX, mouseY)) {
            if (button == 0) {
                listening = true;
                return true;
            }
            if (button == 1) {
                bind().setKey(GLFW.GLFW_KEY_UNKNOWN);
                listening = false;
                return true;
            }
            if (button >= GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
                bind().setKey(button);
                bind().setType(0);
                listening = false;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (!listening) return false;
        bind().setKey(amount > 0 ? SCROLL_UP_BIND : SCROLL_DOWN_BIND);
        bind().setType(2);
        listening = false;
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!listening) return false;
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            listening = false;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE || keyCode == GLFW.GLFW_KEY_DELETE) {
            bind().setKey(GLFW.GLFW_KEY_UNKNOWN);
            listening = false;
            return true;
        }
        if (keyCode != GLFW.GLFW_KEY_UNKNOWN) {
            bind().setKey(keyCode);
            bind().setType(1);
            listening = false;
        }
        return true;
    }

    @Override
    public boolean isCapturingKeys() {
        return listening;
    }

    @Override
    public void collapse() {
        listening = false;
    }

    @Override
    public void releaseFocus() {
        listening = false;
    }
}
