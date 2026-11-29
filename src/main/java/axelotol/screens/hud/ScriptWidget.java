package axelotol.screens.hud;

import net.minecraft.client.gui.DrawContext;
import axelotol.modules.module.ScriptModule;
import org.mozilla.javascript.Function;

public class ScriptWidget extends AbstractHudElement {
    private ScriptModule owner;
    private Function draw;

    public ScriptWidget(String name, int x, int y, int w, int h, ScriptModule owner, Function draw) {
        super(name, x, y, w, h, true);
        this.owner = owner;
        this.draw = draw;
    }

    public void bind(ScriptModule owner, Function draw) {
        this.owner = owner;
        this.draw = draw;
    }

    public ScriptModule owner() {
        return owner;
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        if (owner != null && draw != null) owner.drawWidget(draw, this, context, alpha);
    }
}
