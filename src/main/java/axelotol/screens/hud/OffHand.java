package axelotol.screens.hud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import axelotol.modules.impl.render.Hud;
import axelotol.util.render.icon.Icon;
import axelotol.util.lang.LangDict;
import axelotol.util.lang.Language;
import axelotol.util.render.item.ItemRender;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.UiTheme;

import java.util.List;

public class OffHand extends AbstractHudElement {

    private static final float HEIGHT = HudKit.BAR;
    private static final float MIN_WIDTH = 46f;
    private static final float ICON_SCALE = 0.66f;

    private final Spring width = new Spring(MIN_WIDTH, 17f);
    private long lastTime = System.currentTimeMillis();

    private Hud cachedHud;
    private long lastHudCheck;

    private net.minecraft.text.Text nameStack;
    private net.minecraft.text.Text resolvedName;
    private net.minecraft.text.Text emptyText;
    private Language emptyLanguage;

    private Item countItem;
    private long lastCount;
    private int countTotal;
    private String countText = "x0";

    public OffHand() {
        super("OffHand", Anchor.BOTTOM, -85, 80, 70, (int) HEIGHT, true);
        startAnimation();
    }

    @Override
    public void tick() {
        if (mc.player == null || mc.world == null) return;
        ItemStack stack = mc.player.getStackInHand(Hand.OFF_HAND);
        Hud hud = hud();
        boolean showEmpty = hud == null || hud.offhandShowEmpty.isValue();
        updateVisibility(!stack.isEmpty() || isChat(mc.currentScreen) || showEmpty);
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
    public List<HudSetting> getSettings() {
        Hud hud = hud();
        if (hud == null) return List.of();
        return List.of(
                new HudSetting("Иконка", () -> hud.offhandShowIcon.isValue(), hud.offhandShowIcon::setValue),
                new HudSetting("Количество", () -> hud.offhandShowCount.isValue(), hud.offhandShowCount::setValue),
                new HudSetting("Показывать пустую", () -> hud.offhandShowEmpty.isValue(),
                        hud.offhandShowEmpty::setValue)
        );
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        if (alpha <= 0) return;

        long now = System.currentTimeMillis();
        float dt = Math.min(0.1f, (now - lastTime) / 1000f);
        lastTime = now;

        ItemStack stack = mc.player == null ? ItemStack.EMPTY : mc.player.getStackInHand(Hand.OFF_HAND);
        boolean empty = stack.isEmpty();

        net.minecraft.text.Text name;
        String value;
        float durability = -1f;

        if (empty) {
            name = emptyName();
            value = "";
        } else {
            name = name(stack);
            if (stack.isDamageable() && stack.getDamage() > 0) {
                int max = stack.getMaxDamage();
                durability = Ease.clamp01((max - stack.getDamage()) / (float) max);
                value = HudKit.percent(durability);
            } else {
                value = count(mc.player, stack.getItem());
            }
        }

        Hud hud = hud();
        boolean drawIcon = hud == null || hud.offhandShowIcon.isValue();
        boolean drawValue = (hud == null || hud.offhandShowCount.isValue()) && !value.isEmpty();

        float iconW = drawIcon ? 16f * ICON_SCALE : 0f;
        float iconGap = drawIcon ? HudKit.GAP : 0f;
        float nameW = HudKit.w(name, HudKit.TEXT);
        float valueW = drawValue ? HudKit.w(value, HudKit.TEXT) + HudKit.GAP * 2f : 0f;

        float w = width.set(Math.min(172f, Math.max(MIN_WIDTH, HudKit.PAD * 2f + iconW + iconGap + nameW + valueW))).update(dt);
        float x = getX();
        float y = getY();
        size(w, HEIGHT);

        HudKit.plate(x, y, w, HEIGHT, alpha);

        float cursor = x + HudKit.PAD;
        if (drawIcon) {
            if (empty) {
                Icon.HAND.drawInRow(cursor, y, HEIGHT, HudKit.ICON_SM, UiTheme.icon(HudKit.fade(alpha, 0.6f)));
            } else {
                ItemRender.drawItemWithContext(context, stack, cursor, y + (HEIGHT - iconW) * 0.5f,
                        ICON_SCALE, alpha / 255f);
            }
            cursor += iconW + iconGap;
        }

        HudKit.clipStart(cursor, y, Math.max(0f, x + w - HudKit.PAD - valueW - cursor), HEIGHT);
        HudKit.row(name, cursor, y, HEIGHT, HudKit.TEXT, empty ? UiTheme.textFaint(alpha) : UiTheme.text(alpha));
        HudKit.clipEnd();

        if (drawValue) {
            int color = durability >= 0f ? UiTheme.gauge(durability, alpha) : UiTheme.accent(alpha);
            HudKit.rightRow(value, x + w - HudKit.PAD, y, HEIGHT, HudKit.TEXT, color);
        } else if (durability >= 0f) {
            HudKit.meter(x + HudKit.R, y + HEIGHT - 1.7f, w - HudKit.R * 2f, 1f, durability,
                    UiTheme.gauge(durability, alpha), HudKit.fade(alpha, 0.85f));
        }
    }

    private net.minecraft.text.Text emptyName() {
        Language language = Language.active();
        if (emptyText == null || emptyLanguage != language) {
            emptyLanguage = language;
            emptyText = net.minecraft.text.Text.literal(LangDict.tr("Пусто"));
        }
        return emptyText;
    }

    private net.minecraft.text.Text name(ItemStack stack) {
        net.minecraft.text.Text raw = stack.getName();
        if (raw == nameStack && resolvedName != null) return resolvedName;
        nameStack = raw;
        net.minecraft.text.Text clean = HudKit.cleanTextFont(raw);
        if (clean == null || clean.getString().trim().isEmpty()) clean = stack.getItem().getName();
        resolvedName = clean;
        return clean;
    }

    private String count(PlayerEntity player, Item item) {
        if (player == null || item == null) return "x0";
        long now = System.currentTimeMillis();
        if (item == countItem && now - lastCount < 200L) return countText;
        countItem = item;
        lastCount = now;
        int total = 0;
        var inventory = player.getInventory();
        for (int i = 0, size = inventory.size(); i < size; i++) {
            ItemStack slot = inventory.getStack(i);
            if (!slot.isEmpty() && slot.getItem() == item) total += slot.getCount();
        }
        if (total != countTotal || countText == null) {
            countTotal = total;
            countText = "x" + total;
        }
        return countText;
    }

    @Override
    public String getDisplayName() {
        return "OffHand";
    }
}
