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
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.List;

@FunctionRegister(name = "AutoMiner", category = ModuleCategory.PVE, description = "Автоматическая добыча руд с обходом лавы и античитов")
public class AutoMiner extends ModuleStructure {

    public final SelectSetting bypass = new SelectSetting("Обход", "Античит-профиль сервера")
            .value(PveBypass.Profile.labels())
            .selected(PveBypass.Profile.HOLYWORLD.label);

    public final SelectSetting targetOre = new SelectSetting("Руда", "Какую руду добывать")
            .value("Всё ценное", "Алмазы", "Незерит", "Изумруды", "Золото", "Железо")
            .selected("Всё ценное");

    public final SliderSettings radius = new SliderSettings("Радиус", "Дистанция поиска руды")
            .range(6, 40)
            .setValue(24);

    public final BooleanSetting avoidLava = new BooleanSetting("Обход лавы", "Игнорировать руду рядом с лавой")
            .setValue(true);

    public final BooleanSetting highlight = new BooleanSetting("Подсветка", "Обводить целевую руду")
            .setValue(true);

    private final BotMovementController movement = new BotMovementController();
    private final StopWatch actionTimer = new StopWatch();
    private final StopWatch repathTimer = new StopWatch();
    private BlockPos oreTarget;
    private long nextDelayMs = 100L;

    public AutoMiner() {
        super();
        settings(bypass, targetOre, radius, avoidLava, highlight);
    }

    public static AutoMiner getInstance() {
        return Instance.get(AutoMiner.class);
    }

    @Override
    public void deactivate() {
        movement.halt();
        oreTarget = null;
        if (mc.interactionManager != null) {
            mc.interactionManager.cancelBlockBreaking();
        }
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (mc.player == null || oreTarget == null) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());
        if (mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(oreTarget)) > profile.reach * profile.reach) {
            PveBypass.applyMovementOrWalk(movement, oreTarget, event);
        }
    }

    @EventHandler
    public void onRotation(RotationUpdateEvent event) {
        if (mc.player == null || mc.world == null || oreTarget == null) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());
        Vec3d spot = BlockInteractionHelper.findVisibleSpot(oreTarget);
        PveBypass.rotateTo(spot != null ? spot : Vec3d.ofCenter(oreTarget), profile, this);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());

        if (oreTarget != null && (!isMatchingOre(mc.world.getBlockState(oreTarget).getBlock()) || isNearLava(oreTarget))) {
            oreTarget = null;
            if (mc.interactionManager != null) mc.interactionManager.cancelBlockBreaking();
        }

        if (oreTarget == null || repathTimer.finished(1200L)) {
            repathTimer.reset();
            oreTarget = findNearestOre(Math.round(radius.getValue()));
            if (oreTarget == null) {
                movement.halt();
                return;
            }
            List<BlockPos> stands = AStarPathfinder.resolveStandPositions(oreTarget);
            movement.navigateTo(stands.isEmpty() ? oreTarget : stands.get(0));
        }

        double distSq = mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(oreTarget));
        if (distSq <= profile.reach * profile.reach) {
            movement.halt();
            PveBypass.selectBestTool(mc.world.getBlockState(oreTarget));
            if (mc.interactionManager != null) {
                mc.interactionManager.updateBlockBreakingProgress(oreTarget, Direction.UP);
                mc.player.swingHand(Hand.MAIN_HAND);
            }
        } else {
            movement.tick(profile.reach - 0.5);
        }
    }

    private BlockPos findNearestOre(int rad) {
        BlockPos origin = mc.player.getBlockPos();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int dx = -rad; dx <= rad; dx++) {
            for (int dy = -12; dy <= 12; dy++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (!isMatchingOre(mc.world.getBlockState(pos).getBlock())) continue;
                    if (isNearLava(pos)) continue;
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

    private boolean isMatchingOre(Block b) {
        return switch (targetOre.getSelected()) {
            case "Алмазы" -> b == Blocks.DIAMOND_ORE || b == Blocks.DEEPSLATE_DIAMOND_ORE;
            case "Незерит" -> b == Blocks.ANCIENT_DEBRIS;
            case "Изумруды" -> b == Blocks.EMERALD_ORE || b == Blocks.DEEPSLATE_EMERALD_ORE;
            case "Золото" -> b == Blocks.GOLD_ORE || b == Blocks.DEEPSLATE_GOLD_ORE || b == Blocks.NETHER_GOLD_ORE;
            case "Железо" -> b == Blocks.IRON_ORE || b == Blocks.DEEPSLATE_IRON_ORE;
            default -> b == Blocks.DIAMOND_ORE || b == Blocks.DEEPSLATE_DIAMOND_ORE
                    || b == Blocks.ANCIENT_DEBRIS
                    || b == Blocks.EMERALD_ORE || b == Blocks.DEEPSLATE_EMERALD_ORE
                    || b == Blocks.GOLD_ORE || b == Blocks.DEEPSLATE_GOLD_ORE;
        };
    }

    private boolean isNearLava(BlockPos pos) {
        if (!avoidLava.isValue() || mc.world == null) return false;
        for (Direction dir : Direction.values()) {
            BlockState adj = mc.world.getBlockState(pos.offset(dir));
            if (adj.isOf(Blocks.LAVA) || adj.isOf(Blocks.FIRE)) return true;
        }
        return false;
    }

    @EventHandler
    public void onRender(WorldRenderEvent event) {
        if (!highlight.isValue() || oreTarget == null) return;
        Render3D.drawBox(new Box(oreTarget), ColorUtil.getColor(80, 225, 255, 220), 2.0F, true, false, false);
    }
}
