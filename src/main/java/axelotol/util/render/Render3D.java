package axelotol.util.render;

import lombok.Setter;
import lombok.experimental.UtilityClass;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Pair;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import axelotol.util.IMinecraft;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.util.ColorUtil;
import axelotol.util.math.MathUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@UtilityClass
public class Render3D implements IMinecraft {
    private static final int SHAPE_CACHE_CAP = 512;
    private final Map<VoxelShape, Pair<List<Box>, double[]>> SHAPE_OUTLINES = shapeCache();
    private final Map<VoxelShape, List<Box>> SHAPE_BOXES = shapeCache();

    private final ArrayList<Line> LINE_POOL = new ArrayList<>(256);
    private final ArrayList<Quad> QUAD_POOL = new ArrayList<>(256);
    private final ArrayList<GradientQuad> GRADIENT_POOL = new ArrayList<>(256);
    private static final int MAX_BATCH_ENTRIES = 65536;
    private int lineCount;
    private int quadCount;
    private int gradientCount;

    public final Matrix4f lastProjMat = new Matrix4f();
    public final Matrix4f lastModMat = new Matrix4f();
    public final Matrix4f lastWorldSpaceMatrix = new Matrix4f();
    public final Matrix4f lastViewMatrix = new Matrix4f();

    @Setter
    public MatrixStack.Entry lastWorldSpaceEntry = new MatrixStack().peek();
    @Setter
    public float lastTickDelta = 1.0f;
    @Setter
    public Vec3d lastCameraPos = Vec3d.ZERO;
    @Setter
    public Quaternionf lastCameraRotation = new Quaternionf();

    private float circleStep;

    private static final int RING_SEGMENTS = 56;
    private static final double[] RING_COS = new double[RING_SEGMENTS + 1];
    private static final double[] RING_SIN = new double[RING_SEGMENTS + 1];

    static {
        for (int i = 0; i <= RING_SEGMENTS; i++) {
            double angle = i * MathUtils.PI2 / RING_SEGMENTS;
            RING_COS[i] = Math.cos(angle);
            RING_SIN[i] = -Math.sin(angle);
        }
    }

    private <V> Map<VoxelShape, V> shapeCache() {
        return new LinkedHashMap<>(64, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<VoxelShape, V> eldest) {
                return size() > SHAPE_CACHE_CAP;
            }
        };
    }

    private double[] cellMin = new double[0];
    private double[] cellMax = new double[0];

    private double smoothY = 0;

    public void updateTargetEsp(float deltaTime) {
        circleStep += 0.055f * deltaTime;
        if (circleStep > (float) MathUtils.PI2 * 512f) circleStep -= (float) MathUtils.PI2 * 512f;
    }

    public void updateTargetEsp() {
        updateTargetEsp(1.0f);
    }

    public float getCircleStep() {
        return circleStep;
    }

    private double easeInOutSine(double t) {
        return -(Math.cos(Math.PI * t) - 1) / 2;
    }

    private double smoothSinAnimation(double input) {
        double sin = (Math.sin(input) + 1) / 2;
        return easeInOutSine(sin);
    }

    public void onWorldRender(WorldRenderEvent e) {
        if (mc.world == null || mc.player == null) {
            lineCount = 0;
            quadCount = 0;
            gradientCount = 0;
            return;
        }

        MatrixStack matrices = e.getStack();
        VertexConsumerProvider.Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();

        Vec3d cameraPos = lastCameraPos;

        renderGradientQuads(matrices, immediate, cameraPos);
        renderQuads(matrices, immediate, cameraPos);
        renderLines(matrices, immediate, cameraPos);

        immediate.draw();
    }

    private void renderLines(MatrixStack matrices, VertexConsumerProvider.Immediate immediate, Vec3d cameraPos) {
        if (lineCount == 0) return;

        MatrixStack.Entry entry = matrices.peek();
        VertexConsumer target = null;
        for (int i = 0; i < lineCount; i++) {
            Line line = LINE_POOL.get(i);
            if (line.depth) continue;
            if (target == null) {
                target = immediate.getBuffer(axelotol.util.render.clientpipeline.ClientPipelines.LINES_NO_DEPTH);
            }
            drawLineVertex(entry, target, line, cameraPos);
        }

        target = null;
        for (int i = 0; i < lineCount; i++) {
            Line line = LINE_POOL.get(i);
            if (!line.depth) continue;
            if (target == null) {
                target = immediate.getBuffer(RenderLayers.lines());
            }
            drawLineVertex(entry, target, line, cameraPos);
        }

        lineCount = 0;
    }

    private void drawLineVertex(MatrixStack.Entry entry, VertexConsumer buffer, Line line, Vec3d cameraPos) {
        loadNormal(line.x1 - line.x2, line.y1 - line.y2, line.z1 - line.z2);

        float x1 = (float) (line.x1 - cameraPos.x);
        float y1 = (float) (line.y1 - cameraPos.y);
        float z1 = (float) (line.z1 - cameraPos.z);

        float x2 = (float) (line.x2 - cameraPos.x);
        float y2 = (float) (line.y2 - cameraPos.y);
        float z2 = (float) (line.z2 - cameraPos.z);

        buffer.vertex(entry, x1, y1, z1)
                .color(line.colorStart)
                .normal(entry, NORMAL_BUF)
                .lineWidth(line.width);
        buffer.vertex(entry, x2, y2, z2)
                .color(line.colorEnd)
                .normal(entry, NORMAL_BUF)
                .lineWidth(line.width);
    }

    private void renderQuads(MatrixStack matrices, VertexConsumerProvider.Immediate immediate, Vec3d cameraPos) {
        if (quadCount == 0) return;

        MatrixStack.Entry entry = matrices.peek();
        VertexConsumer buffer = immediate.getBuffer(RenderLayers.debugFilledBox());

        for (int i = 0; i < quadCount; i++) {
            drawQuadVertex(entry, buffer, QUAD_POOL.get(i), cameraPos);
        }

        quadCount = 0;
    }

    private void drawQuadVertex(MatrixStack.Entry entry, VertexConsumer buffer, Quad quad, Vec3d cameraPos) {
        buffer.vertex(entry, (float) (quad.x1 - cameraPos.x), (float) (quad.y1 - cameraPos.y),
                (float) (quad.z1 - cameraPos.z)).color(quad.color);
        buffer.vertex(entry, (float) (quad.x2 - cameraPos.x), (float) (quad.y2 - cameraPos.y),
                (float) (quad.z2 - cameraPos.z)).color(quad.color);
        buffer.vertex(entry, (float) (quad.x3 - cameraPos.x), (float) (quad.y3 - cameraPos.y),
                (float) (quad.z3 - cameraPos.z)).color(quad.color);
        buffer.vertex(entry, (float) (quad.x4 - cameraPos.x), (float) (quad.y4 - cameraPos.y),
                (float) (quad.z4 - cameraPos.z)).color(quad.color);
    }

    private void renderGradientQuads(MatrixStack matrices, VertexConsumerProvider.Immediate immediate, Vec3d cameraPos) {
        if (gradientCount == 0) return;

        MatrixStack.Entry entry = matrices.peek();
        VertexConsumer buffer = immediate.getBuffer(RenderLayers.debugFilledBox());

        for (int i = 0; i < gradientCount; i++) {
            drawGradientQuadVertex(entry, buffer, GRADIENT_POOL.get(i), cameraPos);
        }

        gradientCount = 0;
    }

    private void drawGradientQuadVertex(MatrixStack.Entry entry, VertexConsumer buffer, GradientQuad quad, Vec3d cameraPos) {
        buffer.vertex(entry, (float) (quad.x1 - cameraPos.x), (float) (quad.y1 - cameraPos.y),
                (float) (quad.z1 - cameraPos.z)).color(quad.c1);
        buffer.vertex(entry, (float) (quad.x2 - cameraPos.x), (float) (quad.y2 - cameraPos.y),
                (float) (quad.z2 - cameraPos.z)).color(quad.c2);
        buffer.vertex(entry, (float) (quad.x3 - cameraPos.x), (float) (quad.y3 - cameraPos.y),
                (float) (quad.z3 - cameraPos.z)).color(quad.c3);
        buffer.vertex(entry, (float) (quad.x4 - cameraPos.x), (float) (quad.y4 - cameraPos.y),
                (float) (quad.z4 - cameraPos.z)).color(quad.c4);
    }

    public void drawCircle(MatrixStack matrix, LivingEntity lastTarget, float anim, float red, int baseColor1, int baseColor2, int styleIndex) {
        if (lastTarget == null) return;
        drawTargetCircle(lastTarget, MathUtils.interpolate(lastTarget), anim, red, 1f, baseColor1, baseColor2);
    }

    public void drawTargetCircle(LivingEntity lastTarget, Vec3d target, float anim, float red,
                                 float scale, int baseColor1, int baseColor2) {
        if (lastTarget == null || target == null || mc.player == null) return;

        boolean canSee = false;

        float hit = Math.min(red * 2f, 1f);
        float hitPunch = (float) Math.sin(hit * Math.PI);
        int color1 = ColorUtil.lerpColor(baseColor1, 0xFFFF0000, red);
        int color2 = ColorUtil.lerpColor(baseColor2, 0xFFFF0000, red);

        float radius = Math.max(0.32f, lastTarget.getWidth() * 0.62f) * scale * (1f + hitPunch * 0.14f);
        float height = Math.max(0.6f, lastTarget.getHeight());
        float ease = anim * anim * (3f - 2f * anim);
        float shown = radius * ease;

        double sweep = smoothSinAnimation(circleStep);
        double ringY = 0.06 + sweep * (height - 0.12);
        smoothY = lerp(smoothY, ringY, 0.22);

        float spin = circleStep * 0.85f;
        int segments = 56;

        drawTargetHalo(target, shown, segments, color1, color2, anim, canSee);
        drawTargetPillars(target, height, shown, spin, color1, color2, anim, canSee);
        drawTargetRing(target, smoothY, shown, segments, spin, color1, color2, anim, hitPunch, canSee);
    }

    private void drawTargetRing(Vec3d target, double y, float radius, int segments, float spin,
                                int color1, int color2, float anim, float hitPunch, boolean canSee) {
        float bandWidth = 0.055f + hitPunch * 0.03f;
        double inner = radius * (1.0 - bandWidth);
        double outer = radius * (1.0 + bandWidth);

        for (int i = 0; i < segments; i++) {
            double a0 = i * MathUtils.PI2 / segments;
            double a1 = (i + 1) * MathUtils.PI2 / segments;

            double cos0 = Math.cos(a0);
            double sin0 = -Math.sin(a0);
            double cos1 = Math.cos(a1);
            double sin1 = -Math.sin(a1);

            float head0 = cometHead(a0, spin);
            float head1 = cometHead(a1, spin);

            int c0 = ColorUtil.multAlpha(ColorUtil.lerpColor(color2, color1, head0),
                    anim * (0.16f + 0.84f * head0));
            int c1 = ColorUtil.multAlpha(ColorUtil.lerpColor(color2, color1, head1),
                    anim * (0.16f + 0.84f * head1));

            double in0x = target.x + cos0 * inner;
            double in0z = target.z + sin0 * inner;
            double in1x = target.x + cos1 * inner;
            double in1z = target.z + sin1 * inner;
            double out0x = target.x + cos0 * outer;
            double out0z = target.z + sin0 * outer;
            double out1x = target.x + cos1 * outer;
            double out1z = target.z + sin1 * outer;
            double ringY = target.y + y;

            drawGradientQuad(in0x, ringY, in0z, in1x, ringY, in1z, out1x, ringY, out1z, out0x, ringY, out0z,
                    c0, c1, c1, c0, canSee);
            drawGradientQuad(out0x, ringY, out0z, out1x, ringY, out1z, in1x, ringY, in1z, in0x, ringY, in0z,
                    c0, c1, c1, c0, canSee);

            int edge0 = ColorUtil.multAlpha(color1, anim * (0.20f + 0.80f * head0));
            int edge1 = ColorUtil.multAlpha(color1, anim * (0.20f + 0.80f * head1));
            drawLine(target.x + cos0 * radius, ringY, target.z + sin0 * radius,
                    target.x + cos1 * radius, ringY, target.z + sin1 * radius,
                    edge0, edge1, 1.6f + hitPunch, canSee);
        }
    }

    private float cometHead(double angle, float spin) {
        double delta = angle - spin;
        double wrapped = delta - MathUtils.PI2 * Math.floor(delta / MathUtils.PI2);
        float t = (float) (1.0 - wrapped / MathUtils.PI2);
        return t * t * t;
    }

    private void drawTargetHalo(Vec3d target, float radius, int segments,
                                int color1, int color2, float anim, boolean canSee) {
        double y = 0.02;
        double edge = radius * 1.02;
        int center = ColorUtil.multAlpha(color2, anim * 0.16f);
        int rim = ColorUtil.multAlpha(color1, 0f);
        double originX = target.x;
        double originY = target.y + y;
        double originZ = target.z;

        for (int i = 0; i < segments; i++) {
            double a0 = i * MathUtils.PI2 / segments;
            double a1 = (i + 1) * MathUtils.PI2 / segments;
            double p0x = target.x + Math.cos(a0) * edge;
            double p0z = target.z - Math.sin(a0) * edge;
            double p1x = target.x + Math.cos(a1) * edge;
            double p1z = target.z - Math.sin(a1) * edge;
            drawGradientQuad(originX, originY, originZ, originX, originY, originZ,
                    p1x, originY, p1z, p0x, originY, p0z, center, center, rim, rim, canSee);
        }

        int ground0 = ColorUtil.multAlpha(color1, anim * 0.55f);
        for (int i = 0; i < segments; i++) {
            double a0 = i * MathUtils.PI2 / segments;
            double a1 = (i + 1) * MathUtils.PI2 / segments;
            drawLine(target.x + Math.cos(a0) * radius, originY, target.z - Math.sin(a0) * radius,
                    target.x + Math.cos(a1) * radius, originY, target.z - Math.sin(a1) * radius,
                    ground0, ground0, 1.4f, canSee);
        }
    }

    private void drawTargetPillars(Vec3d target, float height, float radius, float spin,
                                   int color1, int color2, float anim, boolean canSee) {
        int count = 4;
        float pillarW = 0.035f;
        for (int p = 0; p < count; p++) {
            double angle = spin * 0.55 + p * MathUtils.PI2 / count;
            double cos = Math.cos(angle);
            double sin = -Math.sin(angle);

            double x = cos * radius;
            double z = sin * radius;
            double tx = -sin * radius * pillarW;
            double tz = cos * radius * pillarW;

            double baseY = target.y + 0.03;
            double topY = target.y + height * 0.94;
            double b0x = target.x + x - tx;
            double b0z = target.z + z - tz;
            double b1x = target.x + x + tx;
            double b1z = target.z + z + tz;

            int bottom = ColorUtil.multAlpha(color1, anim * 0.42f);
            int top = ColorUtil.multAlpha(color2, 0f);
            drawGradientQuad(b0x, baseY, b0z, b1x, baseY, b1z, b1x, topY, b1z, b0x, topY, b0z,
                    bottom, bottom, top, top, canSee);
            drawGradientQuad(b0x, topY, b0z, b1x, topY, b1z, b1x, baseY, b1z, b0x, baseY, b0z,
                    top, top, bottom, bottom, canSee);
        }
    }

    public void drawRadiusCircle(Vec3d center, float radius, int color) {
        if (mc.player == null) return;

        double baseY = center.y;
        int fillColor = ColorUtil.multAlpha(color, 0.25f);

        int radiusInt = (int) Math.ceil(radius) + 1;

        for (int dx = -radiusInt; dx <= radiusInt; dx++) {
            for (int dz = -radiusInt; dz <= radiusInt; dz++) {
                boolean hasCornerInside = false;
                boolean hasCornerOutside = false;

                for (double ox = -0.5; ox <= 0.5; ox += 1.0) {
                    for (double oz = -0.5; oz <= 0.5; oz += 1.0) {
                        double cornerDist = Math.sqrt((dx + ox) * (dx + ox) + (dz + oz) * (dz + oz));
                        if (cornerDist <= radius) {
                            hasCornerInside = true;
                        } else {
                            hasCornerOutside = true;
                        }
                    }
                }

                if (hasCornerInside && hasCornerOutside) {
                    double x = center.x + dx;
                    double z = center.z + dz;

                    Box box = new Box(
                            x - 0.5, baseY, z - 0.5,
                            x + 0.5, baseY + 1, z + 0.5
                    );

                    drawBoxWithCross(box, color, fillColor, 2f);
                }
            }
        }
    }

    public void drawBoxWithCross(Box box, int lineColor, int fillColor, float lineWidth) {
        double x1 = box.minX;
        double y1 = box.minY;
        double z1 = box.minZ;
        double x2 = box.maxX;
        double y2 = box.maxY;
        double z2 = box.maxZ;

        fillBoxSides(x1, y1, z1, x2, y2, z2, fillColor, false);
        outlineBoxEdges(x1, y1, z1, x2, y2, z2, lineColor, lineWidth, false);
        crossBoxFaces(x1, y1, z1, x2, y2, z2, lineColor, lineWidth);
    }

    private void fillBoxSides(double x1, double y1, double z1, double x2, double y2, double z2,
                              int fillColor, boolean depth) {
        drawQuad(x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, fillColor, depth);
        drawQuad(x1, y1, z1, x1, y2, z1, x2, y2, z1, x2, y1, z1, fillColor, depth);
        drawQuad(x2, y1, z1, x2, y2, z1, x2, y2, z2, x2, y1, z2, fillColor, depth);
        drawQuad(x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, fillColor, depth);
        drawQuad(x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, fillColor, depth);
        drawQuad(x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1, fillColor, depth);
    }

    private void fillBoxSidesBack(double x1, double y1, double z1, double x2, double y2, double z2,
                                  int fillColor, boolean depth) {
        drawQuad(x1, y1, z2, x2, y1, z2, x2, y1, z1, x1, y1, z1, fillColor, depth);
        drawQuad(x2, y1, z1, x2, y2, z1, x1, y2, z1, x1, y1, z1, fillColor, depth);
        drawQuad(x2, y1, z2, x2, y2, z2, x2, y2, z1, x2, y1, z1, fillColor, depth);
        drawQuad(x1, y2, z2, x2, y2, z2, x2, y1, z2, x1, y1, z2, fillColor, depth);
        drawQuad(x1, y2, z1, x1, y2, z2, x1, y1, z2, x1, y1, z1, fillColor, depth);
        drawQuad(x2, y2, z1, x2, y2, z2, x1, y2, z2, x1, y2, z1, fillColor, depth);
    }

    private void outlineBoxEdges(double x1, double y1, double z1, double x2, double y2, double z2,
                                 int lineColor, float lineWidth, boolean depth) {
        drawLine(x1, y1, z1, x2, y1, z1, lineColor, lineColor, lineWidth, depth);
        drawLine(x2, y1, z1, x2, y1, z2, lineColor, lineColor, lineWidth, depth);
        drawLine(x2, y1, z2, x1, y1, z2, lineColor, lineColor, lineWidth, depth);
        drawLine(x1, y1, z2, x1, y1, z1, lineColor, lineColor, lineWidth, depth);
        drawLine(x1, y1, z2, x1, y2, z2, lineColor, lineColor, lineWidth, depth);
        drawLine(x1, y1, z1, x1, y2, z1, lineColor, lineColor, lineWidth, depth);
        drawLine(x2, y1, z2, x2, y2, z2, lineColor, lineColor, lineWidth, depth);
        drawLine(x2, y1, z1, x2, y2, z1, lineColor, lineColor, lineWidth, depth);
        drawLine(x1, y2, z1, x2, y2, z1, lineColor, lineColor, lineWidth, depth);
        drawLine(x2, y2, z1, x2, y2, z2, lineColor, lineColor, lineWidth, depth);
        drawLine(x2, y2, z2, x1, y2, z2, lineColor, lineColor, lineWidth, depth);
        drawLine(x1, y2, z2, x1, y2, z1, lineColor, lineColor, lineWidth, depth);
    }

    private void crossBoxFaces(double x1, double y1, double z1, double x2, double y2, double z2,
                               int lineColor, float lineWidth) {
        int crossColor = ColorUtil.multAlpha(lineColor, 0.6f);
        float crossWidth = lineWidth * 0.8f;

        drawLine(x1, y1, z1, x2, y1, z2, crossColor, crossColor, crossWidth, false);
        drawLine(x2, y1, z1, x1, y1, z2, crossColor, crossColor, crossWidth, false);
        drawLine(x1, y2, z1, x2, y2, z2, crossColor, crossColor, crossWidth, false);
        drawLine(x2, y2, z1, x1, y2, z2, crossColor, crossColor, crossWidth, false);
        drawLine(x1, y1, z1, x2, y2, z1, crossColor, crossColor, crossWidth, false);
        drawLine(x2, y1, z1, x1, y2, z1, crossColor, crossColor, crossWidth, false);
        drawLine(x1, y1, z2, x2, y2, z2, crossColor, crossColor, crossWidth, false);
        drawLine(x2, y1, z2, x1, y2, z2, crossColor, crossColor, crossWidth, false);
        drawLine(x1, y1, z1, x1, y2, z2, crossColor, crossColor, crossWidth, false);
        drawLine(x1, y1, z2, x1, y2, z1, crossColor, crossColor, crossWidth, false);
        drawLine(x2, y1, z1, x2, y2, z2, crossColor, crossColor, crossWidth, false);
        drawLine(x2, y1, z2, x2, y2, z1, crossColor, crossColor, crossWidth, false);
    }

    public void drawBoxWithCrossFull(Box box, int lineColor, int fillColor, float lineWidth) {
        double x1 = box.minX;
        double y1 = box.minY;
        double z1 = box.minZ;
        double x2 = box.maxX;
        double y2 = box.maxY;
        double z2 = box.maxZ;

        fillBoxSides(x1, y1, z1, x2, y2, z2, fillColor, false);
        fillBoxSidesBack(x1, y1, z1, x2, y2, z2, fillColor, false);
        outlineBoxEdges(x1, y1, z1, x2, y2, z2, lineColor, lineWidth, false);
        crossBoxFaces(x1, y1, z1, x2, y2, z2, lineColor, lineWidth);
    }

    public void drawPlastShape(BlockPos playerPos, Vec3d smooth, int lineColor, int fillColor) {
        if (mc.player == null) return;

        float yaw = MathHelper.wrapDegrees(mc.player.getYaw());

        if (Math.abs(mc.player.getPitch()) > 60) {
            BlockPos blockPos = playerPos.up().offset(mc.player.getFacing(), 3);
            Vec3d pos1 = Vec3d.of(blockPos.east(3).south(3).down()).add(smooth);
            Vec3d pos2 = Vec3d.of(blockPos.west(2).north(2).up()).add(smooth);
            drawBoxWithCrossFull(new Box(pos1, pos2), lineColor, fillColor, 3);
        } else if (yaw <= -157.5F || yaw >= 157.5F) {
            BlockPos blockPos = playerPos.north(3).up();
            Vec3d pos1 = Vec3d.of(blockPos.down(2).east(3)).add(smooth);
            Vec3d pos2 = Vec3d.of(blockPos.up(3).west(2).south(2)).add(smooth);
            drawBoxWithCrossFull(new Box(pos1, pos2), lineColor, fillColor, 3);
        } else if (yaw <= -112.5F) {
            drawSidePlast(playerPos.east(5).south().down(), smooth, lineColor, fillColor, -1, true);
        } else if (yaw <= -67.5F) {
            BlockPos blockPos = playerPos.east(2).up();
            Vec3d pos1 = Vec3d.of(blockPos.down(2).south(3)).add(smooth);
            Vec3d pos2 = Vec3d.of(blockPos.up(3).north(2).east(2)).add(smooth);
            drawBoxWithCrossFull(new Box(pos1, pos2), lineColor, fillColor, 3);
        } else if (yaw <= -22.5F) {
            drawSidePlast(playerPos.east(5).down(), smooth, lineColor, fillColor, 1, false);
        } else if (yaw >= -22.5 && yaw <= 22.5) {
            BlockPos blockPos = playerPos.south(2).up();
            Vec3d pos1 = Vec3d.of(blockPos.down(2).east(3)).add(smooth);
            Vec3d pos2 = Vec3d.of(blockPos.up(3).west(2).south(2)).add(smooth);
            drawBoxWithCrossFull(new Box(pos1, pos2), lineColor, fillColor, 3);
        } else if (yaw <= 67.5F) {
            drawSidePlast(playerPos.west(4).down(), smooth, lineColor, fillColor, 1, true);
        } else if (yaw <= 112.5F) {
            BlockPos blockPos = playerPos.west(3).up();
            Vec3d pos1 = Vec3d.of(blockPos.down(2).south(3)).add(smooth);
            Vec3d pos2 = Vec3d.of(blockPos.up(3).north(2).east(2)).add(smooth);
            drawBoxWithCrossFull(new Box(pos1, pos2), lineColor, fillColor, 3);
        } else if (yaw <= 157.5F) {
            drawSidePlast(playerPos.west(4).south().down(), smooth, lineColor, fillColor, -1, false);
        }
    }

    private void drawSidePlast(BlockPos blockPos, Vec3d smooth, int lineColor, int fillColor, int i, boolean ff) {
        Vec3d vec3d = Vec3d.of(blockPos).add(smooth);
        int crossColor = ColorUtil.multAlpha(lineColor, 0.6f);

        List<Vec3d> horizontalPoints = new ArrayList<>();

        float x = ff ? i : -i;
        Vec3d current = vec3d;

        horizontalPoints.add(current);
        current = current.add(x, 0, 0);
        horizontalPoints.add(current);

        for (int f = 0; f < 4; f++) {
            current = current.add(0, 0, i);
            horizontalPoints.add(current);
            current = current.add(x, 0, 0);
            horizontalPoints.add(current);
        }

        current = current.add(0, 0, i);
        horizontalPoints.add(current);
        current = current.add(x * -2, 0, 0);
        horizontalPoints.add(current);

        for (int f = 0; f < 3; f++) {
            current = current.add(0, 0, i * -1);
            horizontalPoints.add(current);
            current = current.add(x * -1, 0, 0);
            horizontalPoints.add(current);
        }

        current = current.add(0, 0, i * -2);
        horizontalPoints.add(current);

        for (int p = 0; p < horizontalPoints.size() - 1; p++) {
            Vec3d p1 = horizontalPoints.get(p);
            Vec3d p2 = horizontalPoints.get(p + 1);
            drawLine(p1, p2, lineColor, 2f, false);
            drawLine(p1.add(0, 5, 0), p2.add(0, 5, 0), lineColor, 2f, false);
        }

        for (Vec3d point : horizontalPoints) {
            drawLine(point, point.add(0, 5, 0), lineColor, 2f, false);
        }

        for (int p = 0; p < horizontalPoints.size() - 1; p++) {
            Vec3d p1 = horizontalPoints.get(p);
            Vec3d p2 = horizontalPoints.get(p + 1);
            Vec3d p1Top = p1.add(0, 5, 0);
            Vec3d p2Top = p2.add(0, 5, 0);

            drawQuad(p1, p2, p2Top, p1Top, fillColor, false);
            drawQuad(p1Top, p2Top, p2, p1, fillColor, false);

            drawLine(p1, p2Top, crossColor, 1.6f, false);
            drawLine(p2, p1Top, crossColor, 1.6f, false);
        }

        current = vec3d;
        drawQuad(current, current.add(x, 0, 0), current.add(x, 0, i * 2), current.add(0, 0, i * 2), fillColor, false);
        drawQuad(current.add(0, 0, i * 2), current.add(x, 0, i * 2), current.add(x, 0, 0), current, fillColor, false);
        drawLine(current, current.add(x, 0, i * 2), crossColor, 1.6f, false);
        drawLine(current.add(x, 0, 0), current.add(0, 0, i * 2), crossColor, 1.6f, false);

        for (int f = 0; f < 3; f++) {
            current = current.add(x, 0, i);
            drawQuad(current, current.add(x, 0, 0), current.add(x, 0, i * 2), current.add(0, 0, i * 2), fillColor, false);
            drawQuad(current.add(0, 0, i * 2), current.add(x, 0, i * 2), current.add(x, 0, 0), current, fillColor, false);
            drawLine(current, current.add(x, 0, i * 2), crossColor, 1.6f, false);
            drawLine(current.add(x, 0, 0), current.add(0, 0, i * 2), crossColor, 1.6f, false);
        }
        current = current.add(x, 0, i);
        drawQuad(current, current.add(x, 0, 0), current.add(x, 0, i), current.add(0, 0, i), fillColor, false);
        drawQuad(current.add(0, 0, i), current.add(x, 0, i), current.add(x, 0, 0), current, fillColor, false);
        drawLine(current, current.add(x, 0, i), crossColor, 1.6f, false);
        drawLine(current.add(x, 0, 0), current.add(0, 0, i), crossColor, 1.6f, false);

        current = vec3d.add(0, 5, 0);
        drawQuad(current, current.add(0, 0, i * 2), current.add(x, 0, i * 2), current.add(x, 0, 0), fillColor, false);
        drawQuad(current.add(x, 0, 0), current.add(x, 0, i * 2), current.add(0, 0, i * 2), current, fillColor, false);
        drawLine(current, current.add(x, 0, i * 2), crossColor, 1.6f, false);
        drawLine(current.add(x, 0, 0), current.add(0, 0, i * 2), crossColor, 1.6f, false);

        for (int f = 0; f < 3; f++) {
            current = current.add(x, 0, i);
            drawQuad(current, current.add(0, 0, i * 2), current.add(x, 0, i * 2), current.add(x, 0, 0), fillColor, false);
            drawQuad(current.add(x, 0, 0), current.add(x, 0, i * 2), current.add(0, 0, i * 2), current, fillColor, false);
            drawLine(current, current.add(x, 0, i * 2), crossColor, 1.6f, false);
            drawLine(current.add(x, 0, 0), current.add(0, 0, i * 2), crossColor, 1.6f, false);
        }
        current = current.add(x, 0, i);
        drawQuad(current, current.add(0, 0, i), current.add(x, 0, i), current.add(x, 0, 0), fillColor, false);
        drawQuad(current.add(x, 0, 0), current.add(x, 0, i), current.add(0, 0, i), current, fillColor, false);
        drawLine(current, current.add(x, 0, i), crossColor, 1.6f, false);
        drawLine(current.add(x, 0, 0), current.add(0, 0, i), crossColor, 1.6f, false);
    }

    private double lerp(double start, double end, double delta) {
        return start + (end - start) * delta;
    }

    public void drawGradientQuad(Vec3d p1, Vec3d p2, Vec3d p3, Vec3d p4, int c1, int c2, int c3, int c4, boolean depth) {
        drawGradientQuad(p1.x, p1.y, p1.z, p2.x, p2.y, p2.z, p3.x, p3.y, p3.z, p4.x, p4.y, p4.z,
                c1, c2, c3, c4, depth);
    }

    public void drawGradientQuad(double x1, double y1, double z1, double x2, double y2, double z2,
                                 double x3, double y3, double z3, double x4, double y4, double z4,
                                 int c1, int c2, int c3, int c4, boolean depth) {
        GradientQuad quad = nextGradientQuad();
        quad.x1 = x1; quad.y1 = y1; quad.z1 = z1;
        quad.x2 = x2; quad.y2 = y2; quad.z2 = z2;
        quad.x3 = x3; quad.y3 = y3; quad.z3 = z3;
        quad.x4 = x4; quad.y4 = y4; quad.z4 = z4;
        quad.c1 = c1; quad.c2 = c2; quad.c3 = c3; quad.c4 = c4;
        quad.depth = depth;
    }

    public void drawLineGradient(Vec3d start, Vec3d end, int colorStart, int colorEnd, float width, boolean depth) {
        drawLine(start.x, start.y, start.z, end.x, end.y, end.z, colorStart, colorEnd, width, depth);
    }

    private final Vector3f NORMAL_BUF = new Vector3f();
    private final Vector3f DEFAULT_NORMAL = new Vector3f(0, 1, 0);

    private void loadNormal(double dx, double dy, double dz) {
        NORMAL_BUF.set((float) dx, (float) dy, (float) dz);
        float length = MathHelper.sqrt(NORMAL_BUF.lengthSquared());
        if (length < 0.0001f) {
            NORMAL_BUF.set(DEFAULT_NORMAL);
        } else {
            NORMAL_BUF.div(length);
        }
    }

    public Vector3f getNormal(Vector3f start, Vector3f end) {
        NORMAL_BUF.set(start).sub(end);
        float sqrt = MathHelper.sqrt(NORMAL_BUF.lengthSquared());
        if (sqrt < 0.0001f) return DEFAULT_NORMAL;
        return NORMAL_BUF.div(sqrt);
    }

    private Line nextLine() {
        if (lineCount >= MAX_BATCH_ENTRIES) lineCount = 0;
        if (lineCount == LINE_POOL.size()) {
            LINE_POOL.add(new Line());
        }
        return LINE_POOL.get(lineCount++);
    }

    private Quad nextQuad() {
        if (quadCount >= MAX_BATCH_ENTRIES) quadCount = 0;
        if (quadCount == QUAD_POOL.size()) {
            QUAD_POOL.add(new Quad());
        }
        return QUAD_POOL.get(quadCount++);
    }

    private GradientQuad nextGradientQuad() {
        if (gradientCount >= MAX_BATCH_ENTRIES) gradientCount = 0;
        if (gradientCount == GRADIENT_POOL.size()) {
            GRADIENT_POOL.add(new GradientQuad());
        }
        return GRADIENT_POOL.get(gradientCount++);
    }

    public void drawShape(BlockPos blockPos, VoxelShape voxelShape, int color, float width) {
        drawShape(blockPos, voxelShape, color, width, true, false);
    }

    public void drawShape(BlockPos blockPos, VoxelShape voxelShape, int color, float width, boolean fill, boolean depth) {
        List<Box> boxes = SHAPE_BOXES.computeIfAbsent(voxelShape, VoxelShape::getBoundingBoxes);
        for (int i = 0; i < boxes.size(); i++) {
            drawBox(boxes.get(i).offset(blockPos), color, width, true, fill, depth);
        }
    }

    public void drawShapeAlternative(BlockPos blockPos, VoxelShape voxelShape, int color, float width, boolean fill, boolean depth) {
        double ox = blockPos.getX();
        double oy = blockPos.getY();
        double oz = blockPos.getZ();
        Pair<List<Box>, double[]> pair = SHAPE_OUTLINES.computeIfAbsent(voxelShape, shape -> {
            List<Double> coords = new ArrayList<>();
            shape.forEachEdge((minX, minY, minZ, maxX, maxY, maxZ) -> {
                coords.add(minX);
                coords.add(minY);
                coords.add(minZ);
                coords.add(maxX);
                coords.add(maxY);
                coords.add(maxZ);
            });
            double[] packed = new double[coords.size()];
            for (int i = 0; i < packed.length; i++) {
                packed[i] = coords.get(i);
            }
            return new Pair<>(shape.getBoundingBoxes(), packed);
        });

        if (fill) {
            List<Box> boxes = pair.getLeft();
            for (int i = 0; i < boxes.size(); i++) {
                drawBox(boxes.get(i).offset(ox, oy, oz), color, width, false, true, depth);
            }
        }

        double[] edges = pair.getRight();
        for (int i = 0; i + 5 < edges.length; i += 6) {
            drawLine(edges[i] + ox, edges[i + 1] + oy, edges[i + 2] + oz,
                    edges[i + 3] + ox, edges[i + 4] + oy, edges[i + 5] + oz,
                    color, color, width, depth);
        }
    }

    public void drawShapeFilled(BlockPos blockPos, VoxelShape voxelShape, int fillColor, int outlineColor, float width, boolean depth) {
        double ox = blockPos.getX();
        double oy = blockPos.getY();
        double oz = blockPos.getZ();
        Pair<List<Box>, double[]> pair = SHAPE_OUTLINES.computeIfAbsent(voxelShape, shape -> {
            List<Double> coords = new ArrayList<>();
            shape.forEachEdge((minX, minY, minZ, maxX, maxY, maxZ) -> {
                coords.add(minX);
                coords.add(minY);
                coords.add(minZ);
                coords.add(maxX);
                coords.add(maxY);
                coords.add(maxZ);
            });
            double[] packed = new double[coords.size()];
            for (int i = 0; i < packed.length; i++) {
                packed[i] = coords.get(i);
            }
            return new Pair<>(shape.getBoundingBoxes(), packed);
        });

        List<Box> boxes = pair.getLeft();
        for (int i = 0; i < boxes.size(); i++) {
            Box b = boxes.get(i);
            fillBoxSides(b.minX + ox, b.minY + oy, b.minZ + oz, b.maxX + ox, b.maxY + oy, b.maxZ + oz, fillColor, depth);
        }

        double[] edges = pair.getRight();
        for (int i = 0; i + 5 < edges.length; i += 6) {
            drawLine(edges[i] + ox, edges[i + 1] + oy, edges[i + 2] + oz,
                    edges[i + 3] + ox, edges[i + 4] + oy, edges[i + 5] + oz,
                    outlineColor, outlineColor, width, depth);
        }
    }

    public void drawBox(Box box, int color, float width) {
        drawBox(box, color, width, true, true, false);
    }

    public void drawBox(Box box, int color, float width, boolean line, boolean fill, boolean depth) {
        drawBox(null, box, color, width, line, fill, depth);
    }

    public void drawBox(MatrixStack.Entry entry, Box box, int color, float width, boolean line, boolean fill, boolean depth) {
        double x1 = box.minX;
        double y1 = box.minY;
        double z1 = box.minZ;
        double x2 = box.maxX;
        double y2 = box.maxY;
        double z2 = box.maxZ;

        if (fill) {
            fillBoxSides(x1, y1, z1, x2, y2, z2, ColorUtil.multAlpha(color, 0.3f), depth);
        }

        if (line) {
            outlineBoxEdges(x1, y1, z1, x2, y2, z2, color, width, depth);
        }
    }

    public void drawLine(MatrixStack.Entry entry, double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int color, float width, boolean depth) {
        drawLine(minX, minY, minZ, maxX, maxY, maxZ, color, color, width, depth);
    }

    public void drawLine(Vec3d start, Vec3d end, int color, float width, boolean depth) {
        drawLine(start.x, start.y, start.z, end.x, end.y, end.z, color, color, width, depth);
    }

    public void drawLine(MatrixStack.Entry entry, Vec3d start, Vec3d end, int colorStart, int colorEnd, float width, boolean depth) {
        drawLine(start.x, start.y, start.z, end.x, end.y, end.z, colorStart, colorEnd, width, depth);
    }

    public void drawLine(double x1, double y1, double z1, double x2, double y2, double z2,
                         int colorStart, int colorEnd, float width, boolean depth) {
        Line line = nextLine();
        line.x1 = x1; line.y1 = y1; line.z1 = z1;
        line.x2 = x2; line.y2 = y2; line.z2 = z2;
        line.colorStart = colorStart;
        line.colorEnd = colorEnd;
        line.width = width;
        line.depth = depth;
    }

    public void drawQuad(Vec3d x, Vec3d y, Vec3d w, Vec3d z, int color, boolean depth) {
        drawQuad(x.x, x.y, x.z, y.x, y.y, y.z, w.x, w.y, w.z, z.x, z.y, z.z, color, depth);
    }

    public void drawQuad(MatrixStack.Entry entry, Vec3d x, Vec3d y, Vec3d w, Vec3d z, int color, boolean depth) {
        drawQuad(x.x, x.y, x.z, y.x, y.y, y.z, w.x, w.y, w.z, z.x, z.y, z.z, color, depth);
    }

    public void drawQuad(double x1, double y1, double z1, double x2, double y2, double z2,
                         double x3, double y3, double z3, double x4, double y4, double z4,
                         int color, boolean depth) {
        Quad quad = nextQuad();
        quad.x1 = x1; quad.y1 = y1; quad.z1 = z1;
        quad.x2 = x2; quad.y2 = y2; quad.z2 = z2;
        quad.x3 = x3; quad.y3 = y3; quad.z3 = z3;
        quad.x4 = x4; quad.y4 = y4; quad.z4 = z4;
        quad.color = color;
        quad.depth = depth;
    }

    public void drawCircle(double x, double y, double z, double radius, int segments, int color) {
        drawCircle(x, y, z, radius, segments, color, false);
    }

    public void drawCircle(double x, double y, double z, double radius, int segments, int color, boolean depth) {
        double step = (2.0 * Math.PI) / segments;
        double prevX = x + radius;
        double prevZ = z;
        for (int i = 1; i <= segments; i++) {
            double angle = i * step;
            double currX = x + Math.cos(angle) * radius;
            double currZ = z + Math.sin(angle) * radius;

            drawLine(prevX, y, prevZ, currX, y, currZ, color, color, 1.5f, depth);
            prevX = currX;
            prevZ = currZ;
        }
    }

    public void drawLine(double x1, double y1, double z1, double x2, double y2, double z2, float thickness, int color) {
        drawLine(x1, y1, z1, x2, y2, z2, color, color, thickness, false);
    }

    public void drawBox(double x, double y, double z, double w, double h, double d, int color, float width, boolean line, boolean fill) {
        drawBox(new Box(x, y, z, x + w, y + h, z + d), color, width, line, fill, false);
    }

    public void drawEntityESP(net.minecraft.entity.Entity entity, int color, float width, boolean line, boolean fill) {
        if (entity == null) return;
        Box box = entity.getBoundingBox();
        drawBox(box, color, width, line, fill, false);
    }

    public void drawText(String text, double x, double y, double z, double size, int color) {
        if (mc.player == null || mc.world == null) return;
        Vec3d worldPos = new Vec3d(x, y, z);
        if (!axelotol.util.math.Projection.isInFrontOfCamera(worldPos)) return;

        Vec3d screenPos = axelotol.util.math.Projection.worldSpaceToScreenSpace(worldPos);
        if (screenPos.equals(Vec3d.ZERO)) return;

        float scaleSize = (float) (size * 6.0);
        float width = axelotol.util.render.font.Fonts.REGULAR.getWidth(text, scaleSize);

        axelotol.util.render.font.Fonts.REGULAR.draw(
            text,
            (float) (screenPos.x - width / 2.0),
            (float) screenPos.y,
            scaleSize,
            color
        );
    }

    public void resetCircleSmoothing() {
        smoothY = 0;
    }

    public static final class Line {
        private double x1, y1, z1, x2, y2, z2;
        private int colorStart, colorEnd;
        private float width;
        private boolean depth;
    }

    public static final class Quad {
        private double x1, y1, z1, x2, y2, z2, x3, y3, z3, x4, y4, z4;
        private int color;
        private boolean depth;
    }

    public static final class GradientQuad {
        private double x1, y1, z1, x2, y2, z2, x3, y3, z3, x4, y4, z4;
        private int c1, c2, c3, c4;
        private boolean depth;
    }
}
