package axelotol.screens.hud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import axelotol.modules.impl.render.Hud;
import axelotol.util.render.Render2D;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.util.List;

public class Keystrokes extends AbstractHudElement {

    private static final float KEY = 14f;
    private static final float WIDE_H = 9f;
    private static final float GAP = 2f;

    private final Spring[] press = new Spring[7];
    private final boolean[] state = new boolean[7];
    private long lastTime = System.currentTimeMillis();

    private Hud cachedHud;
    private long lastHudCheck;

    public Keystrokes() {
        super("Keystrokes", Anchor.BOTTOM_RIGHT, 20, 20, (int) (KEY * 3 + GAP * 2),
                (int) (KEY * 2 + WIDE_H + GAP * 2), true);
        for (int i = 0; i < press.length; i++) press[i] = new Spring(0f, 24f);
        startAnimation();
    }

    private Hud hud() {
        long now = System.currentTimeMillis();
        if (cachedHud == null || now - lastHudCheck > 5000L) {
            cachedHud = Hud.getInstance();
            lastHudCheck = now;
        }
        return cachedHud;
    }

    @Override
    public void tick() {
        updateVisibility(mc.player != null && mc.world != null);
    }

    @Override
    public List<HudSetting> getSettings() {
        Hud hud = hud();
        if (hud == null) return List.of();
        return List.of(
                new HudSetting("Пробел", () -> hud.keysShowSpace.isValue(), hud.keysShowSpace::setValue),
                new HudSetting("Shift и Ctrl", () -> hud.keysShowSneak.isValue(), hud.keysShowSneak::setValue)
        );
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        if (alpha <= 0 || mc.options == null) return;
        long now = System.currentTimeMillis();
        float dt = Math.min(0.1f, (now - lastTime) / 1000f);
        lastTime = now;
        Hud hud = hud();
        boolean showSpace = hud == null || hud.keysShowSpace.isValue();
        boolean showSneak = hud != null && hud.keysShowSneak.isValue();

        state[0] = mc.options.forwardKey.isPressed();
        state[1] = mc.options.leftKey.isPressed();
        state[2] = mc.options.backKey.isPressed();
        state[3] = mc.options.rightKey.isPressed();
        state[4] = mc.options.jumpKey.isPressed();
        state[5] = mc.options.sneakKey.isPressed();
        state[6] = mc.options.sprintKey.isPressed();

        for (int i = 0; i < press.length; i++) {
            if (Ui.motion()) press[i].toward(state[i]).update(dt);
            else press[i].snap(state[i] ? 1f : 0f);
        }
        float keysW = KEY * 3f + GAP * 2f;
        float h = KEY * 2f + GAP + (showSpace ? GAP + WIDE_H : 0f) + (showSneak ? GAP + WIDE_H : 0f);
        size(keysW, h);
        float x = getX(), y = getY();
        key(x + KEY + GAP, y, KEY, KEY, label(mc.options.forwardKey), press[0].get(), alpha);
        float cursor = y + KEY + GAP;
        key(x, cursor, KEY, KEY, label(mc.options.leftKey), press[1].get(), alpha);
        key(x + KEY + GAP, cursor, KEY, KEY, label(mc.options.backKey), press[2].get(), alpha);
        key(x + (KEY + GAP) * 2f, cursor, KEY, KEY, label(mc.options.rightKey), press[3].get(), alpha);
        cursor += KEY;
        if (showSpace) {
            cursor += GAP;
            key(x, cursor, keysW, WIDE_H, label(mc.options.jumpKey), press[4].get(), alpha);
            cursor += WIDE_H;
        }
        if (showSneak) {
            float half = (keysW - GAP) * 0.5f;
            cursor += GAP;
            key(x, cursor, half, WIDE_H, label(mc.options.sneakKey), press[5].get(), alpha);
            key(x + half + GAP, cursor, half, WIDE_H, label(mc.options.sprintKey), press[6].get(), alpha);
        }
    }

    private String label(KeyBinding key) {
        String code = key.getBoundKeyTranslationKey();
        if (code.startsWith("key.keyboard.") && code.length() == 14) return code.substring(13).toUpperCase(java.util.Locale.ROOT);
        return switch (code) {
            case "key.mouse.left", "key.mouse.1" -> "M1";
            case "key.mouse.right", "key.mouse.2" -> "M2";
            case "key.mouse.middle", "key.mouse.3" -> "M3";
            case "key.keyboard.space" -> "Space";
            case "key.keyboard.left.shift", "key.keyboard.right.shift" -> "Shift";
            case "key.keyboard.left.control", "key.keyboard.right.control" -> "Ctrl";
            case "key.keyboard.left.alt", "key.keyboard.right.alt" -> "Alt";
            default -> key.getBoundKeyLocalizedText().getString();
        };
    }

    private void key(float x, float y, float w, float h, String label, float pressed, int alpha) {
        float t = Ease.clamp01(pressed);
        Render2D.pushTransform(0f, 0f, x + w * 0.5f, y + h * 0.5f, Ui.motion() ? 1f - 0.03f * t : 1f);
        Ui.fill(x, y, w, h, Ui.R_SM, UiTheme.bg(HudKit.fade(alpha, 0.84f)));
        Ui.fill(x, y, w, h, Ui.R_SM, UiTheme.mix(UiTheme.lift(HudKit.fade(alpha, 0.045f)), UiTheme.accent(alpha), t));
        Ui.hairline(x, y, w, h, Ui.R_SM, UiTheme.mix(UiTheme.line(alpha), UiTheme.accent(alpha), t));
        int on = UiTheme.onAccent(alpha);
        int color = UiTheme.mix(UiTheme.text(alpha), on, t);
        float font = h <= WIDE_H ? HudKit.LABEL : 7f;
        Ui.titleCenteredRow(Ui.clipTitle(label, w - 4f, font), x, y, w, h, font, color);
        Render2D.popTransform();
    }

    @Override
    public String getDisplayName() {
        return "Keystrokes";
    }

}
