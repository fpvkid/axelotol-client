package axelotol.screens.hud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import axelotol.events.impl.PacketEvent;
import axelotol.util.animations.Direction;
import axelotol.util.network.ReallyCooldowns;
import axelotol.util.network.ReallyCooldowns.Kind;
import axelotol.util.render.icon.Icon;
import axelotol.util.render.item.ItemRender;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

public class CoolDowns extends AbstractHudElement {
    private static final float ITEM_SCALE = 0.44f;
    private static final float MIN_WIDTH = 78f;
    private static CoolDowns instance;

    private static final class Slot {
        Identifier group;
        ItemStack stack;
        String name;
        float nameWidth = -1f;
        float anim;
        boolean active;
        int seconds;
        String time;
        float timeWidth;
        int timeSeconds = -1;

        Slot(Identifier group, ItemStack stack) {
            this.group = group;
            this.stack = stack.copyWithCount(1);
            name = stack.getName().getString();
        }

        void refreshText() {
            if (seconds == timeSeconds) return;
            timeSeconds = seconds;
            time = format(seconds);
            timeWidth = Ui.titleWidth(time, HudKit.TEXT);
        }
    }

    private final List<Slot> slots = new ArrayList<>();
    private final ReallyCooldowns really = new ReallyCooldowns();
    private final EnumMap<Kind, ItemStack> samples = new EnumMap<>(Kind.class);
    private Object connection;
    private final Spring width = new Spring(MIN_WIDTH, 16f);
    private long lastTime = System.currentTimeMillis();
    private float headWidth = -1f;

    public CoolDowns() {
        super("CoolDowns", Anchor.BOTTOM_RIGHT, 20, 105, (int) MIN_WIDTH, (int) HudKit.HEAD, true);
        instance = this;
        stopAnimation();
    }

    @Override
    protected boolean shouldShow() {
        return isChatEditMode() || !scaleAnimation.isFinished(Direction.BACKWARDS);
    }

    @Override
    public boolean visible() {
        return shouldShow();
    }

    private void session() {
        var current = mc.getNetworkHandler();
        if (connection == current) return;
        connection = current;
        really.reset(current == null || current.getServerInfo() == null ? null : current.getServerInfo().address);
        samples.clear();
        slots.clear();
        stopAnimation();
    }

    private static Kind kind(ItemStack stack) {
        return ReallyCooldowns.kind(Registries.ITEM.getId(stack.getItem()).getPath());
    }

    private boolean combat() {
        for (var bar : mc.inGameHud.getBossBarHud().bossBars.values()) {
            String name = bar.getName().getString().toLowerCase(java.util.Locale.ROOT);
            if (name.contains("pvp") || name.contains("пвп") || name.contains("режим боя")
                    || name.contains("до конца боя") || name.contains("в бою")) return true;
        }
        return false;
    }

    private void attempt(ItemStack stack, boolean used) {
        session();
        if (!really.enabled() || stack.isEmpty() || mc.player == null) return;
        Kind kind = kind(stack);
        if (kind == null) return;
        samples.put(kind, stack.copyWithCount(1));
        long now = System.currentTimeMillis();
        really.attempt(kind, now);
        if (mc.player.getItemCooldownManager().isCoolingDown(stack)) really.vanilla(kind);
        else if (used) really.used(kind, now, combat());
    }

    public static void consumed(ItemStack stack) {
        if (instance != null) instance.attempt(stack, true);
    }

    @Override
    public void onPacket(PacketEvent event) {
        if (event.isCancelled()) return;
        if (!event.isSend() && event.getPacket() instanceof GameMessageS2CPacket message) {
            var source = mc.getNetworkHandler();
            String text = message.content().getString();
            mc.execute(() -> {
                if (mc.getNetworkHandler() != source || mc.player == null) return;
                session();
                really.message(text, System.currentTimeMillis());
            });
        }
        if (!event.isSend() || mc.player == null) return;
        if (event.getPacket() instanceof PlayerInteractItemC2SPacket packet) {
            ItemStack stack = mc.player.getStackInHand(packet.getHand());
            boolean instant = stack.isOf(Items.ENDER_PEARL) || stack.isOf(Items.WIND_CHARGE)
                    || stack.isOf(Items.FIREWORK_ROCKET) && mc.player.isGliding();
            attempt(stack, instant);
        } else if (event.getPacket() instanceof PlayerInteractBlockC2SPacket packet) {
            ItemStack stack = mc.player.getStackInHand(packet.getHand());
            if (stack.isOf(Items.FIREWORK_ROCKET)) attempt(stack, true);
        } else if (event.getPacket() instanceof PlayerActionC2SPacket packet
                && packet.getAction() == PlayerActionC2SPacket.Action.RELEASE_USE_ITEM) {
            ItemStack stack = mc.player.getActiveItem();
            if (stack.isOf(Items.TRIDENT) && mc.player.getItemUseTime() >= 10 && !stack.willBreakNextUse()
                    && (net.minecraft.enchantment.EnchantmentHelper.getTridentSpinAttackStrength(stack, mc.player) <= 0f
                    || mc.player.isTouchingWaterOrRain())) attempt(stack, true);
        }
    }

    @Override
    public void tick() {
        session();
        if (mc.player == null) return;
        long now = System.currentTimeMillis();
        for (Slot slot : slots) slot.active = false;
        int count = slots.size();
        for (int i = 0; i < count; i++) handle(slots.get(i).stack, now);
        var inventory = mc.player.getInventory();
        for (int i = 0; i < inventory.size(); i++) handle(inventory.getStack(i), now);
        handle(mc.player.getOffHandStack(), now);
        for (Kind kind : Kind.values()) {
            if (!samples.containsKey(kind) && really.remaining(kind, now) <= 0) continue;
            ItemStack stack = samples.computeIfAbsent(kind, key -> Registries.ITEM.get(Identifier.ofVanilla(key.id)).getDefaultStack());
            handle(stack, now);
        }
        updateVisibility(!slots.isEmpty() || isChat(mc.currentScreen));
    }

    private void handle(ItemStack stack, long now) {
        if (stack.isEmpty()) return;
        var manager = mc.player.getItemCooldownManager();
        Identifier group = manager.getGroup(stack);
        Kind kind = kind(stack);
        var vanilla = manager.entries.get(group);
        long remaining;
        if (vanilla != null && vanilla.endTick() > manager.tick) {
            really.vanilla(kind);
            remaining = (vanilla.endTick() - manager.tick) * 50L;
        } else {
            remaining = really.remaining(kind, now);
            group = Registries.ITEM.getId(stack.getItem());
        }
        if (remaining <= 0) return;
        Slot found = null;
        for (Slot slot : slots) {
            if (slot.group.equals(group)) {
                found = slot;
                break;
            }
        }
        if (found == null) {
            found = new Slot(group, stack);
            slots.add(found);
        }
        found.active = true;
        found.seconds = (int) ((remaining + 999L) / 1000L);
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        if (alpha <= 0) return;
        long now = System.currentTimeMillis();
        float dt = Math.min(0.1f, (now - lastTime) / 1000f);
        lastTime = now;
        float maxName = 0f;
        float maxTime = 0f;
        float extent = 0f;
        for (int i = slots.size() - 1; i >= 0; i--) {
            Slot slot = slots.get(i);
            float target = slot.active ? 1f : 0f;
            slot.anim = Ease.damp(slot.anim, target, dt, 13f);
            if (slot.anim <= 0.01f && target == 0f) {
                slots.remove(i);
                continue;
            }
            extent += slot.anim;
            if (slot.nameWidth < 0f) slot.nameWidth = HudKit.w(slot.name, HudKit.TEXT);
            if (!slot.active) slot.seconds = 0;
            slot.refreshText();
            maxName = Math.max(maxName, slot.nameWidth);
            maxTime = Math.max(maxTime, slot.timeWidth);
        }
        if (headWidth < 0f) headWidth = HudKit.headWidth(Icon.TIMER, "Cooldowns", null);
        float target = Math.max(headWidth,
                HudKit.PAD * 2f + 16f * ITEM_SCALE + HudKit.GAP + maxName + HudKit.GAP * 2f + maxTime);
        width.set(Math.max(MIN_WIDTH, target)).update(dt);
        float w = width.get();
        boolean empty = slots.isEmpty() && isChatEditMode();
        float bodyH = empty ? HudKit.ROW_SM : extent * HudKit.ROW_SM;
        setWidth((int) Math.ceil(w));
        setHeight((int) Math.ceil(HudKit.listHeight(bodyH)));
        float x = getX();
        float y = getY();
        HudKit.Panel panel = HudKit.beginPanel(x, y, w, bodyH, Icon.TIMER, "Cooldowns", null, alpha);
        if (!panel.hasBody()) return;
        if (empty) HudKit.row("Нет перезарядок", x + HudKit.PAD, panel.rowY, HudKit.ROW_SM,
                HudKit.LABEL, UiTheme.textFaint(alpha));
        float rowY = panel.rowY;
        for (Slot slot : slots) {
            if (slot.anim <= 0f) continue;
            row(context, x, rowY, w, slot, HudKit.rowAlpha(alpha, slot.anim));
            rowY += HudKit.rowStep(slot.anim);
        }
        panel.end();
    }

    private void row(DrawContext context, float x, float y, float w, Slot slot, int alpha) {
        float itemSize = 16f * ITEM_SCALE;
        float itemX = x + HudKit.PAD;
        float itemY = y + (HudKit.ROW_SM - itemSize) * 0.5f;
        ItemRender.drawModel(context, slot.stack, itemX, itemY, ITEM_SCALE, alpha / 255f);
        float nameX = itemX + itemSize + HudKit.GAP;
        Ui.textClipRow(slot.name, nameX, y, HudKit.ROW_SM,
                x + w - HudKit.PAD - slot.timeWidth - HudKit.GAP - nameX, HudKit.TEXT, UiTheme.text(alpha));
        Ui.titleRightRow(slot.time, x + w - HudKit.PAD, y, HudKit.ROW_SM, HudKit.TEXT, UiTheme.accentLift(alpha));
    }

    private static String format(int seconds) {
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }

    @Override
    public String getDisplayName() {
        return "Cooldowns";
    }
}
