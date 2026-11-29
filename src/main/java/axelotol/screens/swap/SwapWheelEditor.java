package axelotol.screens.swap;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.text.Text;
import axelotol.mixin.GameRendererAccessor;
import axelotol.screens.GameOverlayScreen;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.screens.clickgui.impl.v2.SearchField;
import axelotol.screens.clickgui.impl.v2.Zones;
import axelotol.screens.hud.HudLayer;
import axelotol.screens.menu.MenuMotion;
import axelotol.util.config.impl.swap.SwapWheelConfig;
import axelotol.util.lang.Lang;
import axelotol.util.render.Render2D;
import axelotol.util.render.AfterGui;
import axelotol.util.render.icon.Icon;
import axelotol.util.render.item.ItemRender;
import axelotol.util.repository.swap.SwapEntry;
import axelotol.util.repository.swap.SwapWheel;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;

public final class SwapWheelEditor extends Screen implements GameOverlayScreen {
    private final SwapWheel wheel;
    private final SwapWheel initial;
    private final Runnable back;
    private final GuiLayout g = GuiLayout.preview();
    private final SearchField search = new SearchField();
    private final Zones actions = new Zones();
    private final MenuMotion motion = new MenuMotion();
    private final Spring scroll = new Spring(0f, 22f);
    private final List<Choice> inventory = new ArrayList<>();
    private final List<Choice> catalog = new ArrayList<>();
    private final List<Choice> visible = new ArrayList<>();
    private final Deque<SwapWheel> undo = new ArrayDeque<>();
    private final Deque<SwapWheel> redo = new ArrayDeque<>();
    private SwapWheel draft;
    private Choice pressed;
    private int dragFrom = -1;
    private boolean dragging;
    private boolean allItems;
    private boolean enterHeld;
    private int selected;
    private int cursor;
    private String notice = "";
    private long lastFrame = System.nanoTime();
    private float scale, x, y, w, h, mainW, leftX, leftW, rightX, rightW, slotsY, slotW, slotH, delta;
    private float searchY, listY, listH, rowH, footY, targetScroll, pressX, pressY;
    private float presetX, presetY, presetW, presetH;

    public SwapWheelEditor(SwapWheel wheel, Runnable back) {
        super(Text.of("AutoSwap"));
        this.wheel = wheel;
        this.back = back;
        initial = wheel.copy();
        draft = wheel.copy();
        selected = Math.max(0, draft.quickSlot());
    }

    @Override
    protected void init() {
        layout();
        loadInventory();
        if (catalog.isEmpty()) {
            for (Item item : Registries.ITEM) {
                ItemStack stack = item.getDefaultStack();
                if (!stack.isEmpty()) catalog.add(choice(SwapEntry.of(item), stack));
            }
        }
        filter();
    }

    @Override
    public void onDisplayed() {
        motion.open();
        lastFrame = System.nanoTime();
        enterHeld = false;
    }

    private void layout() {
        float vw = Render2D.getFixedScaledWidth(), vh = Render2D.getFixedScaledHeight();
        g.update(vw, vh);
        g.s = Math.min(g.s, Math.min((vw - 16f) / 520f, (vh - 16f) / 342f));
        scale = Render2D.getScaleMultiplier();
        w = g.scaled(520f);
        h = g.scaled(304f);
        x = (vw - w) * 0.5f;
        y = (vh - h - g.scaled(38f)) * 0.5f;
        mainW = g.scaled(306f);
        leftX = x + mainW + g.scaled(10f);
        leftW = g.scaled(204f);
        rightX = x + g.scaled(14f);
        rightW = mainW - g.scaled(28f);
        slotsY = y + g.scaled(125f);
        slotW = g.scaled(40f);
        slotH = g.scaled(34f);
        searchY = y + g.scaled(64f);
        listY = y + g.scaled(91f);
        footY = y + h - g.scaled(28f);
        listH = footY - g.scaled(12f) - listY;
        rowH = g.scaled(34f);
        presetW = g.scaled(320f);
        presetH = g.scaled(30f);
        presetX = x + (w - presetW) * 0.5f;
        presetY = y + h + g.scaled(8f);
        targetScroll = Math.clamp(targetScroll, 0f, Math.max(0f, rowsHeight() - listH));
    }

    private void loadInventory() {
        inventory.clear();
        if (client.player == null) return;
        for (int i = 0; i < client.player.getInventory().size(); i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            SwapEntry entry = SwapEntry.of(stack);
            if (entry != null && inventory.stream().noneMatch(row -> row.entry.same(entry))) {
                inventory.add(choice(entry, stack.copyWithCount(1)));
            }
        }
    }

    private Choice choice(SwapEntry entry, ItemStack stack) {
        return new Choice(entry, stack, stack.getName().getString(), 0);
    }

    private void filter() {
        visible.clear();
        for (Choice row : allItems ? catalog : inventory) {
            int score = search.score(row.name, row.entry.id());
            if (score >= 0) visible.add(new Choice(row.entry, row.stack, row.name, score));
        }
        visible.sort(Comparator.comparingInt(Choice::score).thenComparing(Choice::name, String.CASE_INSENSITIVE_ORDER));
        cursor = 0;
        targetScroll = 0f;
        scroll.snap(0f);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float tickDelta) {
        if (client.player == null) {
            back.run();
            return;
        }
        if (HudLayer.shouldRender(client)) HudLayer.renderBehindScreen(context, tickDelta, mouseX, mouseY, tickDelta);
        GameRendererAccessor renderer = (GameRendererAccessor) client.gameRenderer;
        renderer.getGuiRenderer().render(renderer.getFogRenderer().getFogBuffer(FogRenderer.FogType.NONE));
        AfterGui.flush();
        context.state.clear();
        layout();
        long now = System.nanoTime();
        float dt = Math.min(0.08f, (now - lastFrame) / 1_000_000_000f);
        delta = dt;
        lastFrame = now;
        motion.update(dt, Ui.motion());
        if (Ui.motion()) scroll.set(targetScroll).update(dt);
        else scroll.snap(targetScroll);
        search.update(dt);
        int alpha = motion.alpha(0f);
        float mx = mouseX / scale, my = mouseY / scale;
        Render2D.beginOverlay();
        context.getMatrices().pushMatrix();
        context.getMatrices().scale(scale, scale);
        try {
            Ui.fill(0f, 0f, Render2D.getFixedScaledWidth(), Render2D.getFixedScaledHeight(), 0f, UiTheme.shade((int) (alpha * 0.25f)));
            Ui.softShadow(x, y, mainW, h, g.scaled(6f), alpha, g.scaled(7f));
            Ui.glass(x, y, mainW, h, g.scaled(6f), alpha);
            Ui.softShadow(leftX, y, leftW, h, g.scaled(6f), alpha, g.scaled(7f));
            Ui.glass(leftX, y, leftW, h, g.scaled(6f), alpha);
            actions.begin(y, presetY + presetH);
            head(mx, my, alpha);
            slots(context, mx, my, motion.alpha(0.04f));
            items(context, mx, my, motion.alpha(0.025f));
            footer(mx, my, alpha);
            presets(mx, my, motion.alpha(0.06f));
            if (dragging && pressed != null) {
                ItemRender.drawItemCenteredWithContext(context, pressed.stack, mx, my, g.scaled(1.05f), alpha / 255f);
            }
            Render2D.flushBatches();
        } finally {
            context.getMatrices().popMatrix();
            Render2D.endOverlay();
        }
        if (client.currentScreen == this) motion.finish();
    }

    private void head(float mx, float my, int alpha) {
        Ui.titleRow("AutoSwap", rightX, y + g.scaled(10f), g.scaled(16f), g.headSize, UiTheme.text(alpha));
        Ui.textRow(Lang.t("swap.editor.title"), rightX, y + g.scaled(26f), g.scaled(10f), g.metaSize, UiTheme.textFaint(alpha));
        float by = y + g.scaled(12f);
        button("undo", "", Icon.BACK, x + mainW - g.scaled(56f), by, g.scaled(20f), g.scaled(20f), !undo.isEmpty(), false, mx, my, alpha);
        button("redo", "", Icon.CHEVRON_RIGHT, x + mainW - g.scaled(32f), by, g.scaled(20f), g.scaled(20f), !redo.isEmpty(), false, mx, my, alpha);
        Ui.titleRow(Lang.t("swap.wheel.title"), leftX + g.scaled(14f), y + g.scaled(10f), g.scaled(16f), g.headSize, UiTheme.text(alpha));
        Ui.textRow(Lang.t("swap.editor.hint"), leftX + g.scaled(14f), y + g.scaled(27f), g.scaled(10f), g.microSize, UiTheme.textFaint(alpha));
        button("cancel", "", Icon.CLOSE, leftX + leftW - g.scaled(30f), by, g.scaled(18f), g.scaled(18f), true, false, mx, my, alpha);
    }

    private void slots(DrawContext context, float mx, float my, int alpha) {
        int target = dragging ? slotAt(mx, my) : -1;
        for (int i = 0; i < SwapWheel.CAPACITY; i++) {
            float sx = slotX(i), sy = slotY(i);
            SwapEntry entry = draft.at(i);
            boolean over = Ui.hit(mx, my, sx, sy, slotW, slotH);
            boolean active = i == selected || i == target;
            float hover = actions.hover("slot." + i, over, delta);
            Ui.row(sx, sy, slotW, slotH, g.scaled(4f), alpha, Ui.motion() ? hover : over ? 1f : 0f, active ? 1f : 0f);
            if (active) Ui.fill(sx, sy, slotW, slotH, g.scaled(4f), UiTheme.accentWash(alpha, 0.09f));
            Ui.titleRow(String.valueOf(i + 1), sx + g.scaled(3f), sy, g.scaled(9f),
                    g.microSize, active ? UiTheme.text(alpha) : UiTheme.textGhost(alpha));
            if (i == draft.quickSlot()) Icon.PIN.drawInRow(sx + slotW - g.scaled(10f), sy, g.scaled(9f), g.iconSm, UiTheme.iconOn(alpha));
            if (entry == null) {
                Ui.textCenteredRow("+", sx, sy, slotW, slotH, g.headSize, UiTheme.textGhost(alpha));
            } else {
                ItemRender.drawItemCenteredWithContext(context, entry.display(client.player), sx + slotW * 0.5f,
                        sy + slotH * 0.5f, g.scaled(1.12f), alpha / 255f);
            }
        }
        float center = leftX + leftW * 0.5f;
        SwapEntry entry = draft.at(selected);
        Ui.textCenteredRow(Lang.t("swap.slot") + " " + (selected + 1), center - g.scaled(32f), slotsY - g.scaled(24f),
                g.scaled(64f), g.scaled(10f), g.microSize, UiTheme.textFaint(alpha));
        if (entry != null) ItemRender.drawItemCenteredWithContext(context, entry.display(client.player), center,
                slotsY + g.scaled(2f), g.scaled(1.6f), alpha / 255f);
        else Icon.HAND.drawCentered(center, slotsY + g.scaled(2f), g.scaled(18f), UiTheme.textGhost(alpha));
        float contentX = leftX + g.scaled(14f), contentW = leftW - g.scaled(28f);
        Ui.divider(contentX, y + g.scaled(211f), contentW, alpha);
        String name = entry == null ? Lang.t("swap.empty.slot") : entry.display(client.player).getName().getString();
        Ui.titleCenteredRow(Ui.clipTitle(name, contentW, g.settingNameSize), contentX, y + g.scaled(217f), contentW,
                g.scaled(14f), g.settingNameSize, UiTheme.text(alpha));
        int count = entry == null ? 0 : entry.count(client.player);
        String status = entry == null ? Lang.t("swap.add.hint") : count == 0 ? Lang.t("swap.missing")
                : Lang.t("swap.available") + " " + count;
        Ui.textCenteredRow(status, contentX, y + g.scaled(232f), contentW, g.scaled(11f), g.metaSize,
                entry != null && count == 0 ? UiTheme.bad(alpha) : UiTheme.textFaint(alpha));
        button("quick", Lang.t("swap.make.quick"), Icon.PIN, contentX, y + g.scaled(251f), contentW - g.scaled(30f),
                g.scaled(20f), entry != null, selected == draft.quickSlot(), mx, my, alpha);
        button("remove", "", Icon.CLOSE, contentX + contentW - g.scaled(24f), y + g.scaled(251f),
                g.scaled(24f), g.scaled(20f), entry != null, false, mx, my, alpha);
        button("clear", Lang.t("swap.clear.all"), null, contentX, y + h - g.scaled(24f), contentW,
                g.scaled(16f), !draft.isEmpty(), false, mx, my, alpha);
    }

    private void items(DrawContext context, float mx, float my, int alpha) {
        float sourceY = y + g.scaled(41f);
        button("inventory", Lang.t("swap.inventory"), null, rightX, sourceY, g.scaled(76f), g.scaled(18f), true, !allItems, mx, my, alpha);
        button("catalog", Lang.t("swap.catalog"), null, rightX + g.scaled(80f), sourceY, g.scaled(84f), g.scaled(18f), true, allItems, mx, my, alpha);
        button("refresh", "", Icon.SYNC, rightX + rightW - g.scaled(20f), sourceY, g.scaled(20f),
                g.scaled(18f), true, false, mx, my, alpha);
        search.render(rightX, searchY, rightW, g.scaled(21f), mx, my, alpha, Lang.t("swap.search"), g);
        context.enableScissor((int) Math.floor(rightX), (int) Math.floor(listY),
                (int) Math.ceil(rightX + rightW), (int) Math.ceil(listY + listH));
        Ui.clipStart(rightX, listY, rightW, listH);
        if (visible.isEmpty()) {
            Ui.titleCenteredRow(Lang.t("modules.empty"), rightX, listY + listH * 0.4f, rightW,
                    g.scaled(13f), g.settingValueSize, UiTheme.text(alpha));
            Ui.textCenteredRow(Lang.t(!allItems && search.isEmpty() ? "swap.inventory.empty" : "swap.search.empty"),
                    rightX, listY + listH * 0.4f + g.scaled(16f), rightW, g.scaled(11f), g.microSize, UiTheme.textFaint(alpha));
        }
        int hover = rowAt(mx, my);
        float cellW = (rightW - g.scaled(6f)) * 0.5f;
        for (int i = 0; i < visible.size(); i++) {
            float ry = listY + (i / 2) * rowH - scroll.get();
            if (ry + rowH < listY || ry > listY + listH) continue;
            float rx = rightX + (i % 2) * (cellW + g.scaled(6f));
            Choice row = visible.get(i);
            int used = draft.indexOf(row.entry);
            boolean focused = search.isFocused() && cursor == i;
            float amount = actions.hover("item." + i, hover == i, delta);
            Ui.row(rx, ry, cellW, rowH - g.scaled(2f), g.scaled(3f), alpha,
                    Ui.motion() ? amount : hover == i ? 1f : 0f, focused ? 1f : 0f);
            ItemRender.drawItemCenteredWithContext(context, row.stack, rx + g.scaled(15f), ry + rowH * 0.5f, g.scaled(1.08f), alpha / 255f);
            float tx = rx + g.scaled(31f), textW = cellW - g.scaled(35f);
            Ui.titleClipRow(row.name, tx, ry + g.scaled(5f), g.scaled(12f), textW, g.settingValueSize, UiTheme.text(alpha));
            int count = row.entry.count(client.player);
            String status = used >= 0 ? Lang.t("swap.slot") + " " + (used + 1)
                    : count == 0 ? Lang.t("swap.missing") : Lang.t("swap.available") + " " + count;
            Ui.textClipRow(status, tx, ry + g.scaled(18f), g.scaled(10f), textW, g.microSize,
                    used >= 0 ? UiTheme.iconOn(alpha) : UiTheme.textFaint(alpha));
        }
        Ui.clipEnd();
        context.disableScissor();
        Ui.scrollbar(rightX + rightW - g.scaled(1f), listY, listH, rowsHeight(), scroll.get(), g.scaled(1.5f), alpha);
    }

    private void presets(float mx, float my, int alpha) {
        Ui.softShadow(presetX, presetY, presetW, presetH, g.scaled(6f), alpha, g.scaled(4f));
        Ui.glass(presetX, presetY, presetW, presetH, g.scaled(6f), alpha);
        Ui.textRow(Lang.t("swap.presets"), presetX + g.scaled(12f), presetY, presetH, g.metaSize, UiTheme.textFaint(alpha));
        float bx = presetX + g.scaled(66f), bw = g.scaled(80f);
        String[] labels = {"swap.anarchy", "swap.crystals", "swap.pvp"};
        for (int i = 0; i < labels.length; i++) {
            button("preset" + i, Lang.t(labels[i]), null, bx + i * (bw + g.scaled(2f)),
                    presetY + g.scaled(5f), bw, g.scaled(20f), true, false, mx, my, alpha);
        }
    }

    private void footer(float mx, float my, int alpha) {
        Ui.divider(rightX, footY - g.scaled(5f), rightW, alpha);
        String hint = notice.isEmpty() ? Lang.t(draft.same(initial) ? "swap.save.hint" : "swap.pending") : notice;
        Ui.textClipRow(hint, rightX, footY, g.scaled(19f), rightW - g.scaled(137f), g.microSize,
                notice.isEmpty() ? UiTheme.textFaint(alpha) : UiTheme.bad(alpha));
        float saveX = rightX + rightW - g.scaled(72f);
        button("cancel", Lang.t("swap.cancel"), null, saveX - g.scaled(60f), footY, g.scaled(54f), g.scaled(19f), true, false, mx, my, alpha);
        button("save", Lang.t("swap.save"), null, saveX, footY, g.scaled(72f), g.scaled(19f), true, true, mx, my, alpha);
    }

    private void button(String id, String label, Icon icon, float bx, float by, float bw, float bh,
                        boolean enabled, boolean active, float mx, float my, int alpha) {
        if (enabled) actions.add(id, bx, by, bw, bh);
        boolean over = enabled && Ui.hit(mx, my, bx, by, bw, bh);
        float hover = actions.hover(id, over, delta);
        int a = enabled ? alpha : (int) (alpha * 0.35f);
        boolean primary = id.equals("save");
        boolean tab = id.equals("inventory") || id.equals("catalog");
        if (primary) Ui.activeFill(bx, by, bw, bh, g.scaled(3f), a);
        else if (active) Ui.fill(bx, by, bw, bh, g.scaled(3f), UiTheme.accentWash(a, 0.12f));
        else if (!label.isEmpty() && !tab && !id.equals("clear") && !id.startsWith("preset")) Ui.card(bx, by, bw, bh, g.scaled(3f), a);
        Ui.hover(bx, by, bw, bh, g.scaled(3f), a, Ui.motion() ? hover : over ? 1f : 0f);
        int color = primary ? UiTheme.onAccent(a) : active ? UiTheme.text(a) : UiTheme.textDim(a);
        float iconW = icon == null ? 0f : g.iconSm + (label.isEmpty() ? 0f : g.scaled(4f));
        String text = Ui.clipTitle(label, bw - iconW - g.scaled(8f), g.metaSize);
        float start = bx + (bw - iconW - Ui.titleWidth(text, g.metaSize)) * 0.5f;
        if (icon != null) icon.drawInRow(start, by, bh, g.iconSm, color);
        Ui.titleRow(text, start + iconW, by, bh, g.metaSize, color);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (motion.closing()) return true;
        float mx = (float) click.x() / scale, my = (float) click.y() / scale;
        String query = search.query();
        if (search.mouseClicked(mx, my, click.button(), rightX, searchY, rightW, g.scaled(21f), g)) {
            if (!query.equals(search.query())) filter();
            return true;
        }
        search.setFocused(false);
        Zones.Zone action = actions.at(mx, my);
        if (click.button() == 0 && action != null) {
            act(action.id());
            return true;
        }
        int slot = slotAt(mx, my);
        if (slot >= 0) {
            selected = slot;
            if (click.button() == 1) edit(() -> draft.remove(slot));
            else if (click.button() == 2) edit(() -> draft.setQuick(slot));
            else if (click.button() == 0 && draft.at(slot) != null) {
                press(choice(draft.at(slot), draft.at(slot).display(client.player)), slot, mx, my);
            }
            return true;
        }
        int row = rowAt(mx, my);
        if (click.button() == 0 && row >= 0) {
            cursor = row;
            press(visible.get(row), -1, mx, my);
            return true;
        }
        return true;
    }

    private void act(String id) {
        switch (id) {
            case "save" -> save();
            case "cancel" -> close();
            case "undo" -> undo(false);
            case "redo" -> undo(true);
            case "quick" -> edit(() -> draft.setQuick(selected));
            case "remove" -> edit(() -> draft.remove(selected));
            case "clear" -> edit(draft::clear);
            case "inventory", "catalog" -> {
                allItems = id.equals("catalog");
                filter();
            }
            case "refresh" -> {
                loadInventory();
                filter();
            }
            case "preset0" -> preset(0);
            case "preset1" -> preset(1);
            case "preset2" -> preset(2);
        }
    }

    private void press(Choice row, int from, float mx, float my) {
        pressed = row;
        dragFrom = from;
        dragging = false;
        pressX = mx;
        pressY = my;
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        float mx = (float) click.x() / scale, my = (float) click.y() / scale;
        if (search.mouseDragged(mx, rightX, g)) return true;
        if (pressed == null || click.button() != 0) return false;
        float dx = mx - pressX, dy = my - pressY;
        dragging |= dx * dx + dy * dy >= g.scaled(3f) * g.scaled(3f);
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        search.release();
        if (pressed == null || click.button() != 0) return true;
        float mx = (float) click.x() / scale, my = (float) click.y() / scale;
        int target = slotAt(mx, my);
        if (dragging && target >= 0) {
            if (dragFrom >= 0) edit(() -> draft.swap(dragFrom, target));
            else edit(() -> draft.put(target, pressed.entry));
            selected = target;
        } else if (!dragging && dragFrom < 0) {
            int row = rowAt(mx, my);
            if (row >= 0 && visible.get(row).entry.same(pressed.entry)) assign(pressed.entry);
        }
        releaseDrag();
        return true;
    }

    private void releaseDrag() {
        pressed = null;
        dragging = false;
        dragFrom = -1;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (motion.closing()) return true;
        float mx = (float) mouseX / scale, my = (float) mouseY / scale;
        if (!Ui.hit(mx, my, rightX, listY, rightW, listH)) return true;
        targetScroll = Math.max(0f, Math.min(Math.max(0f, rowsHeight() - listH), targetScroll - (float) vertical * rowH * 2f));
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (motion.closing()) return true;
        int key = input.key();
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (enterHeld) return true;
            enterHeld = true;
        }
        boolean ctrl = (input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0;
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (pressed != null) {
                releaseDrag();
            } else if (search.isFocused() || !search.isEmpty()) {
                search.reset();
                filter();
            } else close();
            return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_F) {
            releaseDrag();
            search.selectAll();
            return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_S) {
            save();
            return true;
        }
        if (search.isFocused()) {
            if (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP) {
                cursor = Math.max(0, Math.min(visible.size() - 1, cursor + (key == GLFW.GLFW_KEY_DOWN ? 1 : -1)));
                float top = (cursor / 2) * rowH;
                targetScroll = Math.max(0f, Math.min(top, Math.max(targetScroll, top + rowH - listH)));
            } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                if (!visible.isEmpty()) {
                    assign(visible.get(cursor).entry);
                    search.selectAll();
                }
            } else {
                String query = search.query();
                search.keyPressed(key, input.modifiers());
                if (!query.equals(search.query())) filter();
            }
            return true;
        }
        if (ctrl && (key == GLFW.GLFW_KEY_Z || key == GLFW.GLFW_KEY_Y)) {
            undo(key == GLFW.GLFW_KEY_Y || (input.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0);
        } else if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_8) selected = key - GLFW.GLFW_KEY_1;
        else if (key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_BACKSPACE) edit(() -> draft.remove(selected));
        else if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT) selected = Math.floorMod(selected + (key == GLFW.GLFW_KEY_LEFT ? -1 : 1), SwapWheel.CAPACITY);
        else if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) selected = Math.floorMod(selected + (key == GLFW.GLFW_KEY_UP ? -1 : 1), SwapWheel.CAPACITY);
        else if (key == GLFW.GLFW_KEY_TAB) search.setFocused(true);
        return true;
    }

    @Override
    public boolean keyReleased(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER) enterHeld = false;
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (motion.closing()) return true;
        if (search.charTyped((char) input.codepoint())) filter();
        return true;
    }

    private void assign(SwapEntry entry) {
        edit(() -> draft.put(selected, entry));
        for (int i = 1; i < SwapWheel.CAPACITY; i++) {
            int next = (selected + i) % SwapWheel.CAPACITY;
            if (draft.at(next) == null) {
                selected = next;
                break;
            }
        }
    }

    private void edit(Runnable action) {
        SwapWheel before = draft.copy();
        action.run();
        releaseDrag();
        if (draft.same(before)) return;
        undo.push(before);
        while (undo.size() > 32) undo.removeLast();
        redo.clear();
        notice = "";
    }

    private void undo(boolean forward) {
        releaseDrag();
        Deque<SwapWheel> source = forward ? redo : undo, target = forward ? undo : redo;
        if (source.isEmpty()) return;
        target.push(draft.copy());
        draft = source.pop();
        notice = "";
    }

    private void preset(int index) {
        Item[] items = switch (index) {
            case 0 -> new Item[]{Items.TOTEM_OF_UNDYING, Items.ENCHANTED_GOLDEN_APPLE, Items.SHIELD, Items.ENDER_PEARL, Items.CHORUS_FRUIT};
            case 1 -> new Item[]{Items.TOTEM_OF_UNDYING, Items.END_CRYSTAL, Items.RESPAWN_ANCHOR, Items.GLOWSTONE, Items.OBSIDIAN, Items.GOLDEN_APPLE};
            default -> new Item[]{Items.TOTEM_OF_UNDYING, Items.SHIELD, Items.GOLDEN_APPLE, Items.CROSSBOW, Items.ENDER_PEARL};
        };
        List<SwapEntry> entries = new ArrayList<>();
        for (Item item : items) entries.add(SwapEntry.of(item));
        edit(() -> draft.applyPreset(entries));
        selected = 0;
    }

    private void save() {
        if (!draft.same(initial)) {
            SwapWheel before = wheel.copy();
            wheel.replace(draft);
            if (!SwapWheelConfig.getInstance().save()) {
                wheel.replace(before);
                notice = Lang.t("swap.save.failed");
                return;
            }
        }
        close();
    }

    private float slotX(int index) {
        return leftX + leftW * 0.5f + WheelLayout.x(index, g.s * 0.82f) - slotW * 0.5f;
    }

    private float slotY(int index) {
        return slotsY + WheelLayout.y(index, g.s * 0.82f) - slotH * 0.5f;
    }

    private int slotAt(float mx, float my) {
        for (int i = 0; i < SwapWheel.CAPACITY; i++) if (Ui.hit(mx, my, slotX(i), slotY(i), slotW, slotH)) return i;
        return -1;
    }

    private int rowAt(float mx, float my) {
        if (!Ui.hit(mx, my, rightX, listY, rightW, listH)) return -1;
        float cellW = (rightW - g.scaled(6f)) * 0.5f;
        int col = mx >= rightX + cellW + g.scaled(6f) ? 1 : 0;
        if (col == 0 && mx >= rightX + cellW) return -1;
        int index = (int) ((my - listY + scroll.get()) / rowH) * 2 + col;
        return index >= 0 && index < visible.size() ? index : -1;
    }

    private float rowsHeight() {
        return ((visible.size() + 1) / 2) * rowH;
    }

    @Override
    public void close() {
        releaseDrag();
        search.setFocused(false);
        motion.leave(back, true);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private record Choice(SwapEntry entry, ItemStack stack, String name, int score) {}
}
