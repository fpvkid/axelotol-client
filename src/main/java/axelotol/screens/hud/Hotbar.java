package axelotol.screens.hud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.AttackIndicator;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Arm;
import axelotol.events.api.EventManager;
import axelotol.events.impl.HotbarItemRenderEvent;
import axelotol.modules.impl.render.Hud;
import axelotol.util.render.AfterGui;
import axelotol.util.render.item.ItemRender;
import axelotol.util.render.Render2D;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.util.List;

public final class Hotbar extends AbstractHudElement {
    private static final float SLOT = 18f;
    private static final float PAD = 3f;
    private static final float HEIGHT = 24f;
    private static final float WIDTH = SLOT * 9f + PAD * 2f;
    private static final float WING = SLOT + 5f;
    private static final float STATUS_SCALE = (WIDTH - PAD * 2f) / 182f;
    private static Hotbar instance;
    private float statusH;
    private float selected = -1f;
    private long frame, nameAt;
    private ItemStack named;

    public Hotbar() {
        super("Hotbar", Anchor.BOTTOM, 0, 6, (int) (WIDTH + WING * 2f), (int) HEIGHT, true);
        instance = this;
        startAnimation();
    }

    public static boolean replacesVanilla() {
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        Hud hud = Hud.getInstance();
        return instance != null && mc.player != null && mc.world != null && !mc.player.isSpectator()
                && hud != null && hud.isState() && hud.interfaceSettings.isSelected("Hotbar")
                && !axelotol.util.panic.SelfDestructGuard.shouldSuppressHud();
    }

    public static void placeStatus(DrawContext context, int height) {
        Hotbar bar = instance;
        bar.statusH = height <= 0 ? 0f : (float) Math.ceil(height * STATUS_SCALE) + 2f;
        bar.fit();
        float x = (bar.isChatEditMode() ? bar.shownX() : bar.getX()) + (PAD + WING) * bar.scale();
        float y = (bar.isChatEditMode() ? bar.shownY() : bar.getY()) + (bar.statusH - 2f) * bar.scale();
        float factor = Render2D.getScaleMultiplier();
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(x * factor, y * factor);
        matrices.scale(STATUS_SCALE * bar.scale() * factor);
        matrices.translate(-(context.getScaledWindowWidth() / 2 - 91), -(context.getScaledWindowHeight() - 18));
    }

    private void fit() {
        float x = offsetX(), y = offsetY();
        size(WIDTH + WING * 2f, HEIGHT + statusH + (Hud.getInstance().hotbarKeys.isValue() ? 4f : 0f));
        setOffset(x, y);
    }

    @Override
    public void scale(float value) {
        float x = offsetX(), y = offsetY();
        super.scale(value);
        setOffset(x, y);
    }

    @Override
    public void tick() {
        updateVisibility(replacesVanilla());
    }

    @Override
    public List<HudSetting> getSettings() {
        Hud hud = Hud.getInstance();
        return List.of(new HudSetting("Название предмета", hud.hotbarName::isValue, hud.hotbarName::setValue),
                new HudSetting("Клавиши слотов", hud.hotbarKeys::isValue, hud.hotbarKeys::setValue));
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        if (mc.player == null || mc.player.isSpectator() || alpha <= 0) return;
        long now = System.currentTimeMillis();
        float dt = frame == 0L ? 0f : Math.min(0.1f, (now - frame) / 1000f);
        frame = now;
        var inventory = mc.player.getInventory();
        int slot = inventory.getSelectedSlot();
        selected = selected < 0 || !Ui.motion() ? slot : Ease.damp(selected, slot, dt, 24f);
        ItemStack offhand = mc.player.getOffHandStack();
        boolean extra = !offhand.isEmpty();
        boolean left = mc.player.getMainArm() == Arm.RIGHT;
        boolean keys = Hud.getInstance().hotbarKeys.isValue();
        float h = HEIGHT + (keys ? 4f : 0f);
        fit();
        float x = getX(), y = getY() + statusH;
        float start = x + WING;
        float itemY = y + (keys ? 8f : 4f);
        HudKit.plate(start, y, WIDTH, h, alpha);
        Ui.fill(start + PAD + selected * SLOT, y + PAD, SLOT, h - PAD * 2f, Ui.R_SM,
                UiTheme.lift(HudKit.fade(alpha, UiTheme.isLight() ? 0.12f : 0.13f)));
        Ui.hairline(start + PAD + selected * SLOT, y + PAD, SLOT, h - PAD * 2f, Ui.R_SM,
                UiTheme.textFaint(HudKit.fade(alpha, 0.5f)));
        for (int i = 0; i < 9; i++) {
            HotbarItemRenderEvent event = new HotbarItemRenderEvent(inventory.getStack(i), i);
            EventManager.callEvent(event);
            item(context, event.getStack(), start + PAD + i * SLOT + 1f, itemY, alpha);
            if (keys) {
                String key = mc.options.hotbarKeys[i].getBoundKeyLocalizedText().getString();
                HudKit.row(key, start + PAD + i * SLOT + 1f, y + 1f, 6f, 5.5f, UiTheme.textDim(alpha));
            }
        }
        if (extra) {
            float ox = left ? x : start + WIDTH + 5f;
            HudKit.plate(ox, y, SLOT, h, alpha);
            item(context, offhand, ox + 1f, itemY, alpha);
        }
        ItemStack held = mc.player.getMainHandStack();
        if (named == null || !ItemStack.areItemsAndComponentsEqual(held, named)) {
            named = held.copy();
            nameAt = now;
        }
        if (Hud.getInstance().hotbarName.isValue() && !held.isEmpty() && now - nameAt < 2200L) {
            int a = HudKit.fade(alpha, Math.min(1f, (2200f - (now - nameAt)) / 300f));
            Text name = HudKit.cleanTextFont(held.getName());
            float w = Math.min(WIDTH - 4f, HudKit.w(name, HudKit.TEXT) + 8f);
            float nx = start + (WIDTH - w) * 0.5f;
            float ny = getY() >= 16f ? getY() - 14f : y + h + 3f;
            HudKit.plate(nx, ny, w, 11f, a);
            HudKit.clipStart(nx + 4f, ny, w - 8f, 11f);
            HudKit.row(name, nx + 4f, ny, 11f, HudKit.TEXT, UiTheme.text(a));
            HudKit.clipEnd();
        }
        if (mc.options.getAttackIndicator().getValue() == AttackIndicator.HOTBAR) {
            float charge = mc.player.getAttackCooldownProgress(lastTickDelta);
            if (charge < 1f) HudKit.meter(start + 5f, y + h - 2f, WIDTH - 10f, 1f, charge,
                    UiTheme.text(alpha), alpha);
        }
    }

    private void item(DrawContext context, ItemStack stack, float x, float y, int alpha) {
        if (stack.isEmpty()) return;
        ItemRender.drawModel(context, stack, x, y, 1f, alpha / 255f);
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(x, y);
        float cooldown = mc.player.getItemCooldownManager().getCooldownProgress(stack, lastTickDelta);
        if (cooldown > 0f) context.fill(0, Math.round(16f * (1f - cooldown)), 16, 16,
                UiTheme.lift(HudKit.fade(alpha, 0.24f)));
        if (stack.isItemBarVisible()) {
            context.fill(1, 14, 15, 16, UiTheme.shade(HudKit.fade(alpha, 0.9f)));
            context.fill(1, 14, 1 + stack.getItemBarStep(), 15, UiTheme.alpha(0xFF000000 | stack.getItemBarColor(), alpha));
        }
        matrices.popMatrix();
        if (stack.getCount() > 1) {
            String count = String.valueOf(stack.getCount());
            if (ItemRender.canUseContext()) {
                float right = Render2D.tx(x + 16f), top = Render2D.ty(y + 9f), scale = Render2D.zoom();
                AfterGui.add(() -> {
                    Render2D.beginOverlay();
                    Render2D.pushTransform(right, top, 0f, 0f, scale);
                    HudKit.rightRow(count, 0.5f, 0.5f, 8f, HudKit.TEXT, UiTheme.shade(HudKit.fade(alpha, 0.8f)));
                    HudKit.rightRow(count, 0f, 0f, 8f, HudKit.TEXT, UiTheme.alpha(0xFFFFFFFF, alpha));
                    Render2D.popTransform();
                    Render2D.endOverlay();
                });
            } else {
                HudKit.rightRow(count, x + 16.5f, y + 9.5f, 8f, HudKit.TEXT, UiTheme.shade(HudKit.fade(alpha, 0.8f)));
                HudKit.rightRow(count, x + 16f, y + 9f, 8f, HudKit.TEXT, UiTheme.alpha(0xFFFFFFFF, alpha));
            }
        }
    }
}
