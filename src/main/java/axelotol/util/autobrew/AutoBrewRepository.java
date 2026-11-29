package axelotol.util.autobrew;

import lombok.Getter;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.enums.ChestType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import axelotol.util.config.impl.autobrew.AutoBrewConfig;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Getter
public class AutoBrewRepository {
    private static final AutoBrewRepository INSTANCE = new AutoBrewRepository();

    public static AutoBrewRepository getInstance() {
        return INSTANCE;
    }

    private final List<BlockPos> chestOutputList = new ArrayList<>();
    private final List<BlockPos> chestIngredientList = new ArrayList<>();
    private final List<BlockPos> brewingStandList = new ArrayList<>();
    private final List<BlockPos> waterSourceList = new ArrayList<>();

    public enum LocationType {
        CHEST_OUTPUT("chest_output", "Сундук выгрузки"),
        CHEST_INGREDIENTS("chest_ingredients", "Сундук"),
        BREWING_STAND("brewing_stand", "Зельеварка"),
        WATER_SOURCE("water_source", "Источник воды");

        private final String key;
        private final String displayName;

        LocationType(String key, String displayName) {
            this.key = key;
            this.displayName = displayName;
        }

        public String getKey() {
            return key;
        }

        public String getDisplayName() {
            return displayName;
        }

        public static LocationType fromKey(String key) {
            if (key == null) return null;
            if ("chest".equalsIgnoreCase(key) || "chests".equalsIgnoreCase(key)) {
                return CHEST_INGREDIENTS;
            }
            if ("output".equalsIgnoreCase(key) || "unload".equalsIgnoreCase(key)) {
                return CHEST_OUTPUT;
            }
            for (LocationType type : values()) {
                if (type.key.equalsIgnoreCase(key) || type.name().equalsIgnoreCase(key)) {
                    return type;
                }
            }
            return null;
        }
    }

    public boolean addLocation(LocationType type, BlockPos pos) {
        return addLocation(type, pos, null);
    }

    public boolean addLocation(LocationType type, BlockPos pos, World world) {
        List<BlockPos> list = getList(type);
        if (list == null) return false;

        boolean added = false;
        if (!list.contains(pos)) {
            list.add(pos);
            added = true;
        }

        if (world != null && (type == LocationType.CHEST_OUTPUT || type == LocationType.CHEST_INGREDIENTS)) {
            BlockPos pairPos = pairOf(pos, world);
            if (pairPos != null && !list.contains(pairPos)) {
                list.add(pairPos);
                added = true;
            }
        }

        if (added) {
            AutoBrewConfig.getInstance().markDirty();
        }

        return added;
    }

    public boolean removeLocation(LocationType type, BlockPos pos) {
        List<BlockPos> list = getList(type);
        if (list != null) {
            boolean removed = list.remove(pos);
            if (removed) {
                notifySelectorRemoved(pos);
                AutoBrewConfig.getInstance().markDirty();
            }
            return removed;
        }
        return false;
    }

    public void clearLocations(LocationType type) {
        List<BlockPos> list = getList(type);
        if (list != null) {
            list.clear();
            notifySelectorCleared(type);
            AutoBrewConfig.getInstance().markDirty();
        }
    }

    public void clearAll() {
        chestOutputList.clear();
        chestIngredientList.clear();
        brewingStandList.clear();
        waterSourceList.clear();
        notifySelectorCleared(null);
        AutoBrewConfig.getInstance().markDirty();
    }

    private static void notifySelectorCleared(LocationType type) {
        try {
            BindSelector.getInstance().onRepositoryCleared(type);
        } catch (Throwable ignored) {
        }
    }

    private static void notifySelectorRemoved(BlockPos pos) {
        try {
            BindSelector.getInstance().onRepositoryRemoved(pos);
        } catch (Throwable ignored) {
        }
    }

    public List<BlockPos> getList(LocationType type) {
        if (type == null) return Collections.emptyList();
        return switch (type) {
            case CHEST_OUTPUT -> chestOutputList;
            case CHEST_INGREDIENTS -> chestIngredientList;
            case BREWING_STAND -> brewingStandList;
            case WATER_SOURCE -> waterSourceList;
        };
    }

    public boolean isEmpty() {
        return totalCount() == 0;
    }

    public boolean isFullyConfigured() {
        return describeMissing().isEmpty();
    }

    public void applySelection(java.util.Map<LocationType, List<BlockPos>> selection, World world) {
        if (selection == null) {
            return;
        }
        for (LocationType type : LocationType.values()) {
            List<BlockPos> target = getList(type);
            target.clear();
            List<BlockPos> source = selection.get(type);
            if (source == null) {
                continue;
            }
            for (BlockPos pos : source) {
                if (pos == null || target.contains(pos)) {
                    continue;
                }
                target.add(pos);
                if (type != LocationType.CHEST_OUTPUT && type != LocationType.CHEST_INGREDIENTS) {
                    continue;
                }
                BlockPos pair = pairOf(pos, world);
                if (pair != null && !target.contains(pair)) {
                    target.add(pair);
                }
            }
        }
        AutoBrewConfig.getInstance().markDirty();
    }

    public java.util.Map<LocationType, List<BlockPos>> snapshot() {
        java.util.Map<LocationType, List<BlockPos>> copy = new java.util.LinkedHashMap<>();
        for (LocationType type : LocationType.values()) {
            copy.put(type, new ArrayList<>(getList(type)));
        }
        return copy;
    }

    public static BlockPos pairOf(BlockPos pos, World world) {
        if (world == null || pos == null) {
            return null;
        }
        BlockState state = world.getBlockState(pos);
        if (!(state.getBlock() instanceof ChestBlock)) {
            return null;
        }
        ChestType chestType = state.get(ChestBlock.CHEST_TYPE);
        if (chestType == ChestType.SINGLE) {
            return null;
        }
        Direction facing = state.get(ChestBlock.FACING);
        Direction primary = chestType == ChestType.LEFT
                ? facing.rotateYClockwise()
                : facing.rotateYCounterclockwise();

        BlockPos candidate = pos.offset(primary);
        if (isComplementaryHalf(world, candidate, state, chestType, facing)) {
            return candidate;
        }

        BlockPos fallback = pos.offset(primary.getOpposite());
        if (isComplementaryHalf(world, fallback, state, chestType, facing)) {
            return fallback;
        }
        return null;
    }

    private static boolean isComplementaryHalf(World world, BlockPos pos, BlockState origin,
                                               ChestType originType, Direction originFacing) {
        BlockState state = world.getBlockState(pos);
        if (state.getBlock() != origin.getBlock()) {
            return false;
        }
        if (state.get(ChestBlock.FACING) != originFacing) {
            return false;
        }
        ChestType type = state.get(ChestBlock.CHEST_TYPE);
        return originType == ChestType.LEFT ? type == ChestType.RIGHT : type == ChestType.LEFT;
    }

    public List<BlockPos> canonicalList(LocationType type, World world) {
        List<BlockPos> source = getList(type);
        List<BlockPos> result = new ArrayList<>();
        Set<BlockPos> consumed = new HashSet<>();

        for (BlockPos pos : source) {
            if (consumed.contains(pos)) {
                continue;
            }
            result.add(pos);
            consumed.add(pos);
            BlockPos pair = pairOf(pos, world);
            if (pair != null) {
                consumed.add(pair);
            }
        }
        return result;
    }

    public boolean hasAnyChest() {
        return !chestIngredientList.isEmpty() || !chestOutputList.isEmpty();
    }

    public List<BlockPos> canonicalChests(World world) {
        List<BlockPos> result = new ArrayList<>();
        Set<BlockPos> consumed = new HashSet<>();
        for (LocationType type : new LocationType[]{LocationType.CHEST_INGREDIENTS, LocationType.CHEST_OUTPUT}) {
            for (BlockPos pos : getList(type)) {
                if (consumed.contains(pos)) {
                    continue;
                }
                result.add(pos);
                consumed.add(pos);
                BlockPos pair = pairOf(pos, world);
                if (pair != null) {
                    consumed.add(pair);
                }
            }
        }
        return result;
    }

    public List<String> describeMissing() {
        List<String> missing = new ArrayList<>();
        if (!hasAnyChest()) {
            missing.add(LocationType.CHEST_INGREDIENTS.getDisplayName());
        }
        if (brewingStandList.isEmpty()) {
            missing.add(LocationType.BREWING_STAND.getDisplayName());
        }
        if (waterSourceList.isEmpty()) {
            missing.add(LocationType.WATER_SOURCE.getDisplayName());
        }
        return missing;
    }

    public int totalCount() {
        return chestOutputList.size() + chestIngredientList.size() + brewingStandList.size() + waterSourceList.size();
    }
}
