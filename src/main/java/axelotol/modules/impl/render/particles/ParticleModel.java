package axelotol.modules.impl.render.particles;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.Identifier;
import axelotol.util.render.ParticleVertices;
import org.joml.Matrix4f;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.HashMap;
import java.util.concurrent.ConcurrentHashMap;

public final class ParticleModel {

    private static final Map<String, ParticleModel> REGISTRY = new ConcurrentHashMap<>();
    public static final ParticleModel HEART = loadModel("/assets/axelotol/models/particle/heart_v2.bbmodel", "textures/world/heart_3d.png", "heart_3d");
    public static final ParticleModel STAR = loadModel("/assets/axelotol/models/particle/star_3d.bbmodel", "textures/world/star_3d.png", "star_3d");

    private final float[] quads;
    private final int[] copies;
    private final Identifier texture;

    public ParticleModel(float[] quads, Identifier texture) {
        if (quads.length % 20 != 0) throw new IllegalArgumentException("Incomplete particle quad");
        this.quads = quads.clone();
        this.copies = new int[quads.length / 5];
        Map<Position, Integer> positions = new HashMap<>();
        for (int i = 0; i < copies.length; i++) {
            int offset = i * 5;
            Position key = new Position(Float.floatToRawIntBits(this.quads[offset]), Float.floatToRawIntBits(this.quads[offset + 1]), Float.floatToRawIntBits(this.quads[offset + 2]));
            Integer first = positions.putIfAbsent(key, i);
            if (first != null) copies[i] = i - first;
        }
        this.texture = texture;
    }

    public Identifier getTexture() {
        return texture;
    }

    public static ParticleModel get(String name) {
        return REGISTRY.get(name);
    }

    public static void register(String name, ParticleModel model) {
        REGISTRY.put(name, model);
    }

    public void render(VertexConsumer buffer, Matrix4f matrix, int color, int alpha) {
        if (buffer instanceof ParticleVertices bulk && bulk.axelotol$particles(quads, copies, matrix, color & 0xFFFFFF | alpha << 24)) return;
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        for (int i = 0; i < quads.length; i += 20) {
            buffer.vertex(matrix, quads[i], quads[i + 1], quads[i + 2]).texture(quads[i + 3], quads[i + 4]).color(r, g, b, alpha);
            buffer.vertex(matrix, quads[i + 5], quads[i + 6], quads[i + 7]).texture(quads[i + 8], quads[i + 9]).color(r, g, b, alpha);
            buffer.vertex(matrix, quads[i + 10], quads[i + 11], quads[i + 12]).texture(quads[i + 13], quads[i + 14]).color(r, g, b, alpha);
            buffer.vertex(matrix, quads[i + 15], quads[i + 16], quads[i + 17]).texture(quads[i + 18], quads[i + 19]).color(r, g, b, alpha);
        }
    }

    private record Position(int x, int y, int z) {}

    public static ParticleModel load(InputStream in, Identifier texture) {
        JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        int resW = 16, resH = 16;
        if (root.has("resolution")) {
            JsonObject res = root.getAsJsonObject("resolution");
            if (res.has("width")) resW = res.get("width").getAsInt();
            if (res.has("height")) resH = res.get("height").getAsInt();
        }

        JsonArray elements = root.getAsJsonArray("elements");
        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;

        for (JsonElement el : elements) {
            JsonObject elem = el.getAsJsonObject();
            JsonArray from = elem.getAsJsonArray("from");
            JsonArray to = elem.getAsJsonArray("to");
            minX = Math.min(minX, Math.min(from.get(0).getAsFloat(), to.get(0).getAsFloat()));
            maxX = Math.max(maxX, Math.max(from.get(0).getAsFloat(), to.get(0).getAsFloat()));
            minY = Math.min(minY, Math.min(from.get(1).getAsFloat(), to.get(1).getAsFloat()));
            maxY = Math.max(maxY, Math.max(from.get(1).getAsFloat(), to.get(1).getAsFloat()));
            minZ = Math.min(minZ, Math.min(from.get(2).getAsFloat(), to.get(2).getAsFloat()));
            maxZ = Math.max(maxZ, Math.max(from.get(2).getAsFloat(), to.get(2).getAsFloat()));
        }

        float cx = (minX + maxX) * 0.5f;
        float cy = (minY + maxY) * 0.5f;
        float cz = (minZ + maxZ) * 0.5f;
        float extent = Math.max(maxX - minX, Math.max(maxY - minY, maxZ - minZ));
        if (extent <= 0.0001f) extent = 1.0f;

        FloatArrayList list = new FloatArrayList(elements.size() * 120);
        for (JsonElement el : elements) {
            JsonObject elem = el.getAsJsonObject();
            JsonArray from = elem.getAsJsonArray("from");
            JsonArray to = elem.getAsJsonArray("to");
            float x1 = (Math.min(from.get(0).getAsFloat(), to.get(0).getAsFloat()) - cx) / extent;
            float x2 = (Math.max(from.get(0).getAsFloat(), to.get(0).getAsFloat()) - cx) / extent;
            float y1 = (Math.min(from.get(1).getAsFloat(), to.get(1).getAsFloat()) - cy) / extent;
            float y2 = (Math.max(from.get(1).getAsFloat(), to.get(1).getAsFloat()) - cy) / extent;
            float z1 = (Math.min(from.get(2).getAsFloat(), to.get(2).getAsFloat()) - cz) / extent;
            float z2 = (Math.max(from.get(2).getAsFloat(), to.get(2).getAsFloat()) - cz) / extent;

            if (!elem.has("faces")) continue;
            JsonObject faces = elem.getAsJsonObject("faces");
            for (Map.Entry<String, JsonElement> entry : faces.entrySet()) {
                String side = entry.getKey();
                JsonObject face = entry.getValue().getAsJsonObject();
                if (!face.has("uv")) continue;
                JsonArray uv = face.getAsJsonArray("uv");
                float u1 = uv.get(0).getAsFloat() / resW;
                float v1 = uv.get(1).getAsFloat() / resH;
                float u2 = uv.get(2).getAsFloat() / resW;
                float v2 = uv.get(3).getAsFloat() / resH;

                switch (side) {
                    case "north" -> addQuad(list, x2, y2, z1, u1, v1, x2, y1, z1, u1, v2, x1, y1, z1, u2, v2, x1, y2, z1, u2, v1);
                    case "south" -> addQuad(list, x1, y2, z2, u1, v1, x1, y1, z2, u1, v2, x2, y1, z2, u2, v2, x2, y2, z2, u2, v1);
                    case "west" -> addQuad(list, x1, y2, z1, u1, v1, x1, y1, z1, u1, v2, x1, y1, z2, u2, v2, x1, y2, z2, u2, v1);
                    case "east" -> addQuad(list, x2, y2, z2, u1, v1, x2, y1, z2, u1, v2, x2, y1, z1, u2, v2, x2, y2, z1, u2, v1);
                    case "up" -> addQuad(list, x1, y2, z1, u1, v1, x1, y2, z2, u1, v2, x2, y2, z2, u2, v2, x2, y2, z1, u2, v1);
                    case "down" -> addQuad(list, x1, y1, z2, u1, v1, x1, y1, z1, u1, v2, x2, y1, z1, u2, v2, x2, y1, z2, u2, v1);
                }
            }
        }

        return new ParticleModel(list.toFloatArray(), texture);
    }

    private static void addQuad(FloatArrayList list,
                                float x1, float y1, float z1, float u1, float v1,
                                float x2, float y2, float z2, float u2, float v2,
                                float x3, float y3, float z3, float u3, float v3,
                                float x4, float y4, float z4, float u4, float v4) {
        list.add(x1); list.add(y1); list.add(z1); list.add(u1); list.add(v1);
        list.add(x2); list.add(y2); list.add(z2); list.add(u2); list.add(v2);
        list.add(x3); list.add(y3); list.add(z3); list.add(u3); list.add(v3);
        list.add(x4); list.add(y4); list.add(z4); list.add(u4); list.add(v4);
    }

    private static ParticleModel loadModel(String modelPath, String texturePath, String name) {
        Identifier texture = Identifier.of("axelotol", texturePath);
        try (InputStream is = ParticleModel.class.getResourceAsStream(modelPath)) {
            if (is != null) {
                ParticleModel model = load(is, texture);
                register(name, model);
                return model;
            }
        } catch (Exception ignored) {
        }
        return new ParticleModel(new float[0], texture);
    }
}
