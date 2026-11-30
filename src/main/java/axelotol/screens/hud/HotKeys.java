package axelotol.screens.hud;

import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;
import axelotol.AxelotolClient;
import axelotol.modules.module.ModuleStructure;
import axelotol.util.render.icon.Icon;
import axelotol.util.bind.ModuleBind;
import axelotol.util.render.font.Fonts;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class HotKeys extends AbstractHudElement {

    private static final float MIN_WIDTH = 72f;

    private static final class Entry {
        final String name;
        final float nameWidth;
        int key;
        int modifiers;
        float keyWidth;
        float reveal;

        Entry(ModuleStructure module) {
            this.name = module.getName();
            this.nameWidth = HudKit.w(this.name, HudKit.TEXT);
            this.key = Integer.MIN_VALUE;
            bind(module);
        }

        void bind(ModuleStructure module) {
            int key = module.getKey();
            int modifiers = module.getBindModifiers();
            if (key == this.key && modifiers == this.modifiers) return;
            this.key = key;
            this.modifiers = modifiers;
            this.keyWidth = ModuleBind.getDisplayWidth(Fonts.MEDIUM, key, modifiers, HudKit.LABEL);
        }
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private final Set<String> activeKeys = new HashSet<>();
    private final List<String> removals = new ArrayList<>();
    private final Spring width = new Spring(MIN_WIDTH, 16f);
    private long lastTime = System.currentTimeMillis();

    public HotKeys() {
        super("HotKeys", Anchor.TOP_RIGHT, 138, 48, (int) MIN_WIDTH, (int) HudKit.HEAD, true);
        stopAnimation();
    }

    @Override
    public void tick() {
        var client = AxelotolClient.getInstance();
        if (client == null || client.getCore() == null || client.getCore().getModuleProvider() == null) return;

        activeKeys.clear();
        for (ModuleStructure module : client.getCore().getModuleProvider().getModuleStructures()) {
            if (module.isState() && module.getKey() != GLFW.GLFW_KEY_UNKNOWN) {
                String id = module.getName();
                activeKeys.add(id);
                Entry entry = entries.get(id);
                if (entry == null) entries.put(id, new Entry(module));
                else entry.bind(module);
            }
        }
        updateVisibility(!activeKeys.isEmpty() || !entries.isEmpty() || isChat(mc.currentScreen));
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        if (alpha <= 0) return;

        long now = System.currentTimeMillis();
        float dt = Math.min(0.1f, (now - lastTime) / 1000f);
        lastTime = now;

        removals.clear();
        float maxName = 0f;
        float maxKey = 0f;
        float extent = 0f;
        for (Map.Entry<String, Entry> item : entries.entrySet()) {
            Entry entry = item.getValue();
            float target = activeKeys.contains(item.getKey()) ? 1f : 0f;
            entry.reveal = Ease.damp(entry.reveal, target, dt, 14f);
            if (entry.reveal <= 0.01f && target == 0f) {
                removals.add(item.getKey());
                continue;
            }
            extent += entry.reveal;
            if (entry.reveal <= 0f) continue;
            maxName = Math.max(maxName, entry.nameWidth);
            maxKey = Math.max(maxKey, entry.keyWidth);
        }
        for (String id : removals) entries.remove(id);

        float target = Math.max(HudKit.headWidth(Icon.KEYBOARD, "Hotkeys", null),
                HudKit.PAD * 2f + maxName + 12f + maxKey);
        width.set(Math.max(MIN_WIDTH, target)).update(dt);

        float w = width.get();
        boolean empty = entries.isEmpty() && isChatEditMode();
        float bodyH = empty ? HudKit.ROW_SM : extent * HudKit.ROW_SM;
        float totalH = HudKit.listHeight(bodyH);

        setWidth((int) Math.ceil(w));
        setHeight((int) Math.ceil(totalH));

        float x = getX();
        float y = getY();

        HudKit.Panel panel = HudKit.beginPanel(x, y, w, bodyH, Icon.KEYBOARD, "Hotkeys", null, alpha);
        if (!panel.hasBody()) return;
        if (empty) HudKit.row("Нет активных биндов", x + HudKit.PAD, panel.rowY, HudKit.ROW_SM,
                HudKit.LABEL, UiTheme.textFaint(alpha));

        float rowY = panel.rowY;
        float right = x + w - HudKit.PAD;

        for (Entry entry : entries.values()) {
            float fade = entry.reveal;
            if (fade <= 0f) continue;
            float eased = Ease.outCubic(fade);
            int rowAlpha = HudKit.rowAlpha(alpha, fade);
            float slide = (1f - eased) * 2.5f;

            float keyX = right - entry.keyWidth;
            ModuleBind.drawDisplay(Fonts.MEDIUM, keyX,
                    HudKit.baseline(rowY, HudKit.ROW_SM, HudKit.LABEL),
                    entry.key, entry.modifiers, HudKit.LABEL, UiTheme.textDim(rowAlpha));

            float nameX = x + HudKit.PAD + slide;
            Ui.textClipRow(entry.name, nameX, rowY, HudKit.ROW_SM,
                    keyX - 10f - nameX, HudKit.TEXT, UiTheme.text(rowAlpha));

            rowY += HudKit.rowStep(fade);
        }
        panel.end();
    }

    @Override
    public String getDisplayName() {
        return "Hotkeys";
    }
}
