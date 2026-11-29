package axelotol.util.render.item;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;

public final class ItemEdges {
    private ItemEdges() {}

    public static void add(byte[] edges, int w, int h, IntPredicate solid) {
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                if (!solid.test(i)) continue;
                if (y == 0 || !solid.test(i - w)) edges[i] |= 1;
                if (y == h - 1 || !solid.test(i + w)) edges[i] |= 2;
                if (x == 0 || !solid.test(i - 1)) edges[i] |= 4;
                if (x == w - 1 || !solid.test(i + 1)) edges[i] |= 8;
            }
        }
    }

    public static List<Span> merge(byte[] edges, int w, int h) {
        List<Span> spans = new ArrayList<>();
        for (int side = 0; side < 4; side++) {
            boolean horizontal = side < 2;
            int rows = horizontal ? h : w;
            int cols = horizontal ? w : h;
            int mask = 1 << side;
            for (int row = 0; row < rows; row++) {
                int start = -1;
                for (int col = 0; col <= cols; col++) {
                    int i = horizontal ? row * w + col : col * w + row;
                    boolean edge = col < cols && (edges[i] & mask) != 0;
                    if (edge && start < 0) start = col;
                    if (!edge && start >= 0) {
                        spans.add(new Span(horizontal ? start : row, horizontal ? row : start, col - start, side));
                        start = -1;
                    }
                }
            }
        }
        return spans;
    }

    public record Span(int x, int y, int length, int side) {}
}
