package axelotol.modules.impl.pve;

import axelotol.events.api.EventHandler;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.impl.combat.CombatLock;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.ColorUtil;
import axelotol.util.Instance;
import axelotol.util.autobrew.AStarPathfinder;
import axelotol.util.autobrew.BlockInteractionHelper;
import axelotol.util.autobrew.BotMovementController;
import axelotol.util.render.Render3D;
import axelotol.util.timer.StopWatch;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@FunctionRegister(name = "AutoWarden", category = ModuleCategory.PVE, description = "Авто-лут сундуков Вардена на FunTime с авто-шифтом и обходом античита")
public class AutoWarden extends ModuleStructure {

    public final SelectSetting bypass = new SelectSetting("Обход", "Античит-профиль сервера")
            .value(PveBypass.Profile.labels())
            .selected(PveBypass.Profile.FUNTIME.label);

    public final SelectSetting lootMode = new SelectSetting("Лут", "Что забирать из сундуков")
            .value("Ценное", "Всё подряд")
            .selected("Ценное");

    public final SliderSettings radius = new SliderSettings("Радиус", "Дистанция поиска сундуков")
            .range(8, 64)
            .setValue(40);

    public final BooleanSetting autoSneak = new BooleanSetting("Авто-шифт", "Прижимать Shift рядом со скалком и Варденом")
            .setValue(true);

    public final SliderSettings wardenSafeDist = new SliderSettings("Дистанция Вардена", "Останавливаться, если Варден ближе")
            .range(4, 24)
            .setValue(12);

    public final BooleanSetting highlight = new BooleanSetting("Подсветка", "Подсвечивать целевой сундук")
            .setValue(true);

    private final BotMovementController movement = new BotMovementController();
    private final Set<BlockPos> lootedChests = new HashSet<>();
    private final StopWatch actionTimer = new StopWatch();
    private final StopWatch repathTimer = new StopWatch();

    private BlockPos chestTarget;
    private long nextDelayMs = 140L;
    private int aimTicks = 0;

    public AutoWarden() {
        super();
        settings(bypass, lootMode, radius, autoSneak, wardenSafeDist, highlight);
    }

    public static AutoWarden getInstance() {
        return Instance.get(AutoWarden.class);
    }

    @Override
    public void activate() {
        lootedChests.clear();
        chestTarget = null;
        aimTicks = 0;
    }

    @Override
    public void deactivate() {
        movement.halt();
        chestTarget = null;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        lootedChests.clear();
        chestTarget = null;
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (mc.currentScreen instanceof GenericContainerScreen) return;

        boolean danger = isSculkOrWardenNear();
        if (isWardenTooClose()) {
            movement.halt();
            if (autoSneak.isValue()) {
                PlayerInput in = event.getInput();
                event.setInput(new PlayerInput(false, false, false, false, false, true, false));
            }
            return;
        }

        if (chestTarget != null) {
            PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());
            Vec3d spot = BlockInteractionHelper.findVisibleSpot(chestTarget);
            if (spot == null || mc.player.getEyePos().squaredDistanceTo(spot) > profile.reach * profile.reach) {
                PveBypass.applyMovementOrWalk(movement, chestTarget, event);
            }
        }

        if (autoSneak.isValue() && danger) {
            PlayerInput cur = event.getInput();
            event.setInput(new PlayerInput(cur.forward(), cur.backward(), cur.left(), cur.right(), cur.jump(), true, false));
        }
    }

    @EventHandler
    public void onRotation(RotationUpdateEvent event) {
        if (mc.player == null || mc.world == null || chestTarget == null) return;
        if (mc.currentScreen instanceof GenericContainerScreen) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());
        Vec3d spot = BlockInteractionHelper.findVisibleSpot(chestTarget);
        PveBypass.rotateTo(spot != null ? spot : Vec3d.ofCenter(chestTarget), profile, this);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());

        // 1. Если сундук открыт — быстро и безопасно лутаем
        if (mc.currentScreen instanceof GenericContainerScreen && mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler) {
            if (!actionTimer.finished(nextDelayMs)) return;
            int containerSlots = handler.getRows() * 9;
            for (int i = 0; i < containerSlots; i++) {
                ItemStack stack = handler.getSlot(i).getStack();
                if (stack.isEmpty() || !shouldTake(stack)) continue;
                mc.interactionManager.clickSlot(handler.syncId, i, 0, SlotActionType.QUICK_MOVE, mc.player);
                actionTimer.reset();
                nextDelayMs = profile.nextDelayMs();
                return;
            }
            if (chestTarget != null) {
                lootedChests.add(chestTarget);
                chestTarget = null;
            }
            mc.player.closeHandledScreen();
            actionTimer.reset();
            nextDelayMs = profile.nextDelayMs() + 80L;
            return;
        }

        if (isWardenTooClose()) {
            movement.halt();
            return;
        }

        // 2. Поиск ближайшего нелутанного сундука
        if (chestTarget != null && (!isChestBlock(mc.world.getBlockState(chestTarget).getBlock()) || lootedChests.contains(chestTarget))) {
            chestTarget = null;
            aimTicks = 0;
        }
        if (chestTarget == null || repathTimer.finished(1200L)) {
            repathTimer.reset();
            chestTarget = findNearestChest(Math.round(radius.getValue()));
            aimTicks = 0;
            if (chestTarget == null) {
                movement.halt();
                return;
            }
            List<BlockPos> stands = AStarPathfinder.resolveStandPositions(chestTarget);
            movement.navigateTo(stands.isEmpty() ? chestTarget : stands.get(0));
        }

        Vec3d spot = BlockInteractionHelper.findVisibleSpot(chestTarget);
        if (spot != null && mc.player.getEyePos().squaredDistanceTo(spot) <= profile.reach * profile.reach) {
            movement.halt();
            Angle needed = MathAngle.calculateAngle(spot);
            if (profile.smoothRotate && !CombatLock.isServerRotationSettled(needed, 8.0F) && ++aimTicks < 4) {
                return;
            }
            if (actionTimer.finished(nextDelayMs)) {
                actionTimer.reset();
                nextDelayMs = profile.nextDelayMs() + 120L;
                Vec3d diff = mc.player.getEyePos().subtract(spot);
                Direction face = Direction.getFacing(diff.x, diff.y, diff.z);
                mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, new BlockHitResult(spot, face, chestTarget, false));
                mc.player.swingHand(Hand.MAIN_HAND);
            }
        } else {
            movement.tick(profile.reach - 0.6);
        }
    }

    private boolean shouldTake(ItemStack stack) {
        if ("Всё подряд".equals(lootMode.getSelected())) return true;
        Item item = stack.getItem();
        return item == Items.ELYTRA
                || item == Items.ENCHANTED_GOLDEN_APPLE
                || item == Items.GOLDEN_APPLE
                || item == Items.TOTEM_OF_UNDYING
                || item == Items.NETHERITE_INGOT
                || item == Items.NETHERITE_SCRAP
                || item == Items.ANCIENT_DEBRIS
                || item == Items.DIAMOND
                || item == Items.EMERALD
                || item == Items.EXPERIENCE_BOTTLE
                || item == Items.ENDER_PEARL
                || item == Items.ECHO_SHARD
                || item == Items.DISC_FRAGMENT_5
                || item == Items.ENCHANTED_BOOK
                || item == Items.TRIDENT
                || stack.hasEnchantments();
    }

    private BlockPos findNearestChest(int rad) {
        BlockPos origin = mc.player.getBlockPos();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int dx = -rad; dx <= rad; dx++) {
            for (int dy = -12; dy <= 12; dy++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (lootedChests.contains(pos)) continue;
                    if (!isChestBlock(mc.world.getBlockState(pos).getBlock())) continue;
                    double d = origin.getSquaredDistance(pos);
                    if (d < bestDist) {
                        bestDist = d;
                        best = pos;
                    }
                }
            }
        }
        return best;
    }

    private boolean isChestBlock(Block b) {
        return b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST || b == Blocks.BARREL;
    }

    private boolean isWardenTooClose() {
        double safe = wardenSafeDist.getValue();
        return !mc.world.getEntitiesByClass(
                WardenEntity.class,
                mc.player.getBoundingBox().expand(safe),
                e -> e.isAlive()
        ).isEmpty();
    }

    private boolean isSculkOrWardenNear() {
        if (isWardenTooClose()) return true;
        BlockPos origin = mc.player.getBlockPos();
        for (int dx = -8; dx <= 8; dx++) {
            for (int dy = -4; dy <= 4; dy++) {
                for (int dz = -8; dz <= 8; dz++) {
                    Block b = mc.world.getBlockState(origin.add(dx, dy, dz)).getBlock();
                    if (b == Blocks.SCULK_SHRIEKER || b == Blocks.SCULK_SENSOR || b == Blocks.CALIBRATED_SCULK_SENSOR) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @EventHandler
    public void onRender(WorldRenderEvent event) {
        if (!highlight.isValue() || chestTarget == null) return;
        Render3D.drawBox(new Box(chestTarget), ColorUtil.getColor(0, 230, 210, 230), 2.0F, true, true, false);
    }
}
