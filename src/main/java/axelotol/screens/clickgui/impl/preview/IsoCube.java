package axelotol.screens.clickgui.impl.preview;

import axelotol.util.render.Render2D;

public final class IsoCube {

    private static final float COS_Y = -0.70710678f;
    private static final float SIN_Y = -0.70710678f;
    private static final float COS_X = 0.8660254f;
    private static final float SIN_X = -0.5f;

    private static final int[][] EDGES = {
            {0, 1}, {1, 3}, {3, 2}, {2, 0},
            {4, 5}, {5, 7}, {7, 6}, {6, 4},
            {0, 4}, {1, 5}, {2, 6}, {3, 7}
    };

    private IsoCube() {
    }

    public static float[] corners(float centerX, float centerY, float size) {
        float[] points = new float[16];
        int index = 0;
        for (int i = 0; i < 8; i++) {
            float x = ((i & 1) == 0 ? -0.5f : 0.5f) * size;
            float y = ((i & 2) == 0 ? -0.5f : 0.5f) * size;
            float z = ((i & 4) == 0 ? -0.5f : 0.5f) * size;

            float rx = x * COS_Y + z * SIN_Y;
            float rz = -x * SIN_Y + z * COS_Y;
            float ry = y * COS_X - rz * SIN_X;

            points[index++] = centerX + rx;
            points[index++] = centerY + ry;
        }
        return points;
    }

    public static void outline(float centerX, float centerY, float size, int color, float thickness) {
        float[] p = corners(centerX, centerY, size);
        for (int[] edge : EDGES) {
            line(p[edge[0] * 2], p[edge[0] * 2 + 1], p[edge[1] * 2], p[edge[1] * 2 + 1], color, thickness);
        }
    }

    public static void fill(float centerX, float centerY, float size, int color) {
        float[] p = corners(centerX, centerY, size);
        float minY = Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        for (int i = 0; i < 8; i++) {
            minY = Math.min(minY, p[i * 2 + 1]);
            maxY = Math.max(maxY, p[i * 2 + 1]);
        }

        float step = 0.9f;
        for (float y = minY; y < maxY; y += step) {
            float rowCenter = y + step * 0.5f;
            float left = Float.MAX_VALUE;
            float right = -Float.MAX_VALUE;
            for (int[] edge : EDGES) {
                float ax = p[edge[0] * 2];
                float ay = p[edge[0] * 2 + 1];
                float bx = p[edge[1] * 2];
                float by = p[edge[1] * 2 + 1];
                if (Math.abs(by - ay) < 0.0001f) continue;
                float t = (rowCenter - ay) / (by - ay);
                if (t < 0f || t > 1f) continue;
                float ix = ax + (bx - ax) * t;
                left = Math.min(left, ix);
                right = Math.max(right, ix);
            }
            if (right <= left) continue;
            Render2D.rect(left, y, right - left, step + 0.3f, color);
        }
    }

    private static void line(float x1, float y1, float x2, float y2, int color, float thickness) {
        if (Math.abs(y1 - y2) < 0.01f) {
            Render2D.rect(Math.min(x1, x2), y1 - thickness * 0.5f, Math.abs(x2 - x1), thickness, color);
            return;
        }
        if (Math.abs(x1 - x2) < 0.01f) {
            Render2D.rect(x1 - thickness * 0.5f, Math.min(y1, y2), thickness, Math.abs(y2 - y1), color);
            return;
        }
        float dx = x2 - x1;
        float dy = y2 - y1;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        int steps = Math.max(2, (int) (length / 0.6f));
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps;
            Render2D.rect(x1 + dx * t - thickness * 0.5f, y1 + dy * t - thickness * 0.5f,
                    thickness, thickness, color);
        }
    }
}
