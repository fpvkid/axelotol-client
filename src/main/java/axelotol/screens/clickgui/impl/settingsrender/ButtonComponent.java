package axelotol.screens.clickgui.impl.settingsrender;

import net.minecraft.client.gui.DrawContext;
import axelotol.modules.module.setting.implement.ButtonSetting;
import axelotol.util.interfaces.AbstractSettingComponent;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

public class ButtonComponent extends AbstractSettingComponent {

    private final ButtonSetting buttonSetting;
    private final Spring press = new Spring(0f, 9f);
    private final Spring buttonHover = new Spring(0f, 19f);

    public ButtonComponent(ButtonSetting setting) {
        super(setting);
        this.buttonSetting = setting;
    }

    private String label() {
        return buttonSetting.getButtonName() != null ? buttonSetting.getButtonName() : "Запуск";
    }

    private float boxWidth() {
        return Math.min(width * 0.56f, Math.max(layout().scaled(36f),
                Ui.textWidth(label(), valueSize()) + layout().iconSm + layout().scaled(15f)));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        boolean hovered = overRow(mouseX, mouseY);
        float hover = updateHover(hovered);

        float boxW = boxWidth();
        float boxH = controlBarHeight();
        float boxX = controlRight(boxW);
        float boxY = controlMidY(boxH);
        boolean overButton = mouseX >= boxX && mouseX <= boxX + boxW && mouseY >= boxY && mouseY <= boxY + boxH;

        buttonHover.toward(overButton).update(delta);
        press.update(delta);

        drawRowSurface(hover);
        drawLabel(buttonSetting.getDisplayName(), boxW + layout().scaled(6f), hover);

        float active = buttonHover.get();
        float pulse = press.get();
        float squeeze = Ui.motion() ? 1f - 0.03f * pulse : 1f;
        axelotol.util.render.Render2D.pushTransform(0f, 0f, boxX + boxW * 0.5f, boxY + boxH * 0.5f, squeeze);
        Ui.activeFill(boxX, boxY, boxW, boxH, layout().radiusChip, alpha());
        Ui.hover(boxX, boxY, boxW, boxH, layout().radiusChip, alpha(), active);
        float iconSize = layout().iconSm;
        float contentW = Ui.iconLabelWidth(Icon.PLAY, label(), iconSize, valueSize(), layout().scaled(3f));
        int color = UiTheme.onAccent(alpha());
        int iconColor = UiTheme.onAccent(alpha(0.85f));
        Ui.iconLabel(Icon.PLAY, label(), boxX + (boxW - contentW) * 0.5f, boxY, boxH,
                iconSize, valueSize(), layout().scaled(3f), iconColor, color);
        axelotol.util.render.Render2D.popTransform();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        float boxW = boxWidth();
        float boxH = controlBarHeight();
        float boxX = controlRight(boxW);
        float boxY = controlMidY(boxH);
        if (mouseX >= boxX && mouseX <= boxX + boxW && mouseY >= boxY && mouseY <= boxY + boxH) {
            press.pop();
            if (buttonSetting.getRunnable() != null) buttonSetting.getRunnable().run();
            return true;
        }
        return false;
    }
}
