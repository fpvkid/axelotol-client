package axelotol.modules.impl.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.block.*;
import net.minecraft.block.enums.BedPart;
import net.minecraft.block.enums.ChestType;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.state.property.Properties;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.ColorUtil;
import axelotol.util.Instance;
import axelotol.util.animations.Easings;
import axelotol.util.animations.SmoothAnimation;
import axelotol.util.render.Render3D;
import axelotol.util.render.shader.WaterCaustic3D;

import java.util.ArrayList;
import java.util.List;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "BlockOverlay", category = ModuleCategory.RENDER, description = "Настраивает визуальное выделение блока")
public class BlockOverlay extends ModuleStructure {
    private static final int HIT_GRACE_TICKS = 5;
    private static final double CAMERA_CLEARANCE = 0.15;

    final SmoothAnimation animX = new SmoothAnimation();
    final SmoothAnimation animY = new SmoothAnimation();
    final SmoothAnimation animZ = new SmoothAnimation();

    SelectSetting mode = new SelectSetting("Стиль", "Вид выделения блока")
            .value("Аврора", "Плазма")
            .alias("Эфир", "Аврора")
            .alias("Сияние", "Аврора")
            .alias("Сетка", "Аврора")
            .alias("Кристалл", "Аврора")
            .alias("Контур", "Аврора")
            .alias("Hologram", "Аврора")
            .alias("Призма", "Аврора")
            .alias("Cyber", "Плазма")
            .alias("Тесла", "Плазма")
            .selected("Аврора");

    ColorSetting color = new ColorSetting("Цвет", "Основной цвет эффекта")
            .value(ColorUtil.getColor(0, 170, 255, 255))
            .setColorMode(ColorSetting.CLIENT_MODE);

    ColorSetting patternColor = new ColorSetting("Узор", "Дополнительный цвет эффекта")
            .value(0xFFFFFFFF)
            .setColorMode(ColorSetting.CUSTOM_MODE);

    SliderSettings alpha = new SliderSettings("Плотность", "Плотность эффекта")
            .range(0.1F, 1.0F)
            .setValue(0.5F);

    SliderSettings speed = new SliderSettings("Скорость", "Скорость движения узора")
            .range(0.1F, 2.5F)
            .setValue(1.0F);

    BlockPos renderedPos;
    BlockPos animBase;
    int missTicks;

    final List<BlockEntry> entries = new ArrayList<>();
    final List<Box> boxes = new ArrayList<>();

    String styleKey;
    boolean plasma;

    public static BlockOverlay getInstance() {
        return Instance.get(BlockOverlay.class);
    }

    public BlockOverlay() {
        super();
        settings(mode, color, patternColor, alpha, speed);
    }

    @Override
    public void deactivate() {
        resetTarget();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        resetTarget();
    }

    private void resetTarget() {
        renderedPos = null;
        animBase = null;
        missTicks = 0;
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.world == null || mc.player == null) return;

        BlockHitResult result = resolveBlockHit(event.getPartialTicks());
        if (result == null && (renderedPos == null || ++missTicks > HIT_GRACE_TICKS)) {
            renderedPos = null;
            animBase = null;
            return;
        }
        if (result != null) {
            missTicks = 0;
        }

        BlockPos target = result != null ? result.getBlockPos() : renderedPos;
        BlockState targetState = mc.world.getBlockState(target);
        VoxelShape primaryShape = targetState.getOutlineShape(mc.world, target);
        if (primaryShape.isEmpty()) return;

        collectRelatedBlocks(target, targetState, primaryShape);
        BlockPos base = getLowestPos(entries);
        updatePosition(target, base);

        mergeEntries(animX.getValue(), animY.getValue(), animZ.getValue());
        if (cameraInside()) return;

        float time = (System.currentTimeMillis() % 1_000_000L) / 1000.0F * speed.getValue();

        WaterCaustic3D.begin();
        for (int i = 0, n = boxes.size(); i < n; i++) {
            WaterCaustic3D.box(boxes.get(i));
        }
        boolean rendered = WaterCaustic3D.end(
                event.getStack(),
                color.getColorNoAlpha(),
                patternColor.getColorNoAlpha(),
                alpha.getValue(),
                time,
                1.0F,
                shaderStyle()
        );

        if (!rendered) {
            drawBoxesFallback();
        }
    }

    private String shaderStyle() {
        String selected = mode.getSelected();
        if (selected != styleKey) {
            styleKey = selected;
            plasma = mode.isSelected("Плазма");
        }
        return plasma ? "Cyber" : "Aurora";
    }

    private boolean cameraInside() {
        if (mc.gameRenderer == null || mc.gameRenderer.getCamera() == null) return false;
        net.minecraft.util.math.Vec3d camera = mc.gameRenderer.getCamera().getCameraPos();
        for (int i = 0, n = boxes.size(); i < n; i++) {
            Box box = boxes.get(i);
            if (camera.x > box.minX - CAMERA_CLEARANCE && camera.x < box.maxX + CAMERA_CLEARANCE
                    && camera.y > box.minY - CAMERA_CLEARANCE && camera.y < box.maxY + CAMERA_CLEARANCE
                    && camera.z > box.minZ - CAMERA_CLEARANCE && camera.z < box.maxZ + CAMERA_CLEARANCE) {
                return true;
            }
        }
        return false;
    }

    private void drawBoxesFallback() {
        int fallbackColor = ColorUtil.applyAlpha(color.getColorNoAlpha(), Math.max(alpha.getValue(), 0.45F));
        for (int i = 0, n = boxes.size(); i < n; i++) {
            Render3D.drawBox(boxes.get(i), fallbackColor, 1.4F, false, true, false);
        }
    }

    private void mergeEntries(double animBX, double animBY, double animBZ) {
        boxes.clear();
        if (entries.size() == 1) {
            List<Box> shapes = entries.get(0).shape.getBoundingBoxes();
            for (int i = 0, n = shapes.size(); i < n; i++) {
                boxes.add(shapes.get(i).offset(animBX, animBY, animBZ).expand(0.002));
            }
            return;
        }
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        for (int e = 0, count = entries.size(); e < count; e++) {
            BlockEntry entry = entries.get(e);
            double rx = animBX + (entry.pos.getX() - animBase.getX());
            double ry = animBY + (entry.pos.getY() - animBase.getY());
            double rz = animBZ + (entry.pos.getZ() - animBase.getZ());
            List<Box> shapes = entry.shape.getBoundingBoxes();
            for (int i = 0, n = shapes.size(); i < n; i++) {
                Box box = shapes.get(i);
                if (box.minX + rx < minX) minX = box.minX + rx;
                if (box.minY + ry < minY) minY = box.minY + ry;
                if (box.minZ + rz < minZ) minZ = box.minZ + rz;
                if (box.maxX + rx > maxX) maxX = box.maxX + rx;
                if (box.maxY + ry > maxY) maxY = box.maxY + ry;
                if (box.maxZ + rz > maxZ) maxZ = box.maxZ + rz;
            }
        }
        boxes.add(new Box(minX - 0.002, minY - 0.002, minZ - 0.002, maxX + 0.002, maxY + 0.002, maxZ + 0.002));
    }

    private record BlockEntry(BlockPos pos, VoxelShape shape) {}

    private void collectRelatedBlocks(BlockPos pos, BlockState state, VoxelShape shape) {
        entries.clear();
        entries.add(new BlockEntry(pos.toImmutable(), shape));
        Block block = state.getBlock();
        if (block instanceof ChestBlock) {
            ChestType chestType = state.get(ChestBlock.CHEST_TYPE);
            if (chestType != ChestType.SINGLE) {
                Direction facing = state.get(ChestBlock.FACING);
                Direction neighborDir = chestType == ChestType.LEFT
                        ? facing.rotateYClockwise()
                        : facing.rotateYCounterclockwise();
                BlockPos neighborPos = pos.offset(neighborDir);
                BlockState neighborState = mc.world.getBlockState(neighborPos);
                if (neighborState.getBlock() instanceof ChestBlock) {
                    entries.add(new BlockEntry(neighborPos.toImmutable(), neighborState.getOutlineShape(mc.world, neighborPos)));
                }
            }
        }

        if (block instanceof DoorBlock) {
            DoubleBlockHalf half = state.get(Properties.DOUBLE_BLOCK_HALF);
            BlockPos otherPos = half == DoubleBlockHalf.LOWER ? pos.up() : pos.down();
            BlockState otherState = mc.world.getBlockState(otherPos);
            if (otherState.getBlock() instanceof DoorBlock) {
                entries.add(new BlockEntry(otherPos.toImmutable(), otherState.getOutlineShape(mc.world, otherPos)));
            }
        }

        if (block instanceof BedBlock) {
            BedPart part = state.get(BedBlock.PART);
            Direction facing = state.get(BedBlock.FACING);
            BlockPos otherPos = part == BedPart.FOOT ? pos.offset(facing) : pos.offset(facing.getOpposite());
            BlockState otherState = mc.world.getBlockState(otherPos);
            if (otherState.getBlock() instanceof BedBlock) {
                entries.add(new BlockEntry(otherPos.toImmutable(), otherState.getOutlineShape(mc.world, otherPos)));
            }
        }

        if (state.contains(Properties.DOUBLE_BLOCK_HALF) && !(block instanceof DoorBlock)) {
            DoubleBlockHalf half = state.get(Properties.DOUBLE_BLOCK_HALF);
            BlockPos otherPos = half == DoubleBlockHalf.LOWER ? pos.up() : pos.down();
            BlockState otherState = mc.world.getBlockState(otherPos);
            if (otherState.contains(Properties.DOUBLE_BLOCK_HALF) && otherState.getBlock() == block
                    && !contains(otherPos)) {
                entries.add(new BlockEntry(otherPos.toImmutable(), otherState.getOutlineShape(mc.world, otherPos)));
            }
        }

        if (block instanceof PistonBlock) {
            if (state.get(PistonBlock.EXTENDED)) {
                Direction dir = state.get(PistonBlock.FACING);
                BlockPos headPos = pos.offset(dir);
                BlockState headState = mc.world.getBlockState(headPos);
                if (headState.getBlock() instanceof PistonHeadBlock) {
                    entries.add(new BlockEntry(headPos.toImmutable(), headState.getOutlineShape(mc.world, headPos)));
                }
            }
        }

        if (block instanceof PistonHeadBlock) {
            Direction dir = state.get(PistonHeadBlock.FACING);
            BlockPos bodyPos = pos.offset(dir.getOpposite());
            BlockState bodyState = mc.world.getBlockState(bodyPos);
            if (bodyState.getBlock() instanceof PistonBlock) {
                entries.add(new BlockEntry(bodyPos.toImmutable(), bodyState.getOutlineShape(mc.world, bodyPos)));
            }
        }
    }

    private boolean contains(BlockPos pos) {
        for (int i = 0, n = entries.size(); i < n; i++) {
            if (entries.get(i).pos.equals(pos)) return true;
        }
        return false;
    }

    private BlockPos getLowestPos(List<BlockEntry> entries) {
        BlockPos lowest = entries.get(0).pos;
        for (BlockEntry e : entries) {
            if (e.pos.getY() < lowest.getY()) lowest = e.pos;
        }
        return lowest;
    }

    private void updatePosition(BlockPos target, BlockPos base) {
        double x = base.getX();
        double y = base.getY();
        double z = base.getZ();
        boolean snap = animBase == null
                || Math.abs(animX.getValue() - x) > 10.0
                || Math.abs(animY.getValue() - y) > 10.0
                || Math.abs(animZ.getValue() - z) > 10.0;

        if (snap) {
            animX.set(x);
            animY.set(y);
            animZ.set(z);
        } else {
            animX.run(x, 0.15, Easings.EXPO_OUT, true);
            animY.run(y, 0.15, Easings.EXPO_OUT, true);
            animZ.run(z, 0.15, Easings.EXPO_OUT, true);
        }

        renderedPos = target.toImmutable();
        animBase = base.toImmutable();
        animX.update();
        animY.update();
        animZ.update();
    }

    private BlockHitResult resolveBlockHit(float tickDelta) {
        if (mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            return hit;
        }
        if (mc.options.getPerspective().isFirstPerson()) {
            return null;
        }
        HitResult playerHit = mc.player.raycast(mc.player.getBlockInteractionRange(), tickDelta, false);
        if (playerHit instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            return hit;
        }
        return null;
    }

}
