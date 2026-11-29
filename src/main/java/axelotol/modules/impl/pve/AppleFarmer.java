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
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.Comparator;
import java.util.List;

@FunctionRegister(name = "AppleFarmer", category = ModuleCategory.PVE, description = "Фармит яблоки и чарки с обходами HolyWorld, SpookyTime, FunTime, ReallyWorld")
public class AppleFarmer extends ModuleStructure {

    public final SelectSetting bypass = new SelectSetting("Обход", "Античит-профиль сервера")
            .value(PveBypass.Profile.labels())
            .selected(PveBypass.Profile.HOLYWORLD.label);

    public final SelectSetting mode = new SelectSetting("Режим", "Способ фарма яблок")
            .value("Всё сразу", "Сбор дропа", "Фарм листвы")
            .selected("Всё сразу");

    public final BooleanSetting onlyEnchanted = new BooleanSetting("Только чарки", "Собирать только зачарованные золотые яблоки")
            .setValue(false);

    public final SliderSettings radius = new SliderSettings("Радиус", "Дистанция поиска яблок и листвы")
            .range(6, 64)
            .setValue(32);

    public final BooleanSetting autoTool = new BooleanSetting("Авто-инструмент", "Выбирать мотыгу/ножницы/топор для листвы")
            .setValue(true);

    public final BooleanSetting highlight = new BooleanSetting("Подсветка", "Подсвечивать цель в мире")
            .setValue(true);

    private final BotMovementController movement = new BotMovementController();
    private final StopWatch actionTimer = new StopWatch();
    private final StopWatch repathTimer = new StopWatch();

    private ItemEntity targetDrop;
    private BlockPos targetLeaves;
    private long nextDelayMs = 120L;

    public AppleFarmer() {
        super();
        settings(bypass, mode, onlyEnchanted, radius, autoTool, highlight);
    }

    public static AppleFarmer getInstance() {
        return Instance.get(AppleFarmer.class);
    }

    @Override
    public void deactivate() {
        movement.halt();
        targetDrop = null;
        targetLeaves = null;
        if (mc.interactionManager != null) {
            mc.interactionManager.cancelBlockBreaking();
        }
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (movement.isActive()) {
            event.setInput(movement.applyInput(event.getInput()));
        }
    }

    @EventHandler
    public void onRotation(RotationUpdateEvent event) {
        if (mc.player == null || mc.world == null) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());

        if (targetDrop != null && targetDrop.isAlive()) {
            PveBypass.rotateTo(targetDrop.getEntityPos().add(0, 0.2, 0), profile, this);
        } else if (targetLeaves != null) {
            Vec3d spot = BlockInteractionHelper.findVisibleSpot(targetLeaves);
            PveBypass.rotateTo(spot != null ? spot : Vec3d.ofCenter(targetLeaves), profile, this);
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());
        int rad = Math.round(radius.getValue());

        if (!mode.isSelected("Фарм листвы")) {
            targetDrop = findNearestAppleDrop(rad);
            if (targetDrop != null) {
                targetLeaves = null;
                BlockPos dropPos = targetDrop.getBlockPos();
                if (!movement.isActive() || repathTimer.finished(700L)) {
                    repathTimer.reset();
                    movement.navigateTo(dropPos);
                }
                movement.tick(1.0);
                return;
            }
        } else {
            targetDrop = null;
        }

        if (mode.isSelected("Сбор дропа")) {
            movement.halt();
            targetLeaves = null;
            return;
        }

        if (targetLeaves != null && !isAppleLeaves(mc.world.getBlockState(targetLeaves).getBlock())) {
            targetLeaves = null;
            if (mc.interactionManager != null) mc.interactionManager.cancelBlockBreaking();
        }

        if (targetLeaves == null || repathTimer.finished(1200L)) {
            repathTimer.reset();
            targetLeaves = findNearestLeaves(rad);
            if (targetLeaves == null) {
                movement.halt();
                return;
            }
            List<BlockPos> stands = AStarPathfinder.resolveStandPositions(targetLeaves);
            movement.navigateTo(stands.isEmpty() ? targetLeaves : stands.get(0));
        }

        double distSq = mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(targetLeaves));
        if (distSq <= profile.reach * profile.reach) {
            movement.halt();
            if (autoTool.isValue()) {
                PveBypass.selectBestTool(mc.world.getBlockState(targetLeaves));
            }
            if (actionTimer.finished(nextDelayMs)) {
                actionTimer.reset();
                nextDelayMs = Math.max(45L, profile.minDelayMs / 2);
                if (mc.interactionManager != null) {
                    mc.interactionManager.updateBlockBreakingProgress(targetLeaves, Direction.UP);
                    mc.player.swingHand(Hand.MAIN_HAND);
                }
            }
        } else {
            movement.tick(profile.reach - 0.5);
        }
    }

    private ItemEntity findNearestAppleDrop(int rad) {
        List<ItemEntity> items = mc.world.getEntitiesByClass(
                ItemEntity.class,
                mc.player.getBoundingBox().expand(rad),
                e -> e.isAlive() && isAppleItem(e.getStack().getItem())
        );
        return items.stream()
                .min(Comparator.comparingDouble(e -> {
                    double bonus = e.getStack().isOf(Items.ENCHANTED_GOLDEN_APPLE) ? -1000.0 : 0.0;
                    return mc.player.squaredDistanceTo(e) + bonus;
                }))
                .orElse(null);
    }

    private boolean isAppleItem(Item item) {
        if (onlyEnchanted.isValue()) {
            return item == Items.ENCHANTED_GOLDEN_APPLE;
        }
        return item == Items.ENCHANTED_GOLDEN_APPLE || item == Items.GOLDEN_APPLE || item == Items.APPLE;
    }

    private BlockPos findNearestLeaves(int rad) {
        BlockPos origin = mc.player.getBlockPos();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        int scanR = Math.min(rad, 28);
        for (int dx = -scanR; dx <= scanR; dx++) {
            for (int dy = -6; dy <= 10; dy++) {
                for (int dz = -scanR; dz <= scanR; dz++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (!isAppleLeaves(mc.world.getBlockState(pos).getBlock())) continue;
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

    private boolean isAppleLeaves(Block block) {
        return block == Blocks.OAK_LEAVES || block == Blocks.DARK_OAK_LEAVES || block == Blocks.PALE_OAK_LEAVES;
    }

    @EventHandler
    public void onRender(WorldRenderEvent event) {
        if (!highlight.isValue()) return;
        if (targetDrop != null && targetDrop.isAlive()) {
            Render3D.drawEntityESP(targetDrop, ColorUtil.getColor(255, 215, 64, 230), 2.0F, true, false);
        } else if (targetLeaves != null) {
            Render3D.drawBox(new Box(targetLeaves), ColorUtil.getColor(95, 230, 125, 220), 2.0F, true, false, false);
        }
    }
}
