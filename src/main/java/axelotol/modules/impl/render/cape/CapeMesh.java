package axelotol.modules.impl.render.cape;

import static axelotol.modules.impl.render.cape.CapeCloth.*;

public final class CapeMesh {
    public static final float THICKNESS = 1f / 16f;

    @FunctionalInterface
    public interface Sink {
        void vertex(float x, float y, float z, float u, float v, float nx, float ny, float nz);
    }

    private CapeMesh() {}

    public static void emit(CapeCloth cloth, Sink sink) {
        for (int r = 0; r < ROWS; r++) for (int c = 0; c < COLS; c++) {
            int a = r * STRIDE + c, b = a + STRIDE;
            face(cloth, sink, a, 1);
            face(cloth, sink, a + 1, 1);
            face(cloth, sink, b + 1, 1);
            face(cloth, sink, b, 1);
            face(cloth, sink, a, -1);
            face(cloth, sink, b, -1);
            face(cloth, sink, b + 1, -1);
            face(cloth, sink, a + 1, -1);
        }
        for (int c = 0; c < COLS; c++) {
            float u0 = 11f + (float) c / COLS * 10f, u1 = 11f + (float) (c + 1) / COLS * 10f;
            rim(cloth, sink, c, c + 1, u0, 1f, u1, 0f, false);
            rim(cloth, sink, ROWS * STRIDE + c + 1, ROWS * STRIDE + c,
                    1f + (float) (c + 1) / COLS * 10f, 0f, 1f + (float) c / COLS * 10f, 1f, false);
        }
        for (int r = 0; r < ROWS; r++) {
            float v0 = 1f + (float) r / ROWS * 16f, v1 = 1f + (float) (r + 1) / ROWS * 16f;
            rim(cloth, sink, (r + 1) * STRIDE, r * STRIDE, 12f, v1, 11f, v0, true);
            rim(cloth, sink, r * STRIDE + COLS, (r + 1) * STRIDE + COLS, 0f, v0, 1f, v1, true);
        }
    }

    private static void face(CapeCloth c, Sink sink, int i, int side) {
        float x = (float) (i % STRIDE) / COLS, y = (float) (i / STRIDE) / ROWS;
        vertex(c, sink, i, side, side > 0 ? 11f - x * 10f : 12f + x * 10f, 1f + y * 16f,
                c.nx[i] * side, c.ny[i] * side, c.nz[i] * side);
    }

    private static void rim(CapeCloth c, Sink sink, int a, int b, float u0, float v0, float u1, float v1, boolean vertical) {
        float tx = c.lx[b] - c.lx[a], ty = c.ly[b] - c.ly[a], tz = c.lz[b] - c.lz[a];
        float x = c.nx[a] + c.nx[b], y = c.ny[a] + c.ny[b], z = c.nz[a] + c.nz[b];
        float nx = ty * z - tz * y, ny = tz * x - tx * z, nz = tx * y - ty * x;
        float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length < 1e-6f) return;
        nx /= length;
        ny /= length;
        nz /= length;
        vertex(c, sink, a, -1, u0, v0, nx, ny, nz);
        vertex(c, sink, b, -1, vertical ? u0 : u1, vertical ? v1 : v0, nx, ny, nz);
        vertex(c, sink, b, 1, u1, v1, nx, ny, nz);
        vertex(c, sink, a, 1, vertical ? u1 : u0, vertical ? v0 : v1, nx, ny, nz);
    }

    private static void vertex(CapeCloth c, Sink sink, int i, int side, float u, float v, float nx, float ny, float nz) {
        float offset = side * THICKNESS * 0.5f;
        sink.vertex(c.lx[i] + c.nx[i] * offset, c.ly[i] + c.ny[i] * offset, c.lz[i] + c.nz[i] * offset,
                u / 64f, v / 32f, nx, ny, nz);
    }
}
