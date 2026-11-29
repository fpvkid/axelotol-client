package axelotol.modules.impl.combat.web;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class WebTrapPlanner {
    private WebTrapPlanner() {}

    public enum ActionKind {
        LAVA_PICKUP,
        LAVA_HOLD,
        WEB,
        LAVA_POUR,
        SURROUND_BLOCK
    }

    public enum WebMode {
        OFF,
        FEET,
        HEAD,
        FEET_AND_HEAD;

        public static WebMode fromSetting(String selected) {
            if (selected == null) return FEET;
            return switch (selected) {
                case "Выкл" -> OFF;
                case "Голова" -> HEAD;
                case "Ноги и голова" -> FEET_AND_HEAD;
                default -> FEET;
            };
        }

        public boolean includesFeet() {
            return this == FEET || this == FEET_AND_HEAD;
        }

        public boolean includesHead() {
            return this == HEAD || this == FEET_AND_HEAD;
        }
    }

    public enum SurroundZone {
        SUPPORT,
        FEET,
        HEAD,
        ROOF
    }

    public enum BlockPriority {
        DURABLE_FIRST,
        OBSIDIAN_ONLY,
        ANY_VALID;

        public static BlockPriority fromSetting(String selected) {
            if (selected == null) return DURABLE_FIRST;
            return switch (selected) {
                case "Только обсидиан" -> OBSIDIAN_ONLY;
                case "Любые" -> ANY_VALID;
                default -> DURABLE_FIRST;
            };
        }
    }

    public enum BlockTier {
        INVALID(0),
        SOFT(1),
        MEDIUM(2),
        DURABLE(3);

        public final int rank;

        BlockTier(int rank) {
            this.rank = rank;
        }
    }

    public record SurroundCandidate(BlockPos pos, SurroundZone zone) {}

    public static Set<SurroundZone> parseSurroundZones(boolean feet, boolean head, boolean roof, boolean support) {
        Set<SurroundZone> zones = EnumSet.noneOf(SurroundZone.class);
        if (support) zones.add(SurroundZone.SUPPORT);
        if (feet) zones.add(SurroundZone.FEET);
        if (head) zones.add(SurroundZone.HEAD);
        if (roof) zones.add(SurroundZone.ROOF);
        return zones;
    }

    public static int resolveFeetY(double boxMinY) {
        return MathHelper.floor(boxMinY + 0.51);
    }

    public static List<BlockPos> collectFootCells(
            Box currentBox,
            Vec3d currentPos,
            Vec3d predictedPos,
            boolean falling) {
        if (currentBox == null || currentPos == null || predictedPos == null) {
            return List.of();
        }
        Box predBox = currentBox.offset(predictedPos.x - currentPos.x, predictedPos.y - currentPos.y, predictedPos.z - currentPos.z);
        int predY = resolveFeetY(predBox.minY);
        int currY = resolveFeetY(currentBox.minY);
        int predLowY = MathHelper.floor(predBox.minY + 0.05);
        int currLowY = MathHelper.floor(currentBox.minY + 0.05);
        LinkedHashSet<BlockPos> ordered = new LinkedHashSet<>();
        addHorizontalOverlaps(ordered, predBox, predY, predictedPos.x, predictedPos.z);
        if (predLowY < predY || falling) {
            addHorizontalOverlaps(ordered, predBox, predY - 1, predictedPos.x, predictedPos.z);
        }
        if (!predBox.equals(currentBox) || currY != predY) {
            addHorizontalOverlaps(ordered, currentBox, currY, currentPos.x, currentPos.z);
        }
        if (currLowY < currY) {
            addHorizontalOverlaps(ordered, currentBox, currLowY, currentPos.x, currentPos.z);
        }
        return new ArrayList<>(ordered);
    }

    public static BlockPos primaryFootCell(Box box) {
        if (box == null) return null;
        return new BlockPos(
                MathHelper.floor(box.getCenter().x),
                MathHelper.floor(box.minY + 0.05),
                MathHelper.floor(box.getCenter().z)
        );
    }

    public static double scoreWebCell(Box current, Box predicted, BlockPos cell, double rotationDegrees, boolean fluid) {
        return footOverlap(current, cell) * 4.0 + footOverlap(predicted, cell) * 6.0
                - Math.max(0, rotationDegrees) * 0.01 - (fluid ? 1.5 : 0);
    }

    public static double commitBonus(boolean committedCell, boolean serverAimHits) {
        double bonus = 0.0;
        if (committedCell) bonus += 1.8;
        if (serverAimHits) bonus += 3.5;
        return bonus;
    }

    private static double footOverlap(Box box, BlockPos cell) {
        double x = Math.max(0, Math.min(box.maxX, cell.getX() + 1) - Math.max(box.minX, cell.getX()));
        double z = Math.max(0, Math.min(box.maxZ, cell.getZ() + 1) - Math.max(box.minZ, cell.getZ()));
        double y = Math.max(0, Math.min(box.minY + 0.6, cell.getY() + 1) - Math.max(box.minY, cell.getY()));
        return x * y * z;
    }

    public static List<BlockPos> collectHorizontalCells(Box box, int y) {
        LinkedHashSet<BlockPos> cells = new LinkedHashSet<>();
        Vec3d center = box.getCenter();
        addHorizontalOverlaps(cells, box, y, center.x, center.z);
        return new ArrayList<>(cells);
    }

    private static void addHorizontalOverlaps(
            LinkedHashSet<BlockPos> out,
            Box box,
            int y,
            double centerX,
            double centerZ) {
        double minX = box.minX + 1e-4;
        double maxX = box.maxX - 1e-4;
        double minZ = box.minZ + 1e-4;
        double maxZ = box.maxZ - 1e-4;
        if (minX > maxX || minZ > maxZ) return;
        int x0 = MathHelper.floor(minX);
        int x1 = MathHelper.floor(maxX);
        int z0 = MathHelper.floor(minZ);
        int z1 = MathHelper.floor(maxZ);
        record CellScore(BlockPos pos, double area, double centerDistSq) {}
        List<CellScore> scored = new ArrayList<>((x1 - x0 + 1) * (z1 - z0 + 1));
        for (int bx = x0; bx <= x1; bx++) {
            double ox = Math.max(0.0, Math.min(maxX, bx + 1.0) - Math.max(minX, bx));
            if (ox <= 0.0) continue;
            for (int bz = z0; bz <= z1; bz++) {
                double oz = Math.max(0.0, Math.min(maxZ, bz + 1.0) - Math.max(minZ, bz));
                if (oz <= 0.0) continue;
                double area = ox * oz;
                double dx = (bx + 0.5) - centerX;
                double dz = (bz + 0.5) - centerZ;
                scored.add(new CellScore(new BlockPos(bx, y, bz), area, dx * dx + dz * dz));
            }
        }
        scored.sort(Comparator
                .comparingDouble(CellScore::area).reversed()
                .thenComparingDouble(CellScore::centerDistSq));
        for (CellScore entry : scored) {
            out.add(entry.pos());
        }
    }

    public static boolean intersectsAnyCell(Box box, Iterable<BlockPos> cells) {
        if (box == null || cells == null) return false;
        Box contracted = box.contract(0.02);
        for (BlockPos cell : cells) {
            if (contracted.intersects(cell.getX(), cell.getY(), cell.getZ(),
                    cell.getX() + 1.0, cell.getY() + 1.0, cell.getZ() + 1.0)) {
                return true;
            }
        }
        return false;
    }

    public static Direction playerFacingSide(BlockPos anchor, Vec3d playerPos) {
        if (anchor == null || playerPos == null) return Direction.SOUTH;
        double dx = playerPos.x - (anchor.getX() + 0.5);
        double dz = playerPos.z - (anchor.getZ() + 0.5);
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx >= 0.0 ? Direction.EAST : Direction.WEST;
        }
        return dz >= 0.0 ? Direction.SOUTH : Direction.NORTH;
    }

    public static Direction[] orderedCardinals(Direction playerSide) {
        Direction side = (playerSide == null || playerSide.getAxis().isVertical())
                ? Direction.SOUTH : playerSide;
        return new Direction[] {
                side.getOpposite(),
                side.rotateYClockwise(),
                side.rotateYCounterclockwise(),
                side
        };
    }

    public static Direction[] orderedCardinalsForEscape(Direction playerSide, Vec3d targetEscapeDir) {
        Direction side = (playerSide == null || playerSide.getAxis().isVertical())
                ? Direction.SOUTH : playerSide;
        Direction[] base = orderedCardinals(side);
        if (targetEscapeDir == null || targetEscapeDir.horizontalLengthSquared() < 1e-4) {
            return base;
        }
        double hLen = targetEscapeDir.horizontalLength();
        double nx = targetEscapeDir.x / hLen;
        double nz = targetEscapeDir.z / hLen;
        List<Direction> dirs = new ArrayList<>(4);
        for (Direction d : base) dirs.add(d);
        dirs.sort((a, b) -> {
            double da = a.getOffsetX() * nx + a.getOffsetZ() * nz - (a == side ? 0.35 : 0.0);
            double db = b.getOffsetX() * nx + b.getOffsetZ() * nz - (b == side ? 0.35 : 0.0);
            return Double.compare(db, da);
        });
        return dirs.toArray(Direction[]::new);
    }

    public static List<SurroundCandidate> collectSurroundCandidates(
            BlockPos anchorFeet,
            Vec3d playerPos,
            Set<SurroundZone> zones,
            boolean leaveAttackGap) {
        return collectSurroundCandidates(anchorFeet, playerPos, Vec3d.ZERO, zones, leaveAttackGap);
    }

    public static List<SurroundCandidate> collectSurroundCandidates(
            BlockPos anchorFeet,
            Vec3d playerPos,
            Vec3d targetEscapeDir,
            Set<SurroundZone> zones,
            boolean leaveAttackGap) {
        if (anchorFeet == null || zones == null || zones.isEmpty()) return List.of();
        Direction playerSide = playerFacingSide(anchorFeet, playerPos);
        Direction[] dirs = orderedCardinalsForEscape(playerSide, targetEscapeDir);
        BlockPos head = anchorFeet.up();
        BlockPos roof = anchorFeet.up(2);
        List<SurroundCandidate> candidates = new ArrayList<>(9);
        if (zones.contains(SurroundZone.FEET)) {
            for (Direction dir : dirs) {
                candidates.add(new SurroundCandidate(anchorFeet.offset(dir), SurroundZone.FEET));
            }
        }
        if (zones.contains(SurroundZone.HEAD)) {
            for (Direction dir : dirs) {
                if (leaveAttackGap && dir == playerSide) continue;
                candidates.add(new SurroundCandidate(head.offset(dir), SurroundZone.HEAD));
            }
        }
        if (zones.contains(SurroundZone.ROOF)) {
            candidates.add(new SurroundCandidate(roof, SurroundZone.ROOF));
        }
        return candidates;
    }

    public static List<BlockPos> collectSupportBridgeCandidates(BlockPos targetPos, Vec3d playerPos) {
        if (targetPos == null) return List.of();
        Direction playerSide = playerFacingSide(targetPos, playerPos);
        Direction[] dirs = orderedCardinals(playerSide);
        List<BlockPos> out = new ArrayList<>(9);
        out.add(targetPos.down());
        for (Direction dir : dirs) {
            out.add(targetPos.offset(dir));
        }
        for (Direction dir : dirs) {
            out.add(targetPos.offset(dir).down());
        }
        return out;
    }

    public static BlockTier classifyBlock(
            boolean fullCube,
            boolean hasBlockEntity,
            boolean fallingBlock,
            float blastResistance,
            boolean excludedSpecial) {
        if (!fullCube || hasBlockEntity || fallingBlock || excludedSpecial) {
            return BlockTier.INVALID;
        }
        if (blastResistance >= 100.0f) return BlockTier.DURABLE;
        if (blastResistance >= 4.5f) return BlockTier.MEDIUM;
        return BlockTier.SOFT;
    }

    public static int scoreBlockSlot(
            BlockTier tier,
            BlockPriority priority,
            boolean isExplicitObsidian,
            boolean offhand,
            boolean hotbar) {
        if (tier == BlockTier.INVALID || priority == null) return Integer.MIN_VALUE;
        if (priority == BlockPriority.OBSIDIAN_ONLY && !isExplicitObsidian) {
            return Integer.MIN_VALUE;
        }
        int locationBonus = offhand ? 200 : (hotbar ? 100 : 0);
        return switch (priority) {
            case DURABLE_FIRST, OBSIDIAN_ONLY -> tier.rank * 1000 + locationBonus;
            case ANY_VALID -> locationBonus * 10 + tier.rank;
        };
    }

    public static boolean shouldYieldToMelee(
            ActionKind kind,
            boolean didMeleeAttackThisTick,
            boolean pendingSlotRestore,
            boolean maceEquipPending,
            boolean meleeUrgent,
            boolean highValueMelee,
            boolean syncMelee,
            boolean alreadyControllingRotation) {
        return shouldYieldToMelee(kind, didMeleeAttackThisTick, pendingSlotRestore, maceEquipPending,
                meleeUrgent, highValueMelee, syncMelee, alreadyControllingRotation, false);
    }

    public static boolean shouldYieldToMelee(
            ActionKind kind,
            boolean didMeleeAttackThisTick,
            boolean pendingSlotRestore,
            boolean maceEquipPending,
            boolean meleeUrgent,
            boolean highValueMelee,
            boolean syncMelee,
            boolean alreadyControllingRotation,
            boolean serverAimReady) {
        if (didMeleeAttackThisTick || pendingSlotRestore || maceEquipPending) {
            return true;
        }
        if (kind == ActionKind.LAVA_PICKUP || kind == ActionKind.LAVA_HOLD) {
            return false;
        }
        if (serverAimReady && (kind == ActionKind.WEB || kind == ActionKind.LAVA_POUR)) {
            return false;
        }
        if (!syncMelee) {
            return false;
        }
        if (kind == ActionKind.SURROUND_BLOCK) {
            return meleeUrgent && (!alreadyControllingRotation || highValueMelee);
        }
        return highValueMelee && !alreadyControllingRotation;
    }
}
