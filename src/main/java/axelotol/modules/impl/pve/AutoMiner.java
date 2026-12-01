package axelotol.modules.impl.pve;

import axelotol.cmd.Chat;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.EventType;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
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
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

import java.util.List;

@FunctionRegister(name = "AutoMiner", category = ModuleCategory.PVE, description = "Авто-шахта: копает руды или выделенную область (.am pos1 / pos2) и останавливается")
public class AutoMiner extends ModuleStructure {

    public final SelectSetting bypass = new SelectSetting("Обход", "Античит-профиль сервера")
            .value(PveBypass.Profile.labels())
            .selected(PveBypass.Profile.HOLYWORLD.label);

    public final BooleanSetting silent = new BooleanSetting("Сайлент", "Серверная наводка без поворота камеры")
            .setValue(true);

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
    private final PveBypass.CameraState cameraState = new PveBypass.CameraState();

    private BlockPos pos1;
    private BlockPos pos2;
    private BlockPos oreTarget;
    private Vec3d aimPoint;
    private PveBypass.AimHint aimHint = PveBypass.AimHint.TRACK;

    public AutoMiner() {
        super();
        settings(bypass, silent, targetOre, radius, avoidLava, highlight);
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
        aimPoint = null;
        cameraState.reset();
        if (mc.interactionManager != null) {
            mc.interactionManager.cancelBlockBreaking();
        }
        if (AngleConnection.INSTANCE.isControlledBy(this)) {
            AngleConnection.INSTANCE.release(this);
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
        if (event.getType() != EventType.PRE || mc.player == null || mc.world == null) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());
        if (oreTarget == null) {
            aimPoint = null;
            if (silent.isValue()) {
                PveBypass.holdSilent(this, profile);
            } else if (AngleConnection.INSTANCE.isControlledBy(this)) {
                AngleConnection.INSTANCE.release(this);
            }
            return;
        }
        Vec3d spot = BlockInteractionHelper.findVisibleSpot(oreTarget);
        if (spot != null && mc.player.getEyePos().squaredDistanceTo(spot) <= profile.reach * profile.reach) {
            aimPoint = spot;
            aimHint = PveBypass.AimHint.PRECISION;
            if (silent.isValue()) {
                PveBypass.rotateTo(spot, oreTarget, PveBypass.AimHint.PRECISION, profile, this);
            } else if (AngleConnection.INSTANCE.isControlledBy(this)) {
                AngleConnection.INSTANCE.release(this);
            }
        } else {
            Vec3d walkLook = PveBypass.getWalkLookPoint(movement, oreTarget);
            aimPoint = walkLook;
            aimHint = PveBypass.AimHint.TRACK;
            if (silent.isValue()) {
                if (walkLook != null) {
                    PveBypass.rotateTo(walkLook, "walk", PveBypass.AimHint.TRACK, profile, this);
                } else {
                    PveBypass.holdSilent(this, profile);
                }
            } else if (AngleConnection.INSTANCE.isControlledBy(this)) {
                AngleConnection.INSTANCE.release(this);
            }
        }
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
            BlockHitResult serverHit = raycastTarget(AngleConnection.INSTANCE.getServerAngle(), oreTarget, profile.reach);
            if (!isBreakAimReady(oreTarget, spot, serverHit, profile)) {
                return;
            }
            Direction face = serverHit != null ? serverHit.getSide() : BlockInteractionHelper.resolveFace(oreTarget, spot);
            mc.interactionManager.updateBlockBreakingProgress(oreTarget, face);
            mc.player.swingHand(Hand.MAIN_HAND);
        } else {
            movement.tick(profile.reach - 0.5);
        }
    }

    private BlockHitResult raycastTarget(Angle angle, BlockPos target, double reach) {
        if (angle == null || mc.player == null || mc.world == null) return null;
        Vec3d eyes = mc.player.getEyePos();
        Vec3d end = eyes.add(angle.toVector().multiply(reach));
        BlockHitResult hit = mc.world.raycast(new RaycastContext(
                eyes, end, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
        if (hit != null && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(target)) {
            return hit;
        }
        return null;
    }

    private boolean isBreakAimReady(BlockPos target, Vec3d spot, BlockHitResult serverHit, PveBypass.Profile profile) {
        Angle server = AngleConnection.INSTANCE.getServerAngle();
        if (server == null) return false;
        Angle active = silent.isValue() ? AngleConnection.INSTANCE.getRotation() : MathAngle.cameraAngle();
        if (silent.isValue() && !AngleConnection.INSTANCE.isControlledBy(this)) {
            return false;
        }
        if (profile.smoothRotate) {
            return serverHit != null && raycastTarget(active, target, profile.reach) != null;
        }
        Angle desired = MathAngle.calculateAngle(spot);
        return AngleConnection.computeRotationDifference(desired, server) <= profile.settleDeg
                && AngleConnection.computeRotationDifference(desired, active) <= profile.settleDeg;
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
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();
        int minY = Math.max(mc.world.getBottomY(), oy - 12);
        int maxY = Math.min(mc.world.getTopYInclusive(), oy + 12);
        int radSq = rad * rad;
        int chunkRad = (rad + 15) >> 4;
        int centerCx = ox >> 4;
        int centerCz = oz >> 4;

        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int cx = centerCx - chunkRad; cx <= centerCx + chunkRad; cx++) {
            for (int cz = centerCz - chunkRad; cz <= centerCz + chunkRad; cz++) {
                if (!mc.world.getChunkManager().isChunkLoaded(cx, cz)) continue;
                WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(cx, cz);
                if (chunk == null) continue;
                ChunkSection[] sections = chunk.getSectionArray();
                int baseX = cx << 4;
                int baseZ = cz << 4;
                for (int sIdx = 0; sIdx < sections.length; sIdx++) {
                    ChunkSection section = sections[sIdx];
                    if (section.isEmpty()) continue;
                    int sectionY = ChunkSectionPos.getBlockCoord(chunk.sectionIndexToCoord(sIdx));
                    if (sectionY > maxY || sectionY + 15 < minY) continue;
                    if (!section.hasAny(this::isMatchingBlock)) continue;
                    int yStart = Math.max(sectionY, minY) - sectionY;
                    int yEnd = Math.min(sectionY + 15, maxY) - sectionY;
                    for (int ly = yStart; ly <= yEnd; ly++) {
                        int wy = sectionY + ly;
                        for (int lx = 0; lx < 16; lx++) {
                            int wx = baseX + lx;
                            int dx = wx - ox;
                            if (dx * dx > radSq) continue;
                            for (int lz = 0; lz < 16; lz++) {
                                int wz = baseZ + lz;
                                int dz = wz - oz;
                                if (dx * dx + dz * dz > radSq) continue;
                                if (!isMatchingBlock(section.getBlockState(lx, ly, lz))) continue;
                                mutable.set(wx, wy, wz);
                                if (isNearLava(mutable)) continue;
                                double d = origin.getSquaredDistance(mutable);
                                if (d < bestDist) {
                                    bestDist = d;
                                    best = mutable.toImmutable();
                                }
                            }
                        }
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
        if (!silent.isValue() && aimPoint != null) {
            PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());
            PveBypass.rotateCameraFrame(aimPoint, cameraState, aimHint, profile);
        } else {
            cameraState.reset();
        }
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
