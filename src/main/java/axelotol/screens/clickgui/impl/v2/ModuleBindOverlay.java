package axelotol.screens.clickgui.impl.v2;

import axelotol.modules.module.ModuleStructure;
import axelotol.util.bind.ModuleBind;
import axelotol.util.lang.Lang;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import org.lwjgl.glfw.GLFW;

public final class ModuleBindOverlay {

    private final Spring reveal = new Spring(0f, 15f);
    private boolean active;
    private String name = "";

    public void setActive(boolean active) {
        this.active = active;
    }

    public void update(float delta) {
        reveal.toward(active).update(delta);
    }

    public boolean isVisible() {
        return reveal.get() > 0.02f;
    }

    public void render(float vw, float vh, float guiAlpha, ModuleStructure module, GuiLayout g) {
        float show = reveal.get() * guiAlpha;
        if (show <= 0.01f) return;

        int alpha = (int) (255 * Ease.clamp01(show));
        Ui.fill(-10f, -10f, vw + 20f, vh + 20f, 0f, UiTheme.shade((int) (186 * show)));
        float eased = Ease.clamp01(reveal.get());
        float size = g.headSize;
        if (module != null) name = module.getName();
        String base = name.isEmpty() ? Lang.t("bind.prompt.plain") : Lang.t("bind.prompt") + " " + name;
        String hint = Lang.t("bind.hint");
        float w = Math.min(g.windowW - g.pad * 4f,
                Math.max(g.scaled(200f), Math.max(Ui.titleWidth(base, size), Ui.textWidth(hint, g.metaSize)) + g.scaled(42f)));
        float x = (vw - w) * 0.5f;
        float y = vh * 0.5f - g.scaled(13f) + (Ui.motion() ? (1f - eased) * g.scaled(4f) : 0f);
        Ui.titleCenteredRow(Ui.clipTitle(base, w, size), x, y, w, g.scaled(14f), size, UiTheme.text(alpha));
        Ui.textCenteredRow(Ui.clip(hint, w, g.metaSize), x, y + g.scaled(17f), w, g.scaled(11f),
                g.metaSize, UiTheme.textFaint(alpha));
    }

    public boolean handleKey(int keyCode, int eventModifiers, ModuleStructure module, Runnable onFinish) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            onFinish.run();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            ModuleBind.clear(module);
            onFinish.run();
            return true;
        }
        if (ModuleBind.isModifierKey(keyCode) || keyCode == GLFW.GLFW_KEY_UNKNOWN) {
            return true;
        }
        module.setKey(keyCode);
        module.setBindModifiers(ModuleBind.mergeCapturedModifiers(eventModifiers));
        module.setType(1);
        ModuleBind.warnConflict(module);
        onFinish.run();
        return true;
    }

    public boolean handleMouse(int button, ModuleStructure module, Runnable onFinish) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            onFinish.run();
            return true;
        }
        module.setKey(button);
        module.setBindModifiers(0);
        module.setType(0);
        onFinish.run();
        return true;
    }
}
