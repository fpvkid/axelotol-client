package axelotol.screens.clickgui.impl.preview;

import axelotol.modules.impl.cosmetics.EvoGeoModel;
import axelotol.modules.impl.render.KnifeSkins;
import axelotol.modules.module.ModuleStructure;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.util.render.Render2D;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

public final class KnifePreview extends TurnTable {
    public KnifePreview() {
        super(0);
    }

    @Override
    public String title() {
        return "Как это выглядит";
    }

    @Override
    public float height(GuiLayout layout) {
        return layout.scaled(118);
    }

    @Override
    public void render(DrawContext context, ModuleStructure module, float left, float top, float width, float height,
                       float mouseX, float mouseY, int alpha, GuiLayout layout) {
        PreviewStage.scene(left, top, width, height, alpha, layout);
        update();

        KnifeSkins skins = KnifeSkins.getInstance();
        String selected = skins != null ? skins.getSelectedKnifeName() : "Нет";
        EvoGeoModel model = skins != null ? skins.resolveSelectedModel() : null;

        if (model == null || "Нет".equals(selected)) {
            Ui.textCentered("Выбери нож слева", left + width / 2f, top + height / 2f,
                    layout.scaled(5.5f), UiTheme.textFaint(alpha));
            return;
        }

        Identifier slotTex = Identifier.of("axelotol",
                model.getTexture().getPath().replace("evocosmetic/melee/", "evocosmetic/melee/slot/"));
        float iconSize = Math.min(width * 0.52f, height - layout.scaled(26));
        float ix = left + (width - iconSize) * 0.5f;
        float iy = top + (height - iconSize - layout.scaled(10)) * 0.5f;
        Render2D.texture(slotTex, ix, iy, iconSize, iconSize, UiTheme.sheen(alpha));

        Ui.textCentered(selected, left + width / 2f, top + height - layout.scaled(12),
                layout.scaled(5.3f), UiTheme.text(alpha));
    }
}
