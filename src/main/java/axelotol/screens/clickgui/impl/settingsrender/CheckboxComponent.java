package axelotol.screens.clickgui.impl.settingsrender;

import net.minecraft.client.gui.DrawContext;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.util.interfaces.AbstractSettingComponent;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

public class CheckboxComponent extends AbstractSettingComponent {

    private final BooleanSetting booleanSetting;
    private final Spring toggle;

    public CheckboxComponent(BooleanSetting setting) {
        super(setting);
        this.booleanSetting = setting;
        this.toggle = new Spring(setting.isValue() ? 1f : 0f, 17f);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        boolean hovered = overRow(mouseX, mouseY);
        float hover = updateHover(hovered);
        float state = Ui.motion() ? toggle.toward(booleanSetting.isValue()).update(delta)
                : toggle.snap(booleanSetting.isValue() ? 1f : 0f).get();
        drawRowSurface(hover);
        float boxW = layout().scaled(18f), boxH = layout().scaled(10f);
        Ui.toggle(controlRight(boxW), controlMidY(boxH), boxW, boxH, state, alpha());
        float textX = labelX();
        int textColor = searchMatched ? UiTheme.accentLift(alpha()) : UiTheme.text(alpha());
        Ui.titleClipRow(booleanSetting.getDisplayName(), textX, y, rowHeight(),
                controlRight(boxW) - layout().scaled(6f) - textX, nameSize(), textColor);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (overRow(mouseX, mouseY)) {
            if (button == 0) {
                booleanSetting.setValue(!booleanSetting.isValue());
                return true;
            }
            if (button == 2) {
                booleanSetting.reset();
                return true;
            }
        }
        return false;
    }
}
