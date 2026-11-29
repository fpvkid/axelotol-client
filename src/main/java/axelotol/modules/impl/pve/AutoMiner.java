package axelotol.modules.impl.pve;

import axelotol.cmd.Chat;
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

@FunctionRegister(name = "AutoMiner", category = ModuleCategory.PVE, description = "Авто-шахта: копает руды или выделенную область (.am pos1 / pos2) и останавливается")
public class AutoMiner extends ModuleStructure {

    public final SelectSetting bypass = new SelectSetting("Обход", "Античит-профиль сервера")
            .value(PveBypass.Profile.labels())
            .selected(PveBypass.Profile.HOLYWORLD.label);

    public final SelectSetting targetOre = new SelectSetting("Режим", "Что добывать")
            .value("Всё ценное", "Вся область", "Алмазы", "Незерит", "Изумруды", "Золото", "Железо")
            .selected("Всё ценное");

    public final SliderSettings radius = new SliderSettings("Радиус", "Дистанция поиска без области")
            .range(6, 40)
            .setValue(24);

    public final BooleanSetting avoidLava = new BooleanSetting("Обход лавы", "Игнорировать блоки рядом с лавой")
            .setValue(true);

    public final BooleanSetting highlight = new BooleanSetting("Подсветка", "Подсвечивать область и целевой блок")
            .setValue(true);

    private final BotMovementController movement = new BotMovementController();
    private final StopWatch repathTimer = new StopWatch();

    private BlockPos pos1;
    private BlockPos pos2;
    private BlockPos oreTarget;

    public AutoMiner() {
        super();
        settings(bypass, targetOre, radius, avoidLava, highlight);
    }

    public static AutoMiner getInstance() {
        return Instance.get(AutoMiner.class);
    }

    public void setPos1(BlockPos p) {
        this.pos1 = p;
        Chat.info("AutoMiner: точка 1 установлена на " + p.toShortString());
    }

    public void setPos2(BlockPos p) {
        this.pos2 = p;
        Chat.info("AutoMiner: точка 2 установлена на " + p.toShortString());
    }

    public void clearRegion() {
        this.pos1 = null;
        this.pos2 = null;
        Chat.info("AutoMiner: область сброшена.");
    }

    public boolean hasRegion() {
        return pos1 != null && pos2 != null;
    }

    public String regionSummary() {
        if (!hasRegion()) return "Область не задана (используй .am pos1 и .am pos2)";
        return pos1.toShortString() + " -> " + pos2.toShortString();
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
        Vec3d spot = BlockInteractionHelper.findVisibleSpot(oreTarget);
        if (spot == null || mc.player.getEyePos().squaredDistanceTo(spot) > profile.reach * profile.reach) {
            PveBypass.applyMovementOrWalk(movement, oreTarget, profile, event);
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
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());

        if (oreTarget != null && (!isMatchingBlock(mc.world.getBlockState(oreTarget)) || isNearLava(oreTarget))) {
            oreTarget = null;
            mc.interactionManager.cancelBlockBreaking();
        }

        if (oreTarget == null || repathTimer.finished(1200L)) {
            repathTimer.reset();
            oreTarget = hasRegion() ? findNearestInRegion() : findNearestAroundPlayer(Math.round(radius.getValue()));
            if (oreTarget == null) {
                movement.halt();
                if (hasRegion()) {
                    Chat.ok("AutoMiner: выделенная область выкопана, останавливаюсь.");
                    setState(false);
                }
                return;
            }
            List<BlockPos> stands = AStarPathfinder.resolveStandPositions(oreTarget);
            movement.navigateTo(stands.isEmpty() ? oreTarget : stands.get(0));
        }

        Vec3d spot = BlockInteractionHelper.findVisibleSpot(oreTarget);
        if (spot != null && mc.player.getEyePos().squaredDistanceTo(spot) <= profile.reach * profile.reach) {
            movement.halt();
            PveBypass.selectBestTool(mc.world.getBlockState(oreTarget));
            Vec3d diff = mc.player.getEyePos().subtract(spot);
            Direction face = Direction.getFacing(diff.x, diff.y, diff.z);
            mc.interactionManager.updateBlockBreakingProgress(oreTarget, face);
            mc.player.swingHand(Hand.MAIN_HAND);
        } else {
            movement.tick(profile.reach - 0.5);
        }
    }

    private BlockPos findNearestInRegion() {
        int minX = Math.min(pos1.getX(), pos2.getX());
        int minY = Math.min(pos1.getY(), pos2.getY());
        int minZ = Math.min(pos1.getZ(), pos2.getZ());
        int maxX = Math.max(pos1.getX(), pos2.getX());
        int maxY = Math.max(pos1.getY(), pos2.getY());
        int maxZ = Math.max(pos1.getZ(), pos2.getZ());

        BlockPos origin = mc.player.getBlockPos();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int x = minX; x <= maxX; x++) {
            for (int y = maxY; y >= minY; y--) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (!isMatchingBlock(mc.world.getBlockState(pos))) continue;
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

    private BlockPos findNearestAroundPlayer(int rad) {
        BlockPos origin = mc.player.getBlockPos();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int dx = -rad; dx <= rad; dx++) {
            for (int dy = -12; dy <= 12; dy++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (!isMatchingBlock(mc.world.getBlockState(pos))) continue;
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

    private boolean isMatchingBlock(BlockState state) {
        if (state.isAir() || state.getBlock() == Blocks.BEDROCK || !state.getFluidState().isEmpty()) return false;
        Block b = state.getBlock();
        return switch (targetOre.getSelected()) {
            case "Вся область" -> true;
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
        if (!highlight.isValue()) return;
        if (hasRegion()) {
            Box regionBox = new Box(
                    Math.min(pos1.getX(), pos2.getX()),
                    Math.min(pos1.getY(), pos2.getY()),
                    Math.min(pos1.getZ(), pos2.getZ()),
                    Math.max(pos1.getX(), pos2.getX()) + 1.0,
                    Math.max(pos1.getY(), pos2.getY()) + 1.0,
                    Math.max(pos1.getZ(), pos2.getZ()) + 1.0
            );
            Render3D.drawBox(regionBox, ColorUtil.getColor(120, 175, 255, 160), 1.5F, true, false, false);
        }
        if (oreTarget != null) {
            Render3D.drawBox(new Box(oreTarget), ColorUtil.getColor(80, 225, 255, 220), 2.0F, true, false, false);
        }
    }
}
