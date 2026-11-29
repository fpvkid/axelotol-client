package axelotol.modules.impl.render.worldparticles;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import axelotol.util.render.clientpipeline.ClientPipelines;

import java.util.HashMap;
import java.util.Map;
import java.util.SequencedMap;

public final class ParticleRenderer {
    public static final axelotol.util.render.Billboard BILLBOARD = new axelotol.util.render.Billboard();

    private static final Identifier GLOW_TEXTURE = Identifier.of("axelotol", "textures/world/dashbloom.png");
    private static final Identifier GLOW_SAMPLE_TEXTURE = Identifier.of("axelotol", "textures/world/dashbloomsample.png");

    private static final SequencedMap<RenderLayer, BufferAllocator> POOLS = new Object2ObjectLinkedOpenHashMap<>();
    private static final VertexConsumerProvider.Immediate BATCH =
            VertexConsumerProvider.immediate(POOLS, new BufferAllocator(1536));
    private static final Map<Identifier, RenderLayer> TEXTURED = new HashMap<>();
    private static final Map<Identifier, RenderLayer> MODEL_TEXTURED = new HashMap<>();

    private static final RenderLayer QUADS = pool(ClientPipelines.WORLD_PARTICLES_QUADS);
    private static final RenderLayer LINES = pool(ClientPipelines.WORLD_PARTICLES_LINES);
    private static final RenderLayer GLOW = textured(GLOW_TEXTURE);
    private static final RenderLayer GLOW_SAMPLE = textured(GLOW_SAMPLE_TEXTURE);

    private ParticleRenderer() {}

    private static RenderLayer pool(RenderLayer layer) {
        POOLS.computeIfAbsent(layer, key -> new BufferAllocator(key.getExpectedBufferSize()));
        return layer;
    }

    public static void flush() {
        BATCH.draw();
    }

    public static VertexConsumer quads() {
        return BATCH.getBuffer(QUADS);
    }

    public static VertexConsumer lines() {
        return BATCH.getBuffer(LINES);
    }

    public static VertexConsumer glow() {
        return BATCH.getBuffer(GLOW);
    }

    public static VertexConsumer glowSample() {
        return BATCH.getBuffer(GLOW_SAMPLE);
    }

    public static VertexConsumer buffer(RenderLayer layer) {
        return BATCH.getBuffer(layer);
    }

    public static RenderLayer textured(Identifier texture) {
        RenderLayer cached = TEXTURED.get(texture);
        if (cached != null) return cached;
        RenderLayer built = pool(ClientPipelines.WORLD_PARTICLES_GLOW.apply(texture));
        TEXTURED.put(texture, built);
        return built;
    }

    public static RenderLayer model(Identifier texture) {
        RenderLayer cached = MODEL_TEXTURED.get(texture);
        if (cached != null) return cached;
        RenderLayer built = pool(ClientPipelines.WORLD_PARTICLES_MODEL.apply(texture));
        MODEL_TEXTURED.put(texture, built);
        return built;
    }

    public static void drawCube(VertexConsumer b, Matrix4f m, int color, float s) {
        float h = s / 2.0F;
        int r = color >> 16 & 0xFF;
        int g = color >> 8 & 0xFF;
        int bl = color & 0xFF;
        int a = color >> 24 & 0xFF;

        b.vertex(m, -h, h, -h).color(r, g, bl, a);
        b.vertex(m, -h, h, h).color(r, g, bl, a);
        b.vertex(m, h, h, h).color(r, g, bl, a);
        b.vertex(m, h, h, -h).color(r, g, bl, a);

        b.vertex(m, -h, -h, -h).color(r, g, bl, a);
        b.vertex(m, h, -h, -h).color(r, g, bl, a);
        b.vertex(m, h, -h, h).color(r, g, bl, a);
        b.vertex(m, -h, -h, h).color(r, g, bl, a);

        b.vertex(m, -h, h, h).color(r, g, bl, a);
        b.vertex(m, -h, -h, h).color(r, g, bl, a);
        b.vertex(m, h, -h, h).color(r, g, bl, a);
        b.vertex(m, h, h, h).color(r, g, bl, a);

        b.vertex(m, -h, h, -h).color(r, g, bl, a);
        b.vertex(m, h, h, -h).color(r, g, bl, a);
        b.vertex(m, h, -h, -h).color(r, g, bl, a);
        b.vertex(m, -h, -h, -h).color(r, g, bl, a);

        b.vertex(m, -h, h, -h).color(r, g, bl, a);
        b.vertex(m, -h, -h, -h).color(r, g, bl, a);
        b.vertex(m, -h, -h, h).color(r, g, bl, a);
        b.vertex(m, -h, h, h).color(r, g, bl, a);

        b.vertex(m, h, h, -h).color(r, g, bl, a);
        b.vertex(m, h, h, h).color(r, g, bl, a);
        b.vertex(m, h, -h, h).color(r, g, bl, a);
        b.vertex(m, h, -h, -h).color(r, g, bl, a);
    }

    public static void drawLines(VertexConsumer b, Matrix4f m, int c, float s) {
        float h = s / 2.0F;
        int r = c >> 16 & 0xFF;
        int g = c >> 8 & 0xFF;
        int bl = c & 0xFF;
        int a = c >> 24 & 0xFF;

        line(b, m, -h, -h, -h, h, -h, -h, r, g, bl, a);
        line(b, m, h, -h, -h, h, -h, h, r, g, bl, a);
        line(b, m, h, -h, h, -h, -h, h, r, g, bl, a);
        line(b, m, -h, -h, h, -h, -h, -h, r, g, bl, a);
        line(b, m, -h, h, -h, h, h, -h, r, g, bl, a);
        line(b, m, h, h, -h, h, h, h, r, g, bl, a);
        line(b, m, h, h, h, -h, h, h, r, g, bl, a);
        line(b, m, -h, h, h, -h, h, -h, r, g, bl, a);
        line(b, m, -h, -h, -h, -h, h, -h, r, g, bl, a);
        line(b, m, h, -h, -h, h, h, -h, r, g, bl, a);
        line(b, m, h, -h, h, h, h, h, r, g, bl, a);
        line(b, m, -h, -h, h, -h, h, h, r, g, bl, a);
    }

    private static void line(VertexConsumer b, Matrix4f m, float x1, float y1, float z1, float x2, float y2, float z2, int r, int g, int bl, int a) {
        b.vertex(m, x1, y1, z1).color(r, g, bl, a);
        b.vertex(m, x2, y2, z2).color(r, g, bl, a);
    }

    public static void drawGlow(VertexConsumer buffer, Matrix4f matrix, int color, int alpha, float size) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        float half = size / 2.0f;
        buffer.vertex(matrix, -half, -half, 0).texture(0, 0).color(r, g, b, alpha);
        buffer.vertex(matrix, -half, half, 0).texture(0, 1).color(r, g, b, alpha);
        buffer.vertex(matrix, half, half, 0).texture(1, 1).color(r, g, b, alpha);
        buffer.vertex(matrix, half, -half, 0).texture(1, 0).color(r, g, b, alpha);
    }
}
