package axelotol.util.render;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import axelotol.util.render.clientpipeline.ClientPipelines;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

public final class GlowSprites {

    public static final Identifier GLOW = Identifier.of("axelotol", "images/particle/glow.png");

    private GlowSprites() {
    }

    public static VertexConsumer consumer(VertexConsumerProvider provider) {
        return consumer(provider, GLOW);
    }

    public static VertexConsumer consumer(VertexConsumerProvider provider, Identifier texture) {
        return provider.getBuffer(ClientPipelines.GHOSTS_ESP.apply(texture));
    }

    private static final Matrix4f SCRATCH = new Matrix4f();
    private static final float DEG = (float) (Math.PI / 180.0);

    public static void billboard(Matrix4f base, VertexConsumer consumer, Vec3d cam, Quaternionf camRot,
                                 double x, double y, double z, float size, int color) {
        if ((color >>> 24) <= 2 || size <= 0.001f) return;
        SCRATCH.set(base)
                .translate((float) (x - cam.x), (float) (y - cam.y), (float) (z - cam.z))
                .rotate(camRot);
        quad(SCRATCH, consumer, size, color);
    }

    public static void ground(Matrix4f base, VertexConsumer consumer, Vec3d cam,
                              double x, double y, double z, float size, int color) {
        if ((color >>> 24) <= 2 || size <= 0.001f) return;
        SCRATCH.set(base)
                .translate((float) (x - cam.x), (float) (y - cam.y), (float) (z - cam.z))
                .rotateX(90f * DEG);
        quad(SCRATCH, consumer, size, color);
    }

    public static void aligned(Matrix4f base, VertexConsumer consumer, Vec3d cam,
                               Vec3d pos, Vec3d normal, float size, int color) {
        if ((color >>> 24) <= 2 || size <= 0.001f) return;
        SCRATCH.set(base).translate((float) (pos.x - cam.x), (float) (pos.y - cam.y), (float) (pos.z - cam.z));
        if (Math.abs(normal.y) > 0.7) {
            SCRATCH.rotateX(90f * DEG);
        } else if (Math.abs(normal.x) > 0.7) {
            SCRATCH.rotateY(90f * DEG);
        }
        quad(SCRATCH, consumer, size, color);
    }

    private static void quad(Matrix4f matrix, VertexConsumer consumer, float size, int color) {
        consumer.vertex(matrix, -size, -size, 0f).texture(0f, 0f).color(color);
        consumer.vertex(matrix, -size, size, 0f).texture(0f, 1f).color(color);
        consumer.vertex(matrix, size, size, 0f).texture(1f, 1f).color(color);
        consumer.vertex(matrix, size, -size, 0f).texture(1f, 0f).color(color);
    }
}
