package axelotol.screens.clickgui.impl.preview;

import net.minecraft.client.gui.DrawContext;
import axelotol.modules.impl.render.Hud;
import axelotol.modules.module.ModuleStructure;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.screens.hud.Compass;
import axelotol.screens.hud.HudKit;
import axelotol.util.render.Render2D;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

public final class HudPreview implements SettingPreview {
    @Override
    public String title() {
        return "Пример HUD";
    }

    @Override
    public float height(GuiLayout layout) {
        return layout.scaled(88f);
    }

    @Override
    public void render(DrawContext context, ModuleStructure module, float left, float top, float width, float height,
                       float mouseX, float mouseY, int alpha, GuiLayout layout) {
        if (!(module instanceof Hud hud)) return;
        Ui.inset(left, top, width, height, layout.radiusRow, alpha);
        float scale = Math.min((width - layout.scaled(10f)) / 232f, (height - layout.scaled(18f)) / 66f);
        float originX = left + (width - 232f * scale) * 0.5f;
        float originY = top + layout.scaled(5f);
        Render2D.pushTransform(originX, originY, 0f, 0f, scale);
        int compassAlpha = hud.interfaceSettings.isSelected("Compass") ? alpha : HudKit.fade(alpha, 0.25f);
        Compass.draw(68f, 2f, 96f, -145f, compassAlpha);
        int listAlpha = hud.interfaceSettings.isSelected("HotKeys") ? alpha : HudKit.fade(alpha, 0.25f);
        HudKit.Panel panel = HudKit.beginPanel(6f, 30f, 100f, HudKit.ROW_SM * 2f, Icon.KEYBOARD, "Hotkeys", null, listAlpha);
        if (panel.hasBody()) {
            bind("Sprint", "R", 6f, panel.rowY, 100f, listAlpha);
            bind("Zoom", "C", 6f, panel.rowY + HudKit.ROW_SM, 100f, listAlpha);
            panel.end();
        }
        int targetAlpha = hud.interfaceSettings.isSelected("TargetHud") ? alpha : HudKit.fade(alpha, 0.25f);
        HudKit.plate(118f, 30f, 108f, 32f, targetAlpha);
        Icon.PERSON.drawInBox(123f, 37f, 18f, 18f, 13f, UiTheme.icon(targetAlpha));
        HudKit.row("Player", 146f, 33f, 9f, HudKit.TEXT, UiTheme.text(targetAlpha));
        HudKit.rightRow("18.5", 222f, 33f, 9f, HudKit.TEXT, UiTheme.good(targetAlpha));
        HudKit.ghostMeter(146f, 46f, 76f, 2f, 0.925f, 1f, UiTheme.good(targetAlpha), targetAlpha);
        HudKit.rightRow("3.2m", 222f, 51f, 8f, HudKit.LABEL, UiTheme.textFaint(targetAlpha));
        Render2D.flushBatches();
        Render2D.popTransform();
        String hint = axelotol.util.lang.LangDict.tr("Чат: перетащить / ПКМ: настроить");
        Ui.textCenteredRow(Ui.clip(hint, width - layout.scaled(10f), layout.metaSize),
                left, top + height - layout.scaled(12f), width, layout.scaled(10f), layout.metaSize, UiTheme.textFaint(alpha));
    }

    private static void bind(String name, String key, float left, float top, float width, int alpha) {
        HudKit.row(name, left + HudKit.PAD, top, HudKit.ROW_SM, HudKit.TEXT, UiTheme.text(alpha));
        HudKit.rightRow(key, left + width - HudKit.PAD, top, HudKit.ROW_SM, HudKit.LABEL, UiTheme.textDim(alpha));
    }
}
