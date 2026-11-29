package axelotol.screens.hud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.UiTheme;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class EnchantsHud extends AbstractHudElement {
    private static final float MIN_WIDTH = 112f;
    private static final float MAX_WIDTH = 232f;

    public EnchantsHud() {
        super("Зачарования", Anchor.BOTTOM, 0, 48, (int) MIN_WIDTH, 32, true);
        stopAnimation();
    }

    @Override
    public void tick() {
        ItemStack stack = heldEnchantedStack();
        updateVisibility(!stack.isEmpty() || isChat(mc.currentScreen));
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        if (alpha <= 0) return;

        ItemStack stack = heldEnchantedStack();
        boolean preview = stack.isEmpty();
        String itemName = preview ? "" : HudKit.cleanTextFont(stack.getName()).getString();
        List<String> enchantments = preview ? List.of("Нет зачарований") : enchantments(stack);

        float contentWidth = HudKit.headWidth(Icon.STAR, "Зачарования", itemName);
        for (String enchantment : enchantments) {
            contentWidth = Math.max(contentWidth, HudKit.w(enchantment, HudKit.TEXT));
        }
        float width = Math.clamp(contentWidth + HudKit.PAD * 2f, MIN_WIDTH, MAX_WIDTH);
        float bodyHeight = enchantments.size() * HudKit.ROW_SM;
        size(width, HudKit.listHeight(bodyHeight));

        float x = getX();
        float y = getY();
        String trailing = HudKit.clip(itemName,
                width - HudKit.headWidth(Icon.STAR, "Зачарования", null) - HudKit.GAP - HudKit.PAD,
                HudKit.LABEL);
        HudKit.Panel panel = HudKit.beginPanel(x, y, width, bodyHeight,
                Icon.STAR, "Зачарования", trailing, alpha);
        if (!panel.hasBody()) return;

        float rowY = panel.rowY;
        for (String enchantment : enchantments) {
            HudKit.row(HudKit.clip(enchantment, width - HudKit.PAD * 2f, HudKit.TEXT),
                    x + HudKit.PAD, rowY, HudKit.ROW_SM, HudKit.TEXT,
                    preview ? UiTheme.textFaint(alpha) : UiTheme.text(alpha));
            rowY += HudKit.ROW_SM;
        }
        panel.end();
    }

    private ItemStack heldEnchantedStack() {
        if (mc.player == null) return ItemStack.EMPTY;
        ItemStack mainHand = mc.player.getMainHandStack();
        if (hasEnchantments(mainHand)) return mainHand;
        ItemStack offHand = mc.player.getOffHandStack();
        return hasEnchantments(offHand) ? offHand : ItemStack.EMPTY;
    }

    private boolean hasEnchantments(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return !stack.getOrDefault(DataComponentTypes.ENCHANTMENTS, ItemEnchantmentsComponent.DEFAULT).isEmpty()
                || !stack.getOrDefault(DataComponentTypes.STORED_ENCHANTMENTS, ItemEnchantmentsComponent.DEFAULT).isEmpty();
    }

    private List<String> enchantments(ItemStack stack) {
        if (stack.isEmpty()) return List.of();
        Set<String> names = new LinkedHashSet<>();
        collect(stack.getOrDefault(DataComponentTypes.ENCHANTMENTS, ItemEnchantmentsComponent.DEFAULT), names);
        collect(stack.getOrDefault(DataComponentTypes.STORED_ENCHANTMENTS, ItemEnchantmentsComponent.DEFAULT), names);
        return new ArrayList<>(names);
    }

    private void collect(ItemEnchantmentsComponent component, Set<String> names) {
        for (var entry : component.getEnchantments()) {
            names.add(Enchantment.getName(entry, component.getLevel(entry)).getString());
        }
    }

    @Override
    public String getDisplayName() {
        return "Зачарования";
    }
}
