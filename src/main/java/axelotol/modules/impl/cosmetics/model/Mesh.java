package axelotol.modules.impl.cosmetics.model;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public record Mesh(List<Face> faces) {
    public record Point(float px, float py, float pz) {}
    public record Face(Point first, Point second, Point third, Point fourth, int color, Point normal) {
        public Face(Point first, Point second, Point third, Point fourth, int color) {
            this(first, second, third, fourth, color, normal(first, second, third));
        }

        private static Point normal(Point first, Point second, Point third) {
            Vector3f normal = new Vector3f(second.px - first.px, second.py - first.py, second.pz - first.pz)
                    .cross(third.px - first.px, third.py - first.py, third.pz - first.pz).normalize();
            return new Point(normal.x, normal.y, normal.z);
        }
    }

    public Mesh {
        faces = List.copyOf(faces);
    }

    public void render(MatrixStack.Entry entry, VertexConsumer vertices, int light) {
        for (Face face : faces) {
            vertex(entry, vertices, face.first, face, light);
            vertex(entry, vertices, face.second, face, light);
            vertex(entry, vertices, face.third, face, light);
            vertex(entry, vertices, face.fourth, face, light);
        }
    }

    private static void vertex(MatrixStack.Entry entry, VertexConsumer vertices, Point point, Face face, int light) {
        vertices.vertex(entry, point.px, point.py, point.pz).color(face.color).texture(0.5f, 0.5f)
                .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(entry, face.normal.px, face.normal.py, face.normal.pz);
    }

    static int shade(int color, float factor) {
        return 0xFF000000 | Math.min(255, Math.round((color >> 16 & 255) * factor)) << 16
                | Math.min(255, Math.round((color >> 8 & 255) * factor)) << 8
                | Math.min(255, Math.round((color & 255) * factor));
    }

    public static final class Builder {
        private final List<Face> faces = new ArrayList<>();

        public Builder box(float left, float top, float front, float width, float height, float depth, int color) {
            return box(new Matrix4f(), left, top, front, width, height, depth, color);
        }

        public Builder softBox(float left, float top, float front, float width, float height, float depth, int color) {
            if (width <= 0 || height <= 0 || depth <= 0) throw new IllegalArgumentException("Invalid box size");
            float[] half = {width / 2, height / 2, depth / 2};
            Point center = new Point(left + half[0], top + half[1], front + half[2]);
            float bevel = Math.min(0.45f, Math.min(width, Math.min(height, depth)) * 0.16f);
            for (int axis = 0; axis < 3; axis++) for (int side : new int[]{-1, 1}) {
                Point[] points = new Point[4];
                for (int corner = 0; corner < 4; corner++) {
                    float[] coords = new float[3];
                    coords[axis] = half[axis] * side;
                    coords[(axis + 1) % 3] = (half[(axis + 1) % 3] - bevel) * (corner < 2 ? -1 : 1);
                    coords[(axis + 2) % 3] = (half[(axis + 2) % 3] - bevel) * (corner == 0 || corner == 3 ? -1 : 1);
                    points[corner] = point(center, coords);
                }
                outward(points, center, color);
            }
            for (int axis = 0; axis < 3; axis++) for (int first : new int[]{-1, 1}) for (int second : new int[]{-1, 1}) {
                Point[] points = new Point[4];
                int across = (axis + 1) % 3, other = (axis + 2) % 3;
                for (int corner = 0; corner < 4; corner++) {
                    float[] coords = new float[3];
                    coords[axis] = (half[axis] - bevel) * (corner < 2 ? -1 : 1);
                    boolean outer = corner == 0 || corner == 3;
                    coords[across] = first * (half[across] - (outer ? 0 : bevel));
                    coords[other] = second * (half[other] - (outer ? bevel : 0));
                    points[corner] = point(center, coords);
                }
                outward(points, center, color);
            }
            for (int sideX : new int[]{-1, 1}) for (int sideY : new int[]{-1, 1}) for (int sideZ : new int[]{-1, 1}) {
                int[] sides = {sideX, sideY, sideZ};
                Point[] points = new Point[4];
                for (int corner = 0; corner < 3; corner++) {
                    float[] coords = new float[3];
                    for (int axis = 0; axis < 3; axis++) coords[axis] = sides[axis] * (half[axis] - (corner == axis ? 0 : bevel));
                    points[corner] = point(center, coords);
                }
                points[3] = points[0];
                outward(points, center, color);
            }
            return this;
        }

        private Point point(Point center, float[] coords) {
            return new Point(center.px + coords[0], center.py + coords[1], center.pz + coords[2]);
        }

        private void outward(Point[] points, Point center, int color) {
            Point normal = Face.normal(points[0], points[1], points[2]);
            Point first = points[0];
            float dot = normal.px * (first.px - center.px) + normal.py * (first.py - center.py) + normal.pz * (first.pz - center.pz);
            if (dot >= 0) face(points[0], points[1], points[2], points[3], color);
            else face(points[2], points[1], points[0], points[3], color);
        }

        public Builder tilt(float left, float top, float front, float width, float height, float depth, float angle, int color) {
            Matrix4f pose = new Matrix4f().translation(left + width / 2, top + height / 2, front + depth / 2)
                    .rotateZ((float) Math.toRadians(angle));
            return box(pose, -width / 2, -height / 2, -depth / 2, width, height, depth, color);
        }

        public Builder beam(float startX, float startY, float startZ, float endX, float endY, float endZ, float width, int color) {
            Vector3f direction = new Vector3f(endX - startX, endY - startY, endZ - startZ);
            float length = direction.length();
            if (length < 0.001f) throw new IllegalArgumentException("Empty beam");
            direction.div(length);
            Matrix4f pose = new Matrix4f().translation(startX, startY, startZ)
                    .rotate(new org.joml.Quaternionf().rotationTo(new Vector3f(0, 1, 0), direction));
            return box(pose, -width / 2, 0, -width / 2, width, length, width, color);
        }

        public Builder gem(float centerX, float centerY, float centerZ, float radius, float height, int color) {
            Point top = new Point(centerX, centerY - height / 2, centerZ);
            Point bottom = new Point(centerX, centerY + height / 2, centerZ);
            Point[] ring = {new Point(centerX - radius, centerY, centerZ), new Point(centerX, centerY, centerZ - radius),
                    new Point(centerX + radius, centerY, centerZ), new Point(centerX, centerY, centerZ + radius)};
            for (int side = 0; side < 4; side++) {
                face(top, ring[side], ring[(side + 1) % 4], top, color);
                face(bottom, ring[(side + 1) % 4], ring[side], bottom, color);
            }
            return this;
        }

        public Builder triangle(Point first, Point second, Point third, int color) {
            face(first, second, third, first, color);
            return this;
        }

        public Builder add(Mesh mesh, float offsetX, float offsetY, float offsetZ) {
            for (Face face : mesh.faces) {
                faces.add(new Face(move(face.first, offsetX, offsetY, offsetZ), move(face.second, offsetX, offsetY, offsetZ),
                        move(face.third, offsetX, offsetY, offsetZ), move(face.fourth, offsetX, offsetY, offsetZ), face.color));
            }
            return this;
        }

        private Point move(Point point, float offsetX, float offsetY, float offsetZ) {
            return new Point(point.px + offsetX, point.py + offsetY, point.pz + offsetZ);
        }

        private Builder box(Matrix4f pose, float left, float top, float front, float width, float height, float depth, int color) {
            if (width <= 0 || height <= 0 || depth <= 0) throw new IllegalArgumentException("Invalid box size");
            Point[] points = new Point[8];
            for (int index = 0; index < 8; index++) {
                Vector3f point = pose.transformPosition(new Vector3f(left + ((index & 1) == 0 ? 0 : width),
                        top + ((index & 2) == 0 ? 0 : height), front + ((index & 4) == 0 ? 0 : depth)));
                points[index] = new Point(point.x, point.y, point.z);
            }
            face(points[0], points[2], points[3], points[1], color);
            face(points[4], points[5], points[7], points[6], color);
            face(points[0], points[4], points[6], points[2], color);
            face(points[1], points[3], points[7], points[5], color);
            face(points[0], points[1], points[5], points[4], color);
            face(points[2], points[6], points[7], points[3], color);
            return this;
        }

        private void face(Point first, Point second, Point third, Point fourth, int color) {
            Vector3f edge = new Vector3f(second.px - first.px, second.py - first.py, second.pz - first.pz);
            Vector3f normal = edge.cross(third.px - first.px, third.py - first.py, third.pz - first.pz).normalize();
            float shade = 0.76f + 0.24f * Math.max(0, normal.dot(-0.35f, -0.8f, -0.48f));
            faces.add(new Face(first, second, third, fourth, Mesh.shade(color, shade)));
        }

        public Mesh build() {
            return new Mesh(faces);
        }
    }
}
