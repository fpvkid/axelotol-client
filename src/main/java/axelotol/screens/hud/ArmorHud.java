package axelotol.screens.hud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import axelotol.modules.impl.render.Hud;
import axelotol.util.render.icon.Icon;
import axelotol.util.render.Render2D;
import axelotol.util.render.item.ItemRender;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.util.List;

public class ArmorHud extends AbstractHudElement {

    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private static final float SLOT = 15f;
    private static final float GAP = 1.5f;
    private static final float LABEL_H = 6f;
    private static final float ITEM_SCALE = 0.8f;
    private static final float WEAR_ALERT = 0.25f;

    private final Spring[] durability = new Spring[SLOTS.length];
    private final Spring[] present = new Spring[SLOTS.length];
    private final Spring[] alert = new Spring[SLOTS.length];
    private final ItemStack[] cached = new ItemStack[SLOTS.length];
    private final Spring points = new Spring(0f, 13f);

    private long lastTime = System.currentTimeMillis();

    private Hud cachedHud;
    private long lastHudCheck;
    private int cachedArmor = Integer.MIN_VALUE;
    private String armorText = "0";

    public ArmorHud() {
        super("ArmorHud", Anchor.BOTTOM, 0, 80, (int) (SLOT * 4 + GAP * 3), (int) SLOT, true);
        for (int i = 0; i < SLOTS.length; i++) {
            durability[i] = new Spring(1f, 11f);
            present[i] = new Spring(0f, 15f);
            alert[i] = new Spring(0f, 8f);
            cached[i] = ItemStack.EMPTY;
        }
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
        if (mc.player == null || mc.world == null) return;
        Hud hud = hud();
        boolean empty = hud == null || hud.armorShowEmpty.isValue();
        boolean any = false;
        for (EquipmentSlot slot : SLOTS) {
            if (!mc.player.getEquippedStack(slot).isEmpty()) {
                any = true;
                break;
            }
        }
        updateVisibility(any || empty || isChat(mc.currentScreen));
    }

    @Override
    public List<HudSetting> getSettings() {
        Hud hud = hud();
        if (hud == null) return List.of();
        return List.of(
                new HudSetting("Расположение", () -> hud.armorLayout.getSelected(),
                        hud.armorLayout::selected, () -> hud.armorLayout.getList()),
                new HudSetting("Подсветка износа", () -> hud.armorGlow.isValue(), hud.armorGlow::setValue),
                new HudSetting("Проценты", () -> hud.armorPercent.isValue(), hud.armorPercent::setValue),
                new HudSetting("Пустые слоты", () -> hud.armorShowEmpty.isValue(),
                        hud.armorShowEmpty::setValue),
                new HudSetting("Очки брони", () -> hud.armorPoints.isValue(), hud.armorPoints::setValue)
        );
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        if (alpha <= 0) return;

        long now = System.currentTimeMillis();
        float dt = Math.min(0.1f, (now - lastTime) / 1000f);
        lastTime = now;

        Hud hud = hud();
        boolean vertical = hud != null && hud.armorLayout.isSelected("Вертикально");
        boolean glow = hud == null || hud.armorGlow.isValue();
        boolean percent = hud == null || hud.armorPercent.isValue();
        boolean showEmpty = hud == null || hud.armorShowEmpty.isValue();
        boolean showPoints = hud == null || hud.armorPoints.isValue();

        float cellH = SLOT + (percent ? LABEL_H : 0f);

        int visible = 0;
        for (int i = 0; i < SLOTS.length; i++) {
            ItemStack stack = mc.player == null ? ItemStack.EMPTY : mc.player.getEquippedStack(SLOTS[i]);
            cached[i] = stack;
            boolean has = !stack.isEmpty();
            present[i].toward(has).update(dt);

            float ratio = 1f;
            if (has && stack.isDamageable() && stack.getMaxDamage() > 0) {
                ratio = Ease.clamp01((stack.getMaxDamage() - stack.getDamage()) / (float) stack.getMaxDamage());
            }
            durability[i].set(ratio).update(dt);
            alert[i].toward(has && ratio < WEAR_ALERT).update(dt);

            if (has || showEmpty) visible++;
        }

        int armor = mc.player == null ? 0 : mc.player.getArmor();
        points.set(armor).update(dt);
        int rounded = Math.round(points.get());
        if (rounded != cachedArmor) {
            cachedArmor = rounded;
            armorText = String.valueOf(rounded);
        }

        float badgeW = showPoints
                ? HudKit.PAD_SM * 2f + HudKit.ICON_SM + HudKit.GAP_SM + HudKit.mw(armorText, HudKit.TEXT)
                : 0f;
        float badgeH = HudKit.BADGE_H;

        float slots = Math.max(1, visible);
        float innerW;
        float innerH;
        if (vertical) {
            innerW = Math.max(SLOT, showPoints ? badgeW : SLOT);
            innerH = slots * cellH + (slots - 1) * GAP + (showPoints ? GAP + badgeH : 0f);
        } else {
            innerW = slots * SLOT + (slots - 1) * GAP + (showPoints ? GAP + badgeW : 0f);
            innerH = cellH;
        }

        float pad = HudKit.PAD_SM;
        float totalW = innerW + pad * 2f;
        float totalH = innerH + pad * 2f;
        size(totalW, totalH);

        float x = getX();
        float y = getY();
        HudKit.plate(x, y, totalW, totalH, alpha);

        float cursorX = x + pad;
        float cursorY = y + pad;
        float intro = intro();

        for (int i = 0; i < SLOTS.length; i++) {
            ItemStack stack = cached[i];
            boolean has = !stack.isEmpty();
            if (!has && !showEmpty) continue;

            float step = HudKit.stagger(i, intro);
            int slotAlpha = HudKit.fade(alpha, step);
            if (slotAlpha <= 1) {
                if (vertical) cursorY += cellH + GAP;
                else cursorX += SLOT + GAP;
                continue;
            }
            float sx = cursorX;
            float sy = cursorY;
            float appear = Ease.clamp01(present[i].get());
            float ratio = durability[i].get();
            int tone = has ? UiTheme.gauge(ratio, slotAlpha) : UiTheme.textGhost(slotAlpha);

            Ui.fill(sx, sy, SLOT, SLOT, HudKit.R_SM, UiTheme.lift(HudKit.fade(slotAlpha, has ? 0.06f : 0.035f)));

            float warning = Ease.clamp01(alert[i].get());
            if (has && glow && warning > 0.02f) {
                float pulse = 0.55f + 0.45f * Ease.pulse(760L, i * 90L);
                Ui.fill(sx, sy, SLOT, SLOT, HudKit.R_SM, UiTheme.alpha(tone, HudKit.fade(slotAlpha, 0.28f * warning * pulse)));
            }
            if (has) {
                float scale = ITEM_SCALE * (0.76f + 0.24f * Ease.outCubic(appear));
                float drawSize = 16f * scale;
                ItemRender.drawItemWithContext(context, stack,
                        sx + (SLOT - drawSize) * 0.5f, sy + (SLOT - drawSize) * 0.5f - 0.7f,
                        scale, (slotAlpha / 255f) * appear);
            } else {
                Icon.SHIELD.drawInBox(sx, sy, SLOT, SLOT, HudKit.ICON_SM,
                        UiTheme.icon(HudKit.fade(slotAlpha, 0.45f)));
            }

            if (has) {
                if (!percent && stack.isDamageable() && stack.getMaxDamage() > 0) {
                    HudKit.meter(sx + HudKit.PAD_SM, sy + SLOT - HudKit.PAD_SM - 1f,
                            SLOT - HudKit.PAD_SM * 2f, 1f, ratio, tone, HudKit.fade(slotAlpha, 0.95f));
                } else if (percent) {
                    float labelW = HudKit.mw(HudKit.percent(ratio), HudKit.LABEL);
                    HudKit.valueRow(HudKit.percent(ratio), sx + (SLOT - labelW) * 0.5f, sy + SLOT, LABEL_H,
                            HudKit.LABEL, tone);
                }
            }

            if (vertical) cursorY += cellH + GAP;
            else cursorX += SLOT + GAP;
        }

        Render2D.flushBatches();

        if (showPoints) {
            float bx = vertical ? x + pad + (innerW - badgeW) * 0.5f : cursorX;
            float by = vertical ? cursorY : y + pad + (cellH - badgeH) * 0.5f;
            Icon.SHIELD.drawInRow(bx + HudKit.PAD_SM, by, badgeH, HudKit.ICON_SM,
                    UiTheme.iconOn(HudKit.fade(alpha, 0.95f)));
            HudKit.valueRow(armorText, bx + HudKit.PAD_SM + HudKit.ICON_SM + HudKit.GAP_SM, by, badgeH,
                    HudKit.TEXT, UiTheme.text(alpha));
        }
    }

    @Override
    public String getDisplayName() {
        return "ArmorHud";
    }
}
