package axelotol.screens.hud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import axelotol.util.render.icon.Icon;
import axelotol.util.animations.Direction;
import axelotol.util.render.item.ItemRender;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

public class Inventory extends AbstractHudElement {

    private static final int SLOT = 11;
    private static final int COLS = 9;
    private static final int ROWS = 3;
    private static final float GAP = 1f;
    private static final float ITEM_SCALE = 0.58f;
    private static final float COUNT_SIZE = 5.5f;

    private static final String[] COUNT = new String[100];
    private static final float[] COUNT_W = new float[100];

    private int filled;

    public Inventory() {
        super("Inventory", Anchor.RIGHT, 20, 20, 120, 52, true);
        stopAnimation();
    }

    @Override
    protected boolean shouldShow() {
        if (isChatEditMode()) return true;
        return !scaleAnimation.isFinished(Direction.BACKWARDS);
    }

    @Override
    public boolean visible() {
        return shouldShow();
    }

    @Override
    public void tick() {
        if (mc.player == null) {
            filled = 0;
            stopAnimation();
            return;
        }
        filled = 0;
        PlayerInventory inventory = mc.player.getInventory();
        for (int i = 9; i < 36; i++) {
            if (!inventory.getStack(i).isEmpty()) filled++;
        }
        updateVisibility(filled > 0 || isChat(mc.currentScreen));
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        if (alpha <= 0 || mc.player == null) return;

        float opacity = alpha / 255f;
        float x = getX();
        float y = getY();

        float gridW = COLS * SLOT + (COLS - 1) * GAP;
        float gridH = ROWS * SLOT + (ROWS - 1) * GAP;
        float w = gridW + HudKit.PAD * 2f;
        float bodyH = gridH + HudKit.PAD;
        float h = HudKit.listHeight(bodyH);

        setWidth((int) Math.ceil(w));
        setHeight((int) Math.ceil(h));

        HudKit.Panel panel = HudKit.beginPanel(x, y, w, bodyH, Icon.INVENTORY, "Inventory", null, alpha);
        if (!panel.hasBody()) return;

        float gridX = Math.round(x + HudKit.PAD);
        float gridY = Math.round(panel.rowY);

        float itemSize = 16f * ITEM_SCALE;
        float itemOffset = (SLOT - itemSize) * 0.5f;
        int slotFill = UiTheme.lift(HudKit.fade(alpha, 0.045f));
        int countColor = UiTheme.text(alpha);
        PlayerInventory inventory = mc.player.getInventory();

        for (int row = 0; row < ROWS; row++) {
            float sy = gridY + row * (SLOT + GAP);
            for (int col = 0; col < COLS; col++) {
                int index = 9 + row * COLS + col;
                float sx = gridX + col * (SLOT + GAP);
                ItemStack stack = inventory.getStack(index);

                Ui.fill(sx, sy, SLOT, SLOT, HudKit.R_SM, slotFill);
                if (stack.isEmpty()) continue;

                float ix = sx + itemOffset;
                float iy = sy + itemOffset;
                if (ItemRender.needsContextRender(stack)) {
                    ItemRender.drawItemWithContext(context, stack, ix, iy, ITEM_SCALE, opacity);
                } else {
                    ItemRender.drawItem(stack, ix, iy, ITEM_SCALE, opacity);
                }

                int amount = stack.getCount();
                if (amount > 1) {
                    String count;
                    float width;
                    if (amount < COUNT.length) {
                        count = COUNT[amount];
                        if (count == null) {
                            count = String.valueOf(amount);
                            COUNT[amount] = count;
                            COUNT_W[amount] = Ui.titleWidth(count, COUNT_SIZE);
                        }
                        width = COUNT_W[amount];
                    } else {
                        count = String.valueOf(amount);
                        width = Ui.titleWidth(count, COUNT_SIZE);
                    }
                    Ui.title(count, sx + SLOT - width - 0.8f, sy + SLOT - COUNT_SIZE - 1.2f,
                            COUNT_SIZE, countColor);
                }
            }
        }
        panel.end();
    }

    @Override
    public String getDisplayName() {
        return "Inventory";
    }
}
