package axelotol.modules.impl.pve;

import axelotol.events.api.EventHandler;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldRenderEvent;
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
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.render.Render3D;
import axelotol.util.timer.StopWatch;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.Comparator;
import java.util.List;

@FunctionRegister(name = "AppleFarmer", category = ModuleCategory.PVE, description = "Фулл авто-ферма яблок: сажает дерево, растит мукой, рубит листву и ствол по кругу")
public class AppleFarmer extends ModuleStructure {

    public final SelectSetting bypass = new SelectSetting("Обход", "Античит-профиль сервера")
            .value(PveBypass.Profile.labels())
            .selected(PveBypass.Profile.HOLYWORLD.label);

    public final SelectSetting saplingType = new SelectSetting("Саженец", "Какое дерево сажать")
            .value("Дуб", "Тёмный дуб", "Любой")
            .selected("Дуб");

    public final BooleanSetting useBoneMeal = new BooleanSetting("Костная мука", "Автоматически растить саженец костной мукой")
            .setValue(true);

    public final BooleanSetting chopLogs = new BooleanSetting("Рубить ствол", "Срубать ствол дерева для нового цикла")
            .setValue(true);

    public final BooleanSetting pickupDrops = new BooleanSetting("Подбирать дроп", "Подбирать выпавшие яблоки и саженцы")
            .setValue(true);

    public final SliderSettings radius = new SliderSettings("Радиус", "Радиус поиска дерева и дропа")
            .range(4, 24)
            .setValue(10);

    public final BooleanSetting autoTool = new BooleanSetting("Авто-инструмент", "Выбирать топор/мотыгу/ножницы")
            .setValue(true);

    public final BooleanSetting highlight = new BooleanSetting("Подсветка", "Подсвечивать текущую цель")
            .setValue(true);

    private final BotMovementController movement = new BotMovementController();
    private final StopWatch actionTimer = new StopWatch();
    private final StopWatch repathTimer = new StopWatch();

    private BlockPos farmSpot;
    private BlockPos breakTarget;
    private BlockPos placeTarget;
    private ItemEntity dropTarget;
    private long nextDelayMs = 120L;

    public AppleFarmer() {
        super();
        settings(bypass, saplingType, useBoneMeal, chopLogs, pickupDrops, radius, autoTool, highlight);
    }

    public static AppleFarmer getInstance() {
        return Instance.get(AppleFarmer.class);
    }

    @Override
    public void activate() {
        farmSpot = null;
        breakTarget = null;
        placeTarget = null;
        dropTarget = null;
    }

    @Override
    public void deactivate() {
        movement.halt();
        breakTarget = null;
        placeTarget = null;
        dropTarget = null;
        if (mc.interactionManager != null) {
            mc.interactionManager.cancelBlockBreaking();
        }
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (mc.player == null) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());
        if (dropTarget != null && dropTarget.isAlive()) {
            PveBypass.applyMovementOrWalk(movement, dropTarget.getBlockPos(), event);
            return;
        }
        BlockPos target = breakTarget != null ? breakTarget : placeTarget;
        if (target != null && mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(target)) > profile.reach * profile.reach) {
            PveBypass.applyMovementOrWalk(movement, target, event);
        }
    }

    @EventHandler
    public void onRotation(RotationUpdateEvent event) {
        if (mc.player == null || mc.world == null) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());

        if (dropTarget != null && dropTarget.isAlive()) {
            PveBypass.rotateTo(dropTarget.getEntityPos().add(0, 0.2, 0), profile, this);
        } else if (breakTarget != null) {
            Vec3d spot = BlockInteractionHelper.findVisibleSpot(breakTarget);
            PveBypass.rotateTo(spot != null ? spot : Vec3d.ofCenter(breakTarget), profile, this);
        } else if (placeTarget != null) {
            PveBypass.rotateTo(Vec3d.ofCenter(placeTarget), profile, this);
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());
        int rad = Math.round(radius.getValue());

        // 1. Подбор яблок и саженцев
        if (pickupDrops.isValue()) {
            dropTarget = findNearestDrop(rad);
            if (dropTarget != null) {
                breakTarget = null;
                placeTarget = null;
                if (!movement.isActive() || repathTimer.finished(650L)) {
                    repathTimer.reset();
                    movement.navigateTo(dropTarget.getBlockPos());
                }
                movement.tick(1.0);
                return;
            }
        } else {
            dropTarget = null;
        }

        // 2. Срубаем листву и ствол дерева
        if (breakTarget != null && !isTreeBlock(mc.world.getBlockState(breakTarget).getBlock())) {
            breakTarget = null;
            mc.interactionManager.cancelBlockBreaking();
        }
        if (breakTarget == null) {
            breakTarget = findNearestTreeBlock(rad);
        }
        if (breakTarget != null) {
            placeTarget = null;
            double distSq = mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(breakTarget));
            if (distSq <= profile.reach * profile.reach) {
                movement.halt();
                if (autoTool.isValue()) {
                    PveBypass.selectBestTool(mc.world.getBlockState(breakTarget));
                }
                mc.interactionManager.updateBlockBreakingProgress(breakTarget, Direction.UP);
                mc.player.swingHand(Hand.MAIN_HAND);
            } else {
                if (!movement.isActive() || repathTimer.finished(900L)) {
                    repathTimer.reset();
                    List<BlockPos> stands = AStarPathfinder.resolveStandPositions(breakTarget);
                    movement.navigateTo(stands.isEmpty() ? breakTarget : stands.get(0));
                }
                movement.tick(profile.reach - 0.5);
            }
            return;
        }

        // 3. Проверяем, есть ли уже посаженный саженец -> растим мукой
        BlockPos existingSapling = findExistingSapling(rad);
        if (existingSapling != null) {
            farmSpot = existingSapling;
            placeTarget = existingSapling;
            if (!useBoneMeal.isValue()) return;
            double distSq = mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(existingSapling));
            if (distSq > profile.reach * profile.reach) {
                if (!movement.isActive() || repathTimer.finished(800L)) {
                    repathTimer.reset();
                    movement.navigateTo(existingSapling);
                }
                movement.tick(profile.reach - 0.6);
                return;
            }
            movement.halt();
            if (actionTimer.finished(nextDelayMs) && selectItemInHotbar(Items.BONE_MEAL)) {
                actionTimer.reset();
                nextDelayMs = profile.nextDelayMs();
                BlockHitResult hit = new BlockHitResult(Vec3d.ofCenter(existingSapling), Direction.UP, existingSapling, false);
                mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
                mc.player.swingHand(Hand.MAIN_HAND);
            }
            return;
        }

        // 4. Сажаем новый саженец на farmSpot или ближайшую подходящую землю
        BlockPos soil = resolvePlantSoil(rad);
        if (soil == null) {
            placeTarget = null;
            movement.halt();
            return;
        }
        farmSpot = soil.up();
        placeTarget = soil;

        double distSq = mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(soil));
        if (distSq > profile.reach * profile.reach) {
            if (!movement.isActive() || repathTimer.finished(800L)) {
                repathTimer.reset();
                movement.navigateTo(soil.up());
            }
            movement.tick(profile.reach - 0.6);
            return;
        }
        movement.halt();
        if (actionTimer.finished(nextDelayMs) && selectSaplingInHotbar()) {
            actionTimer.reset();
            nextDelayMs = profile.nextDelayMs();
            Vec3d topCenter = Vec3d.ofCenter(soil).add(0, 0.5, 0);
            BlockHitResult hit = new BlockHitResult(topCenter, Direction.UP, soil, false);
            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
            mc.player.swingHand(Hand.MAIN_HAND);
        }
    }

    private ItemEntity findNearestDrop(int rad) {
        List<ItemEntity> items = mc.world.getEntitiesByClass(
                ItemEntity.class,
                mc.player.getBoundingBox().expand(rad),
                e -> e.isAlive() && isWantedDrop(e.getStack().getItem())
        );
        return items.stream()
                .min(Comparator.comparingDouble(e -> mc.player.squaredDistanceTo(e)))
                .orElse(null);
    }

    private boolean isWantedDrop(Item item) {
        return item == Items.APPLE
                || item == Items.GOLDEN_APPLE
                || item == Items.ENCHANTED_GOLDEN_APPLE
                || item == Items.OAK_SAPLING
                || item == Items.DARK_OAK_SAPLING
                || item == Items.PALE_OAK_SAPLING;
    }

    private BlockPos findNearestTreeBlock(int rad) {
        BlockPos center = farmSpot != null ? farmSpot : mc.player.getBlockPos();
        BlockPos bestLeaves = null;
        double bestLeavesDist = Double.MAX_VALUE;
        BlockPos bestLog = null;
        double bestLogDist = Double.MAX_VALUE;

        for (int dx = -rad; dx <= rad; dx++) {
            for (int dy = -3; dy <= 12; dy++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    BlockPos pos = center.add(dx, dy, dz);
                    Block block = mc.world.getBlockState(pos).getBlock();
                    double d = mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(pos));
                    if (isLeaves(block) && d < bestLeavesDist) {
                        bestLeavesDist = d;
                        bestLeaves = pos;
                    } else if (chopLogs.isValue() && isLog(block) && d < bestLogDist) {
                        bestLogDist = d;
                        bestLog = pos;
                    }
                }
            }
        }
        return bestLeaves != null ? bestLeaves : bestLog;
    }

    private BlockPos findExistingSapling(int rad) {
        if (farmSpot != null && isSapling(mc.world.getBlockState(farmSpot).getBlock())) {
            return farmSpot;
        }
        BlockPos origin = mc.player.getBlockPos();
        for (int dx = -rad; dx <= rad; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (isSapling(mc.world.getBlockState(pos).getBlock())) return pos;
                }
            }
        }
        return null;
    }

    private BlockPos resolvePlantSoil(int rad) {
        if (farmSpot != null && canPlantAt(farmSpot)) {
            return farmSpot.down();
        }
        BlockPos origin = mc.player.getBlockPos();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        int scan = Math.min(rad, 8);
        for (int dx = -scan; dx <= scan; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -scan; dz <= scan; dz++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (!canPlantAt(pos)) continue;
                    double d = origin.getSquaredDistance(pos);
                    if (d > 1.5 && d < bestDist) {
                        bestDist = d;
                        best = pos;
                    }
                }
            }
        }
        return best;
    }

    private boolean canPlantAt(BlockPos saplingPos) {
        if (!mc.world.getBlockState(saplingPos).isAir()) return false;
        Block soil = mc.world.getBlockState(saplingPos.down()).getBlock();
        return soil == Blocks.GRASS_BLOCK || soil == Blocks.DIRT || soil == Blocks.COARSE_DIRT
                || soil == Blocks.PODZOL || soil == Blocks.MOSS_BLOCK;
    }

    private boolean selectSaplingInHotbar() {
        return switch (saplingType.getSelected()) {
            case "Дуб" -> selectItemInHotbar(Items.OAK_SAPLING);
            case "Тёмный дуб" -> selectItemInHotbar(Items.DARK_OAK_SAPLING);
            default -> selectItemInHotbar(Items.OAK_SAPLING)
                    || selectItemInHotbar(Items.DARK_OAK_SAPLING)
                    || selectItemInHotbar(Items.PALE_OAK_SAPLING);
        };
    }

    private boolean selectItemInHotbar(Item item) {
        int slot = InventoryUtils.findItemInHotbar(item);
        if (slot != -1) {
            if (mc.player.getInventory().getSelectedSlot() != slot) {
                mc.player.getInventory().setSelectedSlot(slot);
            }
            return true;
        }
        return false;
    }

    private boolean isTreeBlock(Block b) {
        return isLeaves(b) || (chopLogs.isValue() && isLog(b));
    }

    private boolean isLeaves(Block b) {
        return b == Blocks.OAK_LEAVES || b == Blocks.DARK_OAK_LEAVES || b == Blocks.PALE_OAK_LEAVES;
    }

    private boolean isLog(Block b) {
        return b == Blocks.OAK_LOG || b == Blocks.DARK_OAK_LOG || b == Blocks.PALE_OAK_LOG;
    }

    private boolean isSapling(Block b) {
        return b == Blocks.OAK_SAPLING || b == Blocks.DARK_OAK_SAPLING || b == Blocks.PALE_OAK_SAPLING;
    }

    @EventHandler
    public void onRender(WorldRenderEvent event) {
        if (!highlight.isValue()) return;
        if (dropTarget != null && dropTarget.isAlive()) {
            Render3D.drawEntityESP(dropTarget, ColorUtil.getColor(255, 215, 64, 230), 2.0F, true, false);
        } else if (breakTarget != null) {
            Render3D.drawBox(new Box(breakTarget), ColorUtil.getColor(95, 230, 125, 220), 2.0F, true, false, false);
        } else if (placeTarget != null) {
            Render3D.drawBox(new Box(placeTarget), ColorUtil.getColor(120, 190, 255, 220), 2.0F, true, false, false);
        }
    }
}
