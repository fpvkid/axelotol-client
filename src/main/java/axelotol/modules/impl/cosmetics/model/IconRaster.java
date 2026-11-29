package axelotol.modules.impl.cosmetics.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class IconRaster {
    private record Point(float px, float py, float depth) {}
    private record Quad(Point first, Point second, Point third, Point fourth, int color) {}

    private IconRaster() {}

    public static int[] render(Mesh mesh, int size) {
        return render(mesh, size, false);
    }

    public static int[] renderFront(Mesh mesh, int size) {
        return render(mesh, size, false, true);
    }

    public static int[] render(Mesh mesh, int size, boolean rear) {
        return render(mesh, size, rear, false);
    }

    private static int[] render(Mesh mesh, int size, boolean rear, boolean front) {
        if (size < 1) throw new IllegalArgumentException("Invalid image size");
        int[] pixels = new int[size * size];
        if (mesh.faces().isEmpty()) return pixels;
        List<Quad> quads = new ArrayList<>();
        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
        for (Mesh.Face face : mesh.faces()) {
            Quad quad = new Quad(project(face.first(), rear, front), project(face.second(), rear, front), project(face.third(), rear, front), project(face.fourth(), rear, front), face.color());
            quads.add(quad);
            for (Point point : new Point[]{quad.first, quad.second, quad.third, quad.fourth}) {
                minX = Math.min(minX, point.px);
                minY = Math.min(minY, point.py);
                maxX = Math.max(maxX, point.px);
                maxY = Math.max(maxY, point.py);
            }
        }
        float scale = (size - 8f) / Math.max(maxX - minX, maxY - minY);
        float offsetX = (size - (maxX + minX) * scale) / 2;
        float offsetY = (size - (maxY + minY) * scale) / 2;
        float[] depth = new float[pixels.length];
        Arrays.fill(depth, Float.POSITIVE_INFINITY);
        for (Quad quad : quads) {
            Point first = screen(quad.first, scale, offsetX, offsetY);
            Point second = screen(quad.second, scale, offsetX, offsetY);
            Point third = screen(quad.third, scale, offsetX, offsetY);
            Point fourth = screen(quad.fourth, scale, offsetX, offsetY);
            triangle(pixels, depth, size, first, second, third, quad.color);
            triangle(pixels, depth, size, first, third, fourth, quad.color);
        }
        return pixels;
    }

    private static Point project(Mesh.Point point, boolean rear, boolean front) {
        if (front) return new Point(point.px(), point.py(), point.pz());
        float direction = rear ? -1 : 1;
        float horizontal = (point.px() * 0.9063f + point.pz() * 0.4226f) * direction;
        float depth = (-point.px() * 0.4226f + point.pz() * 0.9063f) * direction;
        return new Point(horizontal, point.py() * 0.9659f - depth * 0.2588f, depth * 0.9659f + point.py() * 0.2588f);
    }

    private static Point screen(Point point, float scale, float offsetX, float offsetY) {
        return new Point(point.px * scale + offsetX, point.py * scale + offsetY, point.depth);
    }

    private static void triangle(int[] pixels, float[] depth, int size, Point first, Point second, Point third, int color) {
        float area = edge(first, second, third.px, third.py);
        if (Math.abs(area) < 0.0001f) return;
        int minX = Math.max(0, (int) Math.floor(Math.min(first.px, Math.min(second.px, third.px))));
        int maxX = Math.min(size - 1, (int) Math.ceil(Math.max(first.px, Math.max(second.px, third.px))));
        int minY = Math.max(0, (int) Math.floor(Math.min(first.py, Math.min(second.py, third.py))));
        int maxY = Math.min(size - 1, (int) Math.ceil(Math.max(first.py, Math.max(second.py, third.py))));
        for (int row = minY; row <= maxY; row++) {
            for (int column = minX; column <= maxX; column++) {
                float firstWeight = edge(second, third, column + 0.5f, row + 0.5f) / area;
                float secondWeight = edge(third, first, column + 0.5f, row + 0.5f) / area;
                float thirdWeight = 1 - firstWeight - secondWeight;
                if (firstWeight < 0 || secondWeight < 0 || thirdWeight < 0) continue;
                float sample = firstWeight * first.depth + secondWeight * second.depth + thirdWeight * third.depth;
                int index = row * size + column;
                if (sample >= depth[index]) continue;
                depth[index] = sample;
                pixels[index] = color;
            }
        }
    }

    private static float edge(Point start, Point end, float posX, float posY) {
        return (posX - start.px) * (end.py - start.py) - (posY - start.py) * (end.px - start.px);
    }
}
