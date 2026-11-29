package axelotol.modules.impl.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import axelotol.util.render.Render2D;
import axelotol.util.ui.UiTheme;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class AccessoryModel {

    public static final AccessoryModel GLASSES = load("/assets/axelotol/models/cosmetics/glasses.bbmodel",
            Identifier.of("axelotol", "textures/cosmetics/glasses.png"));
    public static final AccessoryModel CLOWN_MASK = load("/assets/axelotol/models/cosmetics/clown_mask.bbmodel",
            Identifier.of("axelotol", "textures/cosmetics/clown_mask.png"));
    public static final AccessoryModel HACKER_MASK = load("/assets/axelotol/models/cosmetics/hacker_mask.bbmodel",
            Identifier.of("axelotol", "textures/cosmetics/hacker_mask.png"));

    private final float[] quads;
    private final Identifier texture;

    public AccessoryModel(float[] quads, Identifier texture) {
        this.quads = quads;
        this.texture = texture;
    }

    public Identifier getTexture() {
        return texture;
    }

    public void render(MatrixStack.Entry entry, VertexConsumer consumer, int light) {
        for (int i = 0; i < quads.length; i += 32) {
            for (int v = 0; v < 4; v++) {
                int off = i + v * 8;
                consumer.vertex(entry, quads[off], quads[off + 1], quads[off + 2])
                        .color(255, 255, 255, 255)
                        .texture(quads[off + 3], quads[off + 4])
                        .overlay(OverlayTexture.DEFAULT_UV)
                        .light(light)
                        .normal(entry, quads[off + 5], quads[off + 6], quads[off + 7]);
            }
        }
    }

    public void drawFront(float x, float y, float w, float h, int frame, int glint) {
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (int i = 0; i < quads.length; i += 32) {
            if (quads[i + 7] != -1f) continue;
            for (int v = 0; v < 4; v++) {
                float vx = quads[i + v * 8], vy = quads[i + v * 8 + 1];
                minX = Math.min(minX, vx);
                maxX = Math.max(maxX, vx);
                minY = Math.min(minY, vy);
                maxY = Math.max(maxY, vy);
            }
        }
        if (minX > maxX) return;
        float scale = Math.min(w / (maxX - minX), h / (maxY - minY));
        float ox = x + (w - (maxX - minX) * scale) * 0.5f;
        float oy = y + (h - (maxY - minY) * scale) * 0.5f;
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < quads.length; i += 32) {
                if (quads[i + 7] != -1f || (quads[i + 3] * 16f >= 1f) != (pass == 1)) continue;
                float x1 = quads[i], y1 = quads[i + 1], x2 = quads[i + 16], y2 = quads[i + 17];
                Render2D.rect(ox + (Math.min(x1, x2) - minX) * scale, oy + (maxY - Math.max(y1, y2)) * scale,
                        Math.abs(x1 - x2) * scale, Math.abs(y1 - y2) * scale, pass == 1 ? glint : frame);
            }
        }
    }

    public void drawFront(float x, float y, float w, float h, int alpha) {
        if (this == GLASSES) {
            drawFront(x, y, w, h, UiTheme.text(alpha), UiTheme.accent(alpha));
            return;
        }
        if (texture == null || quads.length == 0) return;
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (int i = 0; i < quads.length; i += 32) {
            if (quads[i + 7] > -0.5f) continue;
            for (int v = 0; v < 4; v++) {
                float vx = quads[i + v * 8], vy = quads[i + v * 8 + 1];
                minX = Math.min(minX, vx);
                maxX = Math.max(maxX, vx);
                minY = Math.min(minY, vy);
                maxY = Math.max(maxY, vy);
            }
        }
        if (minX >= maxX || minY >= maxY) return;
        float scale = Math.min(w / (maxX - minX), h / (maxY - minY));
        float ox = x + (w - (maxX - minX) * scale) * 0.5f;
        float oy = y + (h - (maxY - minY) * scale) * 0.5f;

        List<Integer> indices = new ArrayList<>();
        for (int i = 0; i < quads.length; i += 32) {
            if (quads[i + 7] <= -0.5f) indices.add(i);
        }
        indices.sort((a, b) -> Float.compare(quads[b + 2], quads[a + 2]));

        int tint = UiTheme.sheen(alpha);
        for (int i : indices) {
            float x1 = quads[i], y1 = quads[i + 1], x2 = quads[i + 16], y2 = quads[i + 17];
            float qx = Math.min(x1, x2), qy = Math.min(y1, y2);
            float qw = Math.abs(x1 - x2), qh = Math.abs(y1 - y2);
            if (qw <= 0.001f || qh <= 0.001f) continue;
            float u1 = quads[i + 3], v1 = quads[i + 4];
            float u2 = quads[i + 19], v2 = quads[i + 20];
            Render2D.texture(texture,
                    ox + (qx - minX) * scale,
                    oy + (maxY - Math.max(y1, y2)) * scale,
                    qw * scale, qh * scale,
                    Math.min(u1, u2), Math.min(v1, v2), Math.max(u1, u2), Math.max(v1, v2),
                    tint, 0f);
        }
    }

    public static AccessoryModel load(String path, Identifier texture) {
        try (InputStream in = AccessoryModel.class.getResourceAsStream(path)) {
            if (in == null) return new AccessoryModel(new float[0], texture);
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            int resW = 16, resH = 16;
            if (root.has("resolution")) {
                JsonObject res = root.getAsJsonObject("resolution");
                if (res.has("width")) resW = res.get("width").getAsInt();
                if (res.has("height")) resH = res.get("height").getAsInt();
            }
            JsonArray elements = root.getAsJsonArray("elements");
            FloatArrayList list = new FloatArrayList(elements.size() * 192);
            for (JsonElement el : elements) {
                JsonObject elem = el.getAsJsonObject();
                JsonArray from = elem.getAsJsonArray("from");
                JsonArray to = elem.getAsJsonArray("to");
                float x1 = Math.min(from.get(0).getAsFloat(), to.get(0).getAsFloat());
                float x2 = Math.max(from.get(0).getAsFloat(), to.get(0).getAsFloat());
                float y1 = Math.min(from.get(1).getAsFloat(), to.get(1).getAsFloat());
                float y2 = Math.max(from.get(1).getAsFloat(), to.get(1).getAsFloat());
                float z1 = Math.min(from.get(2).getAsFloat(), to.get(2).getAsFloat());
                float z2 = Math.max(from.get(2).getAsFloat(), to.get(2).getAsFloat());

                float ox = 0f, oy = 0f, oz = 0f, rx = 0f, ry = 0f, rz = 0f;
                boolean hasRot = false;
                if (elem.has("rotation") && elem.has("origin")) {
                    JsonArray rot = elem.getAsJsonArray("rotation");
                    JsonArray orig = elem.getAsJsonArray("origin");
                    rx = rot.get(0).getAsFloat();
                    ry = rot.get(1).getAsFloat();
                    rz = rot.get(2).getAsFloat();
                    ox = orig.get(0).getAsFloat();
                    oy = orig.get(1).getAsFloat();
                    oz = orig.get(2).getAsFloat();
                    hasRot = rx != 0f || ry != 0f || rz != 0f;
                }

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
                        case "north" -> addQuad(list, x2, y2, z1, u1, v1, x2, y1, z1, u1, v2, x1, y1, z1, u2, v2, x1, y2, z1, u2, v1, 0, 0, -1, hasRot, ox, oy, oz, rx, ry, rz);
                        case "south" -> addQuad(list, x1, y2, z2, u1, v1, x1, y1, z2, u1, v2, x2, y1, z2, u2, v2, x2, y2, z2, u2, v1, 0, 0, 1, hasRot, ox, oy, oz, rx, ry, rz);
                        case "west"  -> addQuad(list, x1, y2, z1, u1, v1, x1, y1, z1, u1, v2, x1, y1, z2, u2, v2, x1, y2, z2, u2, v1, -1, 0, 0, hasRot, ox, oy, oz, rx, ry, rz);
                        case "east"  -> addQuad(list, x2, y2, z2, u1, v1, x2, y1, z2, u1, v2, x2, y1, z1, u2, v2, x2, y2, z1, u2, v1, 1, 0, 0, hasRot, ox, oy, oz, rx, ry, rz);
                        case "up"    -> addQuad(list, x1, y2, z1, u1, v1, x1, y2, z2, u1, v2, x2, y2, z2, u2, v2, x2, y2, z1, u2, v1, 0, 1, 0, hasRot, ox, oy, oz, rx, ry, rz);
                        case "down"  -> addQuad(list, x1, y1, z2, u1, v1, x1, y1, z1, u1, v2, x2, y1, z1, u2, v2, x2, y1, z2, u2, v1, 0, -1, 0, hasRot, ox, oy, oz, rx, ry, rz);
                    }
                }
            }
            return new AccessoryModel(list.toFloatArray(), texture);
        } catch (Exception ignored) {
            return new AccessoryModel(new float[0], texture);
        }
    }

    private static void addQuad(FloatArrayList list,
                                float x1, float y1, float z1, float u1, float v1,
                                float x2, float y2, float z2, float u2, float v2,
                                float x3, float y3, float z3, float u3, float v3,
                                float x4, float y4, float z4, float u4, float v4,
                                float nx, float ny, float nz,
                                boolean hasRot, float ox, float oy, float oz, float rx, float ry, float rz) {
        if (hasRot) {
            float[] p1 = rotate(x1, y1, z1, ox, oy, oz, rx, ry, rz);
            float[] p2 = rotate(x2, y2, z2, ox, oy, oz, rx, ry, rz);
            float[] p3 = rotate(x3, y3, z3, ox, oy, oz, rx, ry, rz);
            float[] p4 = rotate(x4, y4, z4, ox, oy, oz, rx, ry, rz);
            float[] n = rotate(nx, ny, nz, 0f, 0f, 0f, rx, ry, rz);
            x1 = p1[0]; y1 = p1[1]; z1 = p1[2];
            x2 = p2[0]; y2 = p2[1]; z2 = p2[2];
            x3 = p3[0]; y3 = p3[1]; z3 = p3[2];
            x4 = p4[0]; y4 = p4[1]; z4 = p4[2];
            nx = n[0]; ny = n[1]; nz = n[2];
        }
        list.add(x1); list.add(y1); list.add(z1); list.add(u1); list.add(v1); list.add(nx); list.add(ny); list.add(nz);
        list.add(x2); list.add(y2); list.add(z2); list.add(u2); list.add(v2); list.add(nx); list.add(ny); list.add(nz);
        list.add(x3); list.add(y3); list.add(z3); list.add(u3); list.add(v3); list.add(nx); list.add(ny); list.add(nz);
        list.add(x4); list.add(y4); list.add(z4); list.add(u4); list.add(v4); list.add(nx); list.add(ny); list.add(nz);
    }

    private static float[] rotate(float x, float y, float z, float ox, float oy, float oz, float rx, float ry, float rz) {
        float dx = x - ox, dy = y - oy, dz = z - oz;
        if (rx != 0f) {
            float rad = (float) Math.toRadians(rx);
            float cos = (float) Math.cos(rad), sin = (float) Math.sin(rad);
            float ny = dy * cos - dz * sin, nz = dy * sin + dz * cos;
            dy = ny; dz = nz;
        }
        if (ry != 0f) {
            float rad = (float) Math.toRadians(ry);
            float cos = (float) Math.cos(rad), sin = (float) Math.sin(rad);
            float nx = dx * cos + dz * sin, nz = -dx * sin + dz * cos;
            dx = nx; dz = nz;
        }
        if (rz != 0f) {
            float rad = (float) Math.toRadians(rz);
            float cos = (float) Math.cos(rad), sin = (float) Math.sin(rad);
            float nx = dx * cos - dy * sin, ny = dx * sin + dy * cos;
            dx = nx; dy = ny;
        }
        return new float[]{dx + ox, dy + oy, dz + oz};
    }
}
