package axelotol.util.autobrew;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import axelotol.util.IMinecraft;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ChestScanner implements IMinecraft {

    private static final ChestScanner INSTANCE = new ChestScanner();

    public static ChestScanner getInstance() {
        return INSTANCE;
    }

    public static class ChestSnapshot {
        public final Map<Item, Integer> items = new HashMap<>();
        public int capacity;
        public int usedSlots;

        public int freeSlots() {
            return Math.max(0, capacity - usedSlots);
        }
    }

    private final Map<BlockPos, ChestSnapshot> snapshots = new LinkedHashMap<>();

    public void scan(ScreenHandler handler, BlockPos pos) {
        if (handler == null || pos == null) {
            return;
        }

        ChestSnapshot snapshot = new ChestSnapshot();
        snapshot.capacity = BrewContainer.slotCount(handler);

        for (int i = 0; i < snapshot.capacity && i < handler.slots.size(); i++) {
            ItemStack stack = handler.getSlot(i).getStack();
            if (!stack.isEmpty()) {
                snapshot.items.merge(stack.getItem(), stack.getCount(), Integer::sum);
                snapshot.usedSlots++;
            }
        }

        snapshots.put(pos, snapshot);
    }

    public boolean isScanned(BlockPos pos) {
        return snapshots.containsKey(pos);
    }

    public int countIn(BlockPos pos, Item item) {
        ChestSnapshot snapshot = snapshots.get(pos);
        return snapshot == null ? 0 : snapshot.items.getOrDefault(item, 0);
    }

    public int distinctItems(BlockPos pos) {
        ChestSnapshot snapshot = snapshots.get(pos);
        return snapshot == null ? 0 : snapshot.items.size();
    }

    public List<BlockPos> chestsWith(Item item, List<BlockPos> candidates) {
        List<BlockPos> result = new ArrayList<>();
        for (BlockPos pos : candidates) {
            if (countIn(pos, item) > 0) {
                result.add(pos);
            }
        }
        result.sort(Comparator.comparingDouble(pos -> travelCost(pos, countIn(pos, item))));
        return result;
    }

    public BlockPos bestChestFor(Item item, List<BlockPos> candidates) {
        List<BlockPos> found = chestsWith(item, candidates);
        return found.isEmpty() ? null : found.get(0);
    }

    public BlockPos bestChestForAny(Set<Item> items, List<BlockPos> candidates) {
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos pos : candidates) {
            if (stockFor(pos, items) > 0) {
                found.add(pos);
            }
        }
        if (found.isEmpty()) {
            return null;
        }
        found.sort(Comparator.comparingDouble(pos -> travelCost(pos, stockFor(pos, items))));
        return found.get(0);
    }

    public int stockFor(BlockPos pos, Set<Item> items) {
        ChestSnapshot snapshot = snapshots.get(pos);
        if (snapshot == null) {
            return 0;
        }
        int stock = 0;
        for (Item item : items) {
            stock += snapshot.items.getOrDefault(item, 0);
        }
        return stock;
    }

    public int freeSlots(BlockPos pos) {
        ChestSnapshot snapshot = snapshots.get(pos);
        return snapshot == null ? Integer.MAX_VALUE : snapshot.freeSlots();
    }

    private double travelCost(BlockPos pos, int stock) {
        double distance = costTo(pos);
        double stockBonus = Math.min(stock, 64) * 0.35;
        return distance - stockBonus;
    }

    public List<BlockPos> byDistance(List<BlockPos> candidates) {
        List<BlockPos> sorted = new ArrayList<>(candidates);
        sorted.sort(Comparator.comparingDouble(this::costTo));
        return sorted;
    }

    public BlockPos firstUnscanned(List<BlockPos> candidates) {
        BlockPos best = null;
        double bestCost = Double.MAX_VALUE;
        for (BlockPos pos : candidates) {
            if (isScanned(pos)) {
                continue;
            }
            double cost = costTo(pos);
            if (cost < bestCost) {
                bestCost = cost;
                best = pos;
            }
        }
        return best;
    }

    public BlockPos chestWithFreeSpace(List<BlockPos> candidates) {
        List<BlockPos> sorted = byDistance(candidates);
        for (BlockPos pos : sorted) {
            ChestSnapshot snapshot = snapshots.get(pos);
            if (snapshot == null || snapshot.freeSlots() > 0) {
                return pos;
            }
        }
        return null;
    }

    public void markFull(BlockPos pos) {
        ChestSnapshot snapshot = snapshots.get(pos);
        if (snapshot != null) {
            snapshot.usedSlots = snapshot.capacity;
        }
    }

    private double costTo(BlockPos pos) {
        if (mc.player == null || mc.world == null) {
            return Double.MAX_VALUE;
        }
        double path = AStarPathfinder.pathCost(mc.player.getBlockPos(), pos);
        if (path >= Double.MAX_VALUE / 2) {
            return mc.player.getEntityPos().distanceTo(Vec3d.ofCenter(pos)) * 4.0 + 64.0;
        }
        return path;
    }

    public void forget(BlockPos pos) {
        snapshots.remove(pos);
    }

    public void clear() {
        snapshots.clear();
    }
}
