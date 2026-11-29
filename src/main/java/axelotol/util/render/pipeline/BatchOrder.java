package axelotol.util.render.pipeline;

import java.util.function.IntConsumer;

final class BatchOrder {
    private static final int GROUP = 16;
    private final int slots, capacity, groups;
    private final float[] boxes, bounds, chunks;
    private final int[] counts;
    private final IntConsumer flush;

    BatchOrder(int slots, int capacity, IntConsumer flush) {
        this.slots = slots;
        this.capacity = capacity;
        this.flush = flush;
        groups = (capacity + GROUP - 1) / GROUP;
        boxes = new float[slots * capacity * 4];
        bounds = new float[slots * 4];
        chunks = new float[slots * groups * 4];
        counts = new int[slots];
    }

    void claim(int slot, float x, float y, float w, float h) {
        float x2 = x + w, y2 = y + h;
        for (int other = 0; other < slots; other++) {
            int count = counts[other];
            if (other == slot || count == 0) continue;
            if (count > GROUP && outside(bounds, other * 4, x, y, x2, y2)) continue;
            if (intersects(other, count, x, y, x2, y2)) drain(other);
        }
        int count = counts[slot];
        if (count == capacity) {
            drain(slot);
            count = 0;
        }
        int index = (slot * capacity + count) * 4;
        boxes[index] = x;
        boxes[index + 1] = y;
        boxes[index + 2] = x2;
        boxes[index + 3] = y2;
        if (count >= GROUP) {
            include(bounds, slot * 4, false, x, y, x2, y2);
            include(chunks, (slot * groups + count / GROUP) * 4, count % GROUP == 0, x, y, x2, y2);
        } else if (count == GROUP - 1) {
            int base = slot * capacity * 4;
            for (int i = base; i <= index; i += 4) {
                include(bounds, slot * 4, i == base, boxes[i], boxes[i + 1], boxes[i + 2], boxes[i + 3]);
            }
            System.arraycopy(bounds, slot * 4, chunks, slot * groups * 4, 4);
        }
        counts[slot] = count + 1;
    }

    void reset(int slot) {
        counts[slot] = 0;
    }

    private boolean intersects(int slot, int count, float x, float y, float x2, float y2) {
        int base = slot * capacity * 4;
        if (count == 1) return x2 > boxes[base] && x < boxes[base + 2] && y2 > boxes[base + 1] && y < boxes[base + 3];
        for (int start = 0; start < count; start += GROUP) {
            if (count > GROUP && outside(chunks, (slot * groups + start / GROUP) * 4, x, y, x2, y2)) continue;
            int end = base + Math.min(start + GROUP, count) * 4;
            for (int index = base + start * 4; index < end; index += 4) {
                if (x2 > boxes[index] && x < boxes[index + 2] && y2 > boxes[index + 1] && y < boxes[index + 3]) return true;
            }
        }
        return false;
    }

    private void drain(int slot) {
        reset(slot);
        flush.accept(slot);
    }

    private static boolean outside(float[] values, int index, float x, float y, float x2, float y2) {
        return x2 <= values[index] || x >= values[index + 2] || y2 <= values[index + 1] || y >= values[index + 3];
    }

    private static void include(float[] values, int index, boolean first, float x, float y, float x2, float y2) {
        values[index] = first ? x : Math.min(values[index], x);
        values[index + 1] = first ? y : Math.min(values[index + 1], y);
        values[index + 2] = first ? x2 : Math.max(values[index + 2], x2);
        values[index + 3] = first ? y2 : Math.max(values[index + 3], y2);
    }
}
