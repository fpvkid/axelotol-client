package axelotol.modules.impl.render.chinahat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.RotationAxis;
import axelotol.modules.impl.render.ChinaHat;
import axelotol.util.ColorUtil;
import axelotol.util.render.PreviewHook;
import axelotol.util.render.clientpipeline.ClientPipelines;
import axelotol.util.repository.friend.FriendUtils;
import org.joml.Matrix4f;

public class ChinaHatFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    private static final float[][] FACETS = ring(12);
    private static final float[][] CONE = ring(32);

    public ChinaHatFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack stack, OrderedRenderCommandQueue queue, int light,
                       PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        ChinaHat hat = ChinaHat.getInstance();
        if (hat == null || state.spectator) return;
        if (PreviewHook.staged(state)) {
            if (!PreviewHook.active("ChinaHat")) return;
        } else if (!hat.isState() || !shouldRender(state, MinecraftClient.getInstance(), hat)) return;
        float[][] ring = hat.shape.isSelected("Гранёный") ? FACETS : CONE;
        float radius = hat.radius.getValue();
        float height = hat.height.getValue();
        int color = ColorUtil.applyAlpha(hat.color.getColor(), hat.opacity.getValue());
        boolean rim = hat.rim.isValue();
        boolean ribs = hat.ribs.isValue();
        float lift = (state.equippedHeadStack.isEmpty() ? 0.44f : 0.5f) + hat.lift.getValue();
        stack.push();
        getContextModel().getRootPart().applyTransform(stack);
        getContextModel().head.applyTransform(stack);
        stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180f));
        stack.translate(0f, lift, 0f);
        queue.submitCustom(stack, ClientPipelines.CHINA_HAT,
                (entry, vertices) -> draw(vertices, entry.getPositionMatrix(), ring, radius, height, color, rim, ribs));
        stack.pop();
    }

    private boolean shouldRender(PlayerEntityRenderState state, MinecraftClient mc, ChinaHat hat) {
        if (mc.world == null || mc.player == null) return false;
        if (!(mc.world.getEntityById(state.id) instanceof PlayerEntity player)) return false;
        if (player == mc.player) {
            return hat.targets.isSelected("Себя") && !mc.options.getPerspective().isFirstPerson();
        }
        if (state.invisible) return false;
        return hat.targets.isSelected(FriendUtils.isFriend(player) ? "Друзей" : "Других");
    }

    private static float[][] ring(int sides) {
        float[][] points = new float[sides + 1][2];
        for (int i = 0; i < sides; i++) {
            double angle = Math.PI * 2 * i / sides + Math.PI / sides;
            points[i][0] = (float) Math.cos(angle);
            points[i][1] = (float) Math.sin(angle);
        }
        points[sides] = points[0];
        return points;
    }

    private static void draw(VertexConsumer out, Matrix4f matrix, float[][] ring, float radius, float height,
                             int color, boolean rim, boolean ribs) {
        int alpha = ColorUtil.alpha(color);
        int edge = ColorUtil.interpolateColor(color, ColorUtil.replAlpha(0xFFFFFFFF, alpha), 0.25f);
        int underside = ColorUtil.interpolateColor(color, ColorUtil.replAlpha(0xFF080B11, alpha), 0.72f);
        float inner = rim ? 0.968f : 1f;
        for (int i = 0; i < ring.length - 1; i++) {
            float x1 = ring[i][0] * radius, z1 = ring[i][1] * radius;
            float x2 = ring[i + 1][0] * radius, z2 = ring[i + 1][1] * radius;
            float shade = 0.26f + (ring[i][0] + ring[i][1]) * 0.08f + (i % 2) * 0.08f;
            int panel = ColorUtil.interpolateColor(color, ColorUtil.replAlpha(0xFF080B11, alpha), shade);
            face(out, matrix, height, x1 * inner, height * (1f - inner), z1 * inner,
                    x2 * inner, height * (1f - inner), z2 * inner, panel);
            face(out, matrix, height - 0.012f, x2, -0.012f, z2, x1, -0.012f, z1, underside);
            if (rim) {
                band(out, matrix, x1, z1, x2, z2, inner, height * (1f - inner), 1f, 0f, edge);
                band(out, matrix, x1, z1, x2, z2, 1f, 0f, 1f, -0.012f, panel);
            }
            if (ribs && (ring == FACETS || i % 4 == 0)) {
                float sx = (x1 + (x2 - x1) * 0.018f) * inner;
                float sz = (z1 + (z2 - z1) * 0.018f) * inner;
                float y = height * (1f - inner) + 0.0015f;
                face(out, matrix, height + 0.0015f, x1 * inner, y, z1 * inner, sx, y, sz,
                        ColorUtil.interpolateColor(panel, edge, 0.38f));
            }
        }
    }

    private static void face(VertexConsumer out, Matrix4f matrix, float tip, float x1, float y1, float z1,
                             float x2, float y2, float z2, int color) {
        out.vertex(matrix, 0f, tip, 0f).color(color);
        out.vertex(matrix, x1, y1, z1).color(color);
        out.vertex(matrix, x2, y2, z2).color(color);
        out.vertex(matrix, 0f, tip, 0f).color(color);
    }

    private static void band(VertexConsumer out, Matrix4f matrix, float x1, float z1, float x2, float z2,
                             float r1, float y1, float r2, float y2, int color) {
        out.vertex(matrix, x1 * r1, y1, z1 * r1).color(color);
        out.vertex(matrix, x1 * r2, y2, z1 * r2).color(color);
        out.vertex(matrix, x2 * r2, y2, z2 * r2).color(color);
        out.vertex(matrix, x2 * r1, y1, z2 * r1).color(color);
    }
}
