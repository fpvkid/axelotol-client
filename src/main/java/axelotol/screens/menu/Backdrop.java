package axelotol.screens.menu;

import net.minecraft.util.Identifier;
import axelotol.screens.hud.HudKit;
import axelotol.util.config.impl.client.ClientConfig;
import axelotol.util.render.Render2D;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

public final class Backdrop {
    private static final Identifier SCENE = Identifier.of("axelotol", "textures/menu/mainmenu.png");
    private static final Backdrop INSTANCE = new Backdrop();
    private final Spring panX = new Spring(0f, 5f), panY = new Spring(0f, 5f);

    private Backdrop() {}

    public static Backdrop get() {
        return INSTANCE;
    }

    public void render(float fade, float mx, float my, float dt) {
        float w = Render2D.getFixedScaledWidth(), h = Render2D.getFixedScaledHeight();
        int a = Math.round(255f * Ease.clamp01(fade));
        if (a <= 2) return;
        boolean motion = Ui.motion();
        panX.set(mx < 0f ? 0f : Math.clamp(mx / w * 2f - 1f, -1f, 1f));
        panY.set(my < 0f ? 0f : Math.clamp(my / h * 2f - 1f, -1f, 1f));
        float dx = motion ? panX.update(dt) * w * -0.004f : panX.snap(0f).get();
        float dy = motion ? panY.update(dt) * h * -0.004f : panY.snap(0f).get();
        Render2D.pushTransform(dx, dy, w * 0.5f, h * 0.5f, motion ? 1.018f : 1f);
        try {
            Render2D.backgroundImage(0f, 0f, w, h, a / 255f);
        } finally {
            Render2D.popTransform();
        }
        Ui.fill(0f, 0f, w, h, 0f, UiTheme.bg((int) (a * 0.64f)));
        Ui.gradientV(0f, 0f, w, h, 0f, UiTheme.shade(0), UiTheme.shade((int) (a * 0.18f)));
    }

    public void renderScene(float fade, float mx, float my, float dt) {
        float vw = Render2D.getFixedScaledWidth(), vh = Render2D.getFixedScaledHeight();
        int a = Math.round(255f * Ease.clamp01(fade));
        if (a <= 2) return;
        panX.set(mx < 0f ? 0f : Math.clamp(mx / vw * 2f - 1f, -1f, 1f));
        panY.set(my < 0f ? 0f : Math.clamp(my / vh * 2f - 1f, -1f, 1f));
        float dx = Ui.motion() ? panX.update(dt) * -3f : panX.snap(0f).get();
        float dy = Ui.motion() ? panY.update(dt) * -2f : panY.snap(0f).get();
        float zoom = Math.max(vw / 2560f, vh / 1440f) * 1.025f;
        float w = 2560f * zoom, h = 1440f * zoom;
        Render2D.textureSmooth(SCENE, (vw - w) * 0.5f + dx, (vh - h) * 0.5f + dy, w, h, UiTheme.alpha(0xFFFFFFFF, a));
        Ui.fill(0f, 0f, vw, vh, 0f, UiTheme.alpha(0xFF0C0C0E, (int) (a * 0.26f)));
        Ui.gradientV(0f, 0f, vw, vh * 0.5f, 0f, UiTheme.alpha(0xFF0C0C0E, (int) (a * 0.48f)), 0x000C0C0E);
        Ui.gradientV(0f, vh * 0.5f, vw, vh * 0.5f, 0f, 0x000C0C0E, UiTheme.alpha(0xFF0C0C0E, (int) (a * 0.68f)));
    }

    public static void hudGlass(float x, float y, float w, float h, float r, int a) {
        if (a <= 1 || w <= 0f || h <= 0f) return;
        if (UiTheme.isLight()) {
            Ui.glass(x, y, w, h, r, a);
            return;
        }
        Ui.softShadow(x, y, w, h, r, HudKit.fade(a, 0.5f), 2f);
        if (Render2D.isBlurEnabled() && ClientConfig.getInstance().isGuiBlur()) {
            Render2D.blur(x, y, w, h, 18f, r, UiTheme.sheen(a));
        }
        Ui.gradientV(x, y, w, h, r, UiTheme.alpha(0xFF19191D, HudKit.fade(a, 0.94f)), UiTheme.alpha(0xFF101012, HudKit.fade(a, 0.97f)));
        Ui.hairline(x, y, w, h, r, UiTheme.sheen(HudKit.fade(a, 0.09f)));
    }
}
