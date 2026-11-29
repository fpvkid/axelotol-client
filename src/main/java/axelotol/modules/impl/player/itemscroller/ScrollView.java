package axelotol.modules.impl.player.itemscroller;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import axelotol.events.impl.HandledScreenEvent;
import axelotol.screens.hud.HudKit;
import axelotol.util.lang.LangDict;
import axelotol.util.render.Render2D;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.util.HashMap;
import java.util.Map;

public final class ScrollView {
    private final Map<Integer, Spring> matches = new HashMap<>();
    private final Spring hint = new Spring(0f, 24f);
    private final Spring shiftKey = new Spring(0f, 28f);
    private Slot hovered;
    private int left, top, width, height;
    private long lastFrame;
    private boolean ready;

    public void prepare(HandledScreenEvent event) {
        hovered = event.getSlotHover();
        left = event.getX();
        top = event.getY();
        width = event.getBackgroundWidth();
        height = event.getBackgroundHeight();
        ready = true;
    }

    public void reset() {
        matches.clear();
        hint.snap(0f);
        shiftKey.snap(0f);
        hovered = null;
        lastFrame = 0L;
        ready = false;
    }

    public void draw(HandledScreen<?> screen, boolean shift, boolean allDown, int pressed) {
        if (!ready) return;
        ready = false;
        long now = System.nanoTime();
        float dt = lastFrame == 0L ? 1f / 60f : Math.min(0.2f, (now - lastFrame) / 1_000_000_000f);
        lastFrame = now;
        hint.toward(true).update(dt);
        shiftKey.toward(shift).update(dt);
        MinecraftClient client = MinecraftClient.getInstance();
        float scale = (float) client.getWindow().getScaleFactor() / Render2D.getFixedGuiScale();
        boolean motion = Ui.motion();
        ItemStack reference = shift && hovered != null && hovered.isEnabled() && hovered.canTakeItems(client.player)
                ? hovered.getStack() : ItemStack.EMPTY;
        for (Slot slot : screen.getScreenHandler().slots) {
            boolean match = slot.isEnabled() && (slot.id == pressed || slot.hasStack() && !reference.isEmpty()
                    && slot.canTakeItems(client.player) && slot.inventory == hovered.inventory
                    && ItemStack.areItemsAndComponentsEqual(reference, slot.getStack()));
            Spring glow = matches.get(slot.id);
            if (glow == null) {
                if (!match) continue;
                glow = new Spring(0f, 28f);
                matches.put(slot.id, glow);
            }
            float reveal = Ease.outCubic(glow.toward(match).update(dt));
            if (!match && glow.idle()) {
                matches.remove(slot.id);
                continue;
            }
            if (!slot.isEnabled() || reveal <= 0.002f) continue;
            float inset = motion ? (1f - Ease.outBackSoft(reveal)) * scale : 0f;
            float x = (left + slot.x) * scale - inset;
            float y = (top + slot.y) * scale - inset;
            float size = 16f * scale + inset * 2f;
            float radius = Ui.R_SM * scale;
            int alpha = Math.round(reveal * 255f);
            Render2D.shadow(x, y, size, size, UiTheme.accent(Math.round(alpha * 0.12f)), radius, 3f * scale);
            Ui.gradientV(x, y, size, size, radius, UiTheme.accent(Math.round(alpha * 0.16f)),
                    UiTheme.accent(Math.round(alpha * 0.04f)));
            Ui.hairline(x, y, size, size, radius, UiTheme.accentLift(Math.round(alpha * 0.85f)));
        }
        drawHint(scale, allDown);
    }

    private void drawHint(float guiScale, boolean allDown) {
        String one = LangDict.tr("Стак");
        String batch = allDown ? LangDict.tr("Все одинаковые") : one;
        String drop = LangDict.tr("Выбросить одинаковые");
        String title = LangDict.tr("Колесо мыши: быстрый перенос");
        float bottom = (top + height) * guiScale;
        float room = Render2D.getFixedScaledHeight() - bottom - Ui.GAP;
        boolean compact = room < 30f;
        String line = LangDict.tr(allDown ? "Колесо вверх: стак · вниз: все одинаковые" : "Колесо: перенести стак")
                + " · Shift+Q: " + drop;
        float pad = HudKit.PAD;
        float gap = HudKit.PAD_LG;
        float controls = commandWidth(null, one) + commandWidth(null, batch) + commandWidth("Shift + Q", drop) + gap * 2f;
        float panelW = (compact ? HudKit.w(line, HudKit.META)
                : Math.max(controls, HudKit.mw(title, HudKit.TEXT) + HudKit.ICON_SM + HudKit.GAP)) + pad * 2f;
        float panelH = compact ? HudKit.BAR : HudKit.HEAD + HudKit.ROW + HudKit.PAD_SM;
        float scale = Math.min(1f, (Render2D.getFixedScaledWidth() - pad * 2f) / panelW);
        scale = Math.min(scale, Math.max(0.65f, room / panelH));
        float x = Math.clamp((left + width * 0.5f) * guiScale - panelW * scale * 0.5f,
                pad, Math.max(pad, Render2D.getFixedScaledWidth() - panelW * scale - pad));
        float y = Math.min(bottom + (compact ? 1f : Ui.GAP), Render2D.getFixedScaledHeight() - panelH * scale - 1f);
        if (Ui.motion() && !compact) y += (1f - Ease.outBackSoft(hint.get())) * Ui.GAP;
        int alpha = Math.round(hint.get() * 255f);
        Render2D.pushTransform(x, y, 0f, 0f, scale);
        try {
            HudKit.plate(0f, 0f, panelW, panelH, alpha);
            Ui.hairline(0f, 0f, panelW, panelH, HudKit.R, UiTheme.lineSoft(Math.round(alpha * 0.55f)));
            if (compact) {
                HudKit.row(line, pad, 0f, panelH, HudKit.META, UiTheme.text(alpha));
                return;
            }
            Icon.INVENTORY.drawInRow(pad, 0f, HudKit.HEAD, HudKit.ICON_SM, UiTheme.accentLift(alpha));
            HudKit.valueRow(title, pad + HudKit.ICON_SM + HudKit.GAP, 0f, HudKit.HEAD, HudKit.TEXT, UiTheme.text(alpha));
            float cursor = pad;
            cursor += command(cursor, HudKit.HEAD, null, Icon.ARROW_UP, one, 0f, alpha) + gap;
            cursor += command(cursor, HudKit.HEAD, null, Icon.EXPAND_MORE, batch, 0f, alpha) + gap;
            command(cursor, HudKit.HEAD, "Shift + Q", null, drop, shiftKey.get(), alpha);
        } finally {
            Render2D.popTransform();
        }
    }

    private float capWidth(String key) {
        return key == null ? 10f : HudKit.w(key, HudKit.META) + HudKit.PAD_SM * 3f;
    }

    private float commandWidth(String key, String label) {
        return capWidth(key) + HudKit.GAP_SM + HudKit.w(label, HudKit.META);
    }

    private float command(float x, float y, String key, Icon icon, String label, float pressed, int alpha) {
        float cap = capWidth(key);
        HudKit.keycap(x, y + 1f, cap, HudKit.ROW - 2f, pressed, alpha);
        if (key == null) icon.drawInBox(x, y + 1f, cap, HudKit.ROW - 2f, HudKit.ICON_SM, UiTheme.textDim(alpha));
        else HudKit.centerRow(key, x, cap, y, HudKit.ROW, HudKit.META, UiTheme.text(alpha));
        HudKit.row(label, x + cap + HudKit.GAP_SM, y, HudKit.ROW, HudKit.META, UiTheme.textDim(alpha));
        return commandWidth(key, label);
    }
}
