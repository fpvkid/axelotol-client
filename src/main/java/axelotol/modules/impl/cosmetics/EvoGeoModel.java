package axelotol.modules.impl.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public final class EvoGeoModel {
    private final int texWidth;
    private final int texHeight;
    private final Identifier texture;
    private final List<Bone> roots = new ArrayList<>();
    private final Map<String, Bone> byName = new LinkedHashMap<>();
    private final Map<String, Animation> animations = new HashMap<>();
    private float centerY;

    private EvoGeoModel(int texWidth, int texHeight, Identifier texture) {
        this.texWidth = Math.max(1, texWidth);
        this.texHeight = Math.max(1, texHeight);
        this.texture = texture;
    }

    public Identifier getTexture() {
        return texture;
    }

    public boolean hasAnimation(String name) {
        return animations.containsKey(name);
    }

    public float getAnimationLength(String name) {
        Animation a = animations.get(name);
        return a != null ? a.length : 1.0f;
    }

    public List<SoundTrigger> getSoundEffects(String name) {
        Animation a = animations.get(name);
        return a != null ? a.soundEffects : List.of();
    }

    public String getFirstAnimationName() {
        return animations.isEmpty() ? null : animations.keySet().iterator().next();
    }

    public float[] getBonePivot(String name) {
        Bone b = byName.get(name);
        return b != null ? b.pivot : null;
    }

    public float getCenterY() {
        return centerY;
    }

    public void applyFirstPersonCameraAndView(MatrixStack matrices, String animName, float animTimeSec) {
        Animation anim = animName != null ? animations.get(animName) : null;
        if (anim != null) {
            float t = anim.length > 0f ? (animTimeSec % anim.length) : 0f;
            BoneAnim cam = anim.bones.get("camera");
            if (cam != null) {
                if (cam.position != null) {
                    float[] pos = cam.position.sample(t);
                    matrices.translate(pos[0] / 16f, -pos[1] / 16f, -pos[2] / 16f);
                }
                if (cam.rotation != null) {
                    float[] rot = cam.rotation.sample(t);
                    if (rot[2] != 0f) matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-rot[2]));
                    if (rot[1] != 0f) matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-rot[1]));
                    if (rot[0] != 0f) matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(rot[0]));
                }
            }
        }
        Bone anchor = byName.get("idle_view");
        if (anchor == null) anchor = byName.get("camera");
        if (anchor != null) {
            matrices.translate(-anchor.pivot[0] / 16f, -anchor.pivot[1] / 16f, -anchor.pivot[2] / 16f);
        }
    }

    public static EvoGeoModel load(String geoPath, String animPath, Identifier texture) {
        try (InputStream stream = EvoGeoModel.class.getResourceAsStream(geoPath)) {
            if (stream == null) return null;
            JsonObject root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray geos = root.getAsJsonArray("minecraft:geometry");
            if (geos == null || geos.isEmpty()) return null;
            JsonObject geo = geos.get(0).getAsJsonObject();
            JsonObject desc = geo.getAsJsonObject("description");
            int tw = desc != null && desc.has("texture_width") ? desc.get("texture_width").getAsInt() : 64;
            int th = desc != null && desc.has("texture_height") ? desc.get("texture_height").getAsInt() : 64;

            EvoGeoModel model = new EvoGeoModel(tw, th, texture);
            JsonArray bonesArr = geo.getAsJsonArray("bones");
            if (bonesArr != null) {
                float minY = Float.POSITIVE_INFINITY;
                float maxY = Float.NEGATIVE_INFINITY;
                for (JsonElement el : bonesArr) {
                    JsonObject bObj = el.getAsJsonObject();
                    Bone bone = parseBone(bObj, tw, th);
                    model.byName.put(bone.name, bone);
                    JsonArray cubes = bObj.getAsJsonArray("cubes");
                    if (cubes != null) {
                        for (JsonElement cEl : cubes) {
                            JsonObject cObj = cEl.getAsJsonObject();
                            float[] o = new float[3];
                            float[] s = new float[3];
                            readVec3(cObj.get("origin"), o);
                            readVec3(cObj.get("size"), s);
                            minY = Math.min(minY, o[1]);
                            maxY = Math.max(maxY, o[1] + s[1]);
                        }
                    }
                }
                if (minY < maxY) {
                    model.centerY = (minY + maxY) * 0.5f / 16f;
                }
                for (Bone bone : model.byName.values()) {
                    if (bone.parentName != null && model.byName.containsKey(bone.parentName)) {
                        model.byName.get(bone.parentName).children.add(bone);
                    } else {
                        model.roots.add(bone);
                    }
                }
            }

            if (animPath != null) {
                model.loadAnimations(animPath);
            }
            return model;
        } catch (Exception ignored) {
            return null;
        }
    }

    private void loadAnimations(String animPath) {
        try (InputStream stream = EvoGeoModel.class.getResourceAsStream(animPath)) {
            if (stream == null) return;
            JsonObject root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject anims = root.getAsJsonObject("animations");
            if (anims == null) return;
            for (Map.Entry<String, JsonElement> entry : anims.entrySet()) {
                if (!entry.getValue().isJsonObject()) continue;
                JsonObject aObj = entry.getValue().getAsJsonObject();
                float len = aObj.has("animation_length") ? aObj.get("animation_length").getAsFloat() : 1.0f;
                Animation anim = new Animation(len);
                JsonObject bones = aObj.getAsJsonObject("bones");
                if (bones != null) {
                    for (Map.Entry<String, JsonElement> bEntry : bones.entrySet()) {
                        if (!bEntry.getValue().isJsonObject()) continue;
                        JsonObject bObj = bEntry.getValue().getAsJsonObject();
                        BoneAnim ba = new BoneAnim();
                        ba.rotation = parseTrack(bObj.get("rotation"));
                        ba.position = parseTrack(bObj.get("position"));
                        ba.scale = parseTrack(bObj.get("scale"));
                        anim.bones.put(bEntry.getKey(), ba);
                    }
                }
                JsonObject se = aObj.getAsJsonObject("sound_effects");
                if (se != null) {
                    for (Map.Entry<String, JsonElement> sEntry : se.entrySet()) {
                        try {
                            float tSec = Float.parseFloat(sEntry.getKey());
                            if (sEntry.getValue().isJsonObject()) {
                                JsonObject sObj = sEntry.getValue().getAsJsonObject();
                                if (sObj.has("effect")) {
                                    anim.soundEffects.add(new SoundTrigger(tSec, sObj.get("effect").getAsString()));
                                }
                            }
                        } catch (NumberFormatException ignored) {
                        }
                    }
                    anim.soundEffects.sort((a, b) -> Float.compare(a.timeSec(), b.timeSec()));
                }
                animations.put(entry.getKey(), anim);
            }
        } catch (Exception ignored) {
        }
    }

    public void render(MatrixStack matrices, VertexConsumer consumer, int light,
                       String animName, float animTimeSec, Set<String> skipBones) {
        render(matrices, consumer, light, animName, animTimeSec, skipBones, false);
    }

    public void render(MatrixStack matrices, VertexConsumer consumer, int light,
                       String animName, float animTimeSec, Set<String> skipBones, boolean mirrorWinding) {
        Animation anim = animName != null ? animations.get(animName) : null;
        float t = anim != null && anim.length > 0f ? (animTimeSec % anim.length) : 0f;
        for (Bone root : roots) {
            renderBone(matrices, consumer, light, root, anim, t, skipBones, mirrorWinding);
        }
    }

    private void renderBone(MatrixStack matrices, VertexConsumer consumer, int light,
                            Bone bone, Animation anim, float t, Set<String> skipBones, boolean mirrorWinding) {
        if (skipBones != null && skipBones.contains(bone.name)) return;

        matrices.push();
        BoneAnim ba = anim != null ? anim.bones.get(bone.name) : null;

        float px = bone.pivot[0] / 16f;
        float py = bone.pivot[1] / 16f;
        float pz = bone.pivot[2] / 16f;

        if (ba != null && ba.position != null) {
            float[] pos = ba.position.sample(t);
            matrices.translate(-pos[0] / 16f, pos[1] / 16f, pos[2] / 16f);
        }

        matrices.translate(px, py, pz);

        float rx = bone.rotation[0];
        float ry = bone.rotation[1];
        float rz = bone.rotation[2];
        if (ba != null && ba.rotation != null) {
            float[] rot = ba.rotation.sample(t);
            rx -= rot[0];
            ry -= rot[1];
            rz += rot[2];
        }
        if (rz != 0f) matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rz));
        if (ry != 0f) matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(ry));
        if (rx != 0f) matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(rx));

        if (ba != null && ba.scale != null) {
            float[] sc = ba.scale.sample(t);
            matrices.scale(sc[0], sc[1], sc[2]);
        }

        matrices.translate(-px, -py, -pz);

        for (Cube cube : bone.cubes) {
            renderCube(matrices, consumer, light, cube, mirrorWinding);
        }

        for (Bone child : bone.children) {
            renderBone(matrices, consumer, light, child, anim, t, skipBones, mirrorWinding);
        }

        matrices.pop();
    }

    private void renderCube(MatrixStack matrices, VertexConsumer consumer, int light, Cube cube, boolean mirrorWinding) {
        if (cube.hasLocalTransform) {
            matrices.push();
            float cpx = cube.pivot[0] / 16f;
            float cpy = cube.pivot[1] / 16f;
            float cpz = cube.pivot[2] / 16f;
            matrices.translate(cpx, cpy, cpz);
            if (cube.rotation[2] != 0f) matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(cube.rotation[2]));
            if (cube.rotation[1] != 0f) matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(cube.rotation[1]));
            if (cube.rotation[0] != 0f) matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(cube.rotation[0]));
            matrices.translate(-cpx, -cpy, -cpz);
        }

        MatrixStack.Entry entry = matrices.peek();
        for (int i = 0; i < cube.quads.length; i += 32) {
            for (int v = 0; v < 4; v++) {
                int idx = mirrorWinding ? (3 - v) : v;
                int off = i + idx * 8;
                consumer.vertex(entry, cube.quads[off], cube.quads[off + 1], cube.quads[off + 2])
                        .color(255, 255, 255, 255)
                        .texture(cube.quads[off + 3], cube.quads[off + 4])
                        .overlay(OverlayTexture.DEFAULT_UV)
                        .light(light)
                        .normal(entry, cube.quads[off + 5], cube.quads[off + 6], cube.quads[off + 7]);
            }
        }

        if (cube.hasLocalTransform) {
            matrices.pop();
        }
    }

    private static Bone parseBone(JsonObject obj, int tw, int th) {
        Bone b = new Bone();
        b.name = obj.has("name") ? obj.get("name").getAsString() : "";
        b.parentName = obj.has("parent") ? obj.get("parent").getAsString() : null;
        readVec3(obj.get("pivot"), b.pivot);
        b.pivot[0] = -b.pivot[0];
        readVec3(obj.get("rotation"), b.rotation);
        b.rotation[0] = -b.rotation[0];
        b.rotation[1] = -b.rotation[1];
        JsonArray cubes = obj.getAsJsonArray("cubes");
        if (cubes != null) {
            for (JsonElement el : cubes) {
                b.cubes.add(parseCube(el.getAsJsonObject(), tw, th));
            }
        }
        return b;
    }

    private static Cube parseCube(JsonObject obj, int tw, int th) {
        float[] origin = new float[3];
        float[] size = new float[3];
        float[] pivot = new float[3];
        float[] rot = new float[3];
        readVec3(obj.get("origin"), origin);
        readVec3(obj.get("size"), size);
        readVec3(obj.get("pivot"), pivot);
        pivot[0] = -pivot[0];
        readVec3(obj.get("rotation"), rot);
        rot[0] = -rot[0];
        rot[1] = -rot[1];
        float inflate = obj.has("inflate") ? obj.get("inflate").getAsFloat() : 0f;
        boolean mirror = obj.has("mirror") && obj.get("mirror").getAsBoolean();

        float x1 = -(origin[0] + size[0] + inflate) / 16f;
        float y1 = (origin[1] - inflate) / 16f;
        float z1 = (origin[2] - inflate) / 16f;
        float x2 = -(origin[0] - inflate) / 16f;
        float y2 = (origin[1] + size[1] + inflate) / 16f;
        float z2 = (origin[2] + size[2] + inflate) / 16f;

        List<Float> verts = new ArrayList<>(6 * 32);
        JsonElement uvEl = obj.get("uv");
        if (uvEl != null && uvEl.isJsonObject()) {
            JsonObject uvObj = uvEl.getAsJsonObject();
            addFaceIfPresent(verts, uvObj, "north", tw, th, x1, y2, z1, x2, y2, z1, x2, y1, z1, x1, y1, z1, 0, 0, -1);
            addFaceIfPresent(verts, uvObj, "south", tw, th, x2, y2, z2, x1, y2, z2, x1, y1, z2, x2, y1, z2, 0, 0, 1);
            addFaceIfPresent(verts, uvObj, "west",  tw, th, x2, y2, z1, x2, y2, z2, x2, y1, z2, x2, y1, z1, 1, 0, 0);
            addFaceIfPresent(verts, uvObj, "east",  tw, th, x1, y2, z2, x1, y2, z1, x1, y1, z1, x1, y1, z2, -1, 0, 0);
            addFaceIfPresent(verts, uvObj, "up",    tw, th, x1, y2, z2, x2, y2, z2, x2, y2, z1, x1, y2, z1, 0, 1, 0);
            addFaceIfPresent(verts, uvObj, "down",  tw, th, x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, 0, -1, 0);
        } else if (uvEl != null && uvEl.isJsonArray()) {
            JsonArray arr = uvEl.getAsJsonArray();
            float u = arr.size() > 0 ? arr.get(0).getAsFloat() : 0f;
            float v = arr.size() > 1 ? arr.get(1).getAsFloat() : 0f;
            float dx = Math.max(1f, Math.round(size[0]));
            float dy = Math.max(1f, Math.round(size[1]));
            float dz = Math.max(1f, Math.round(size[2]));
            if (mirror) {
                addBoxFace(verts, u + dz + dx, v + dz, -dx, dy, tw, th, x1, y2, z1, x2, y2, z1, x2, y1, z1, x1, y1, z1, 0, 0, -1);
                addBoxFace(verts, u + dz + dx + dz + dx, v + dz, -dx, dy, tw, th, x2, y2, z2, x1, y2, z2, x1, y1, z2, x2, y1, z2, 0, 0, 1);
                addBoxFace(verts, u + dz, v + dz, -dz, dy, tw, th, x2, y2, z1, x2, y2, z2, x2, y1, z2, x2, y1, z1, 1, 0, 0);
                addBoxFace(verts, u + dz + dx + dz, v + dz, -dz, dy, tw, th, x1, y2, z2, x1, y2, z1, x1, y1, z1, x1, y1, z2, -1, 0, 0);
                addBoxFace(verts, u + dz + dx, v, -dx, dz, tw, th, x1, y2, z2, x2, y2, z2, x2, y2, z1, x1, y2, z1, 0, 1, 0);
                addBoxFace(verts, u + dz + dx + dx, v + dz, -dx, -dz, tw, th, x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, 0, -1, 0);
            } else {
                addBoxFace(verts, u + dz, v + dz, dx, dy, tw, th, x1, y2, z1, x2, y2, z1, x2, y1, z1, x1, y1, z1, 0, 0, -1);
                addBoxFace(verts, u + dz + dx + dz, v + dz, dx, dy, tw, th, x2, y2, z2, x1, y2, z2, x1, y1, z2, x2, y1, z2, 0, 0, 1);
                addBoxFace(verts, u + dz + dx, v + dz, dz, dy, tw, th, x2, y2, z1, x2, y2, z2, x2, y1, z2, x2, y1, z1, 1, 0, 0);
                addBoxFace(verts, u, v + dz, dz, dy, tw, th, x1, y2, z2, x1, y2, z1, x1, y1, z1, x1, y1, z2, -1, 0, 0);
                addBoxFace(verts, u + dz, v, dx, dz, tw, th, x1, y2, z2, x2, y2, z2, x2, y2, z1, x1, y2, z1, 0, 1, 0);
                addBoxFace(verts, u + dz + dx, v + dz, dx, -dz, tw, th, x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, 0, -1, 0);
            }
        }

        Cube c = new Cube();
        c.pivot = pivot;
        c.rotation = rot;
        c.hasLocalTransform = rot[0] != 0f || rot[1] != 0f || rot[2] != 0f;
        c.quads = new float[verts.size()];
        for (int i = 0; i < verts.size(); i++) {
            c.quads[i] = verts.get(i);
        }
        return c;
    }

    private static void addFaceIfPresent(List<Float> verts, JsonObject uvObj, String face, int tw, int th,
                                         float x1, float y1, float z1,
                                         float x2, float y2, float z2,
                                         float x3, float y3, float z3,
                                         float x4, float y4, float z4,
                                         float nx, float ny, float nz) {
        if (!uvObj.has(face) || !uvObj.get(face).isJsonObject()) return;
        JsonObject f = uvObj.getAsJsonObject(face);
        JsonArray uv = f.getAsJsonArray("uv");
        JsonArray sz = f.getAsJsonArray("uv_size");
        if (uv == null || sz == null || uv.size() < 2 || sz.size() < 2) return;
        float u0 = uv.get(0).getAsFloat() / tw;
        float v0 = uv.get(1).getAsFloat() / th;
        float u1 = (uv.get(0).getAsFloat() + sz.get(0).getAsFloat()) / tw;
        float v1 = (uv.get(1).getAsFloat() + sz.get(1).getAsFloat()) / th;
        pushQuad(verts, x1, y1, z1, x2, y2, z2, x3, y3, z3, x4, y4, z4, u0, v0, u1, v1, nx, ny, nz);
    }

    private static void addBoxFace(List<Float> verts, float u, float v, float uw, float vh, int tw, int th,
                                   float x1, float y1, float z1,
                                   float x2, float y2, float z2,
                                   float x3, float y3, float z3,
                                   float x4, float y4, float z4,
                                   float nx, float ny, float nz) {
        pushQuad(verts, x1, y1, z1, x2, y2, z2, x3, y3, z3, x4, y4, z4,
                u / tw, v / th, (u + uw) / tw, (v + vh) / th, nx, ny, nz);
    }

    private static void pushQuad(List<Float> out,
                                 float x1, float y1, float z1,
                                 float x2, float y2, float z2,
                                 float x3, float y3, float z3,
                                 float x4, float y4, float z4,
                                 float u0, float v0, float u1, float v1,
                                 float nx, float ny, float nz) {
        pushVert(out, x1, y1, z1, u0, v0, nx, ny, nz);
        pushVert(out, x2, y2, z2, u1, v0, nx, ny, nz);
        pushVert(out, x3, y3, z3, u1, v1, nx, ny, nz);
        pushVert(out, x4, y4, z4, u0, v1, nx, ny, nz);
    }

    private static void pushVert(List<Float> out, float x, float y, float z, float u, float v, float nx, float ny, float nz) {
        out.add(x); out.add(y); out.add(z);
        out.add(u); out.add(v);
        out.add(nx); out.add(ny); out.add(nz);
    }

    private static void readVec3(JsonElement el, float[] dst) {
        if (el == null) return;
        if (el.isJsonArray()) {
            JsonArray a = el.getAsJsonArray();
            for (int i = 0; i < Math.min(3, a.size()); i++) {
                if (a.get(i).isJsonPrimitive() && a.get(i).getAsJsonPrimitive().isNumber()) {
                    dst[i] = a.get(i).getAsFloat();
                }
            }
        } else if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) {
            float v = el.getAsFloat();
            dst[0] = v; dst[1] = v; dst[2] = v;
        }
    }

    private static AnimTrack parseTrack(JsonElement el) {
        if (el == null) return null;
        if (el.isJsonArray() || el.isJsonPrimitive()) {
            float[] v = new float[3];
            readVec3(el, v);
            return new AnimTrack(v);
        }
        if (el.isJsonObject()) {
            TreeMap<Float, float[]> frames = new TreeMap<>();
            for (Map.Entry<String, JsonElement> e : el.getAsJsonObject().entrySet()) {
                try {
                    float time = Float.parseFloat(e.getKey());
                    float[] v = new float[3];
                    JsonElement val = e.getValue();
                    if (val.isJsonObject() && val.getAsJsonObject().has("post")) {
                        val = val.getAsJsonObject().get("post");
                    }
                    readVec3(val, v);
                    frames.put(time, v);
                } catch (NumberFormatException ignored) {
                }
            }
            if (!frames.isEmpty()) return new AnimTrack(frames);
        }
        return null;
    }

    private static final class Bone {
        String name;
        String parentName;
        final float[] pivot = new float[3];
        final float[] rotation = new float[3];
        final List<Cube> cubes = new ArrayList<>();
        final List<Bone> children = new ArrayList<>();
    }

    private static final class Cube {
        float[] pivot;
        float[] rotation;
        boolean hasLocalTransform;
        float[] quads;
    }

    public record SoundTrigger(float timeSec, String effect) {}

    private static final class Animation {
        final float length;
        final Map<String, BoneAnim> bones = new HashMap<>();
        final List<SoundTrigger> soundEffects = new ArrayList<>();

        Animation(float length) {
            this.length = Math.max(0.01f, length);
        }
    }

    private static final class BoneAnim {
        AnimTrack rotation;
        AnimTrack position;
        AnimTrack scale;
    }

    private static final class AnimTrack {
        final float[] constant;
        final TreeMap<Float, float[]> frames;

        AnimTrack(float[] constant) {
            this.constant = constant;
            this.frames = null;
        }

        AnimTrack(TreeMap<Float, float[]> frames) {
            this.constant = null;
            this.frames = frames;
        }

        float[] sample(float t) {
            if (constant != null) return constant;
            Map.Entry<Float, float[]> floor = frames.floorEntry(t);
            Map.Entry<Float, float[]> ceil = frames.ceilingEntry(t);
            if (floor == null) return frames.firstEntry().getValue();
            if (ceil == null || floor.getKey().equals(ceil.getKey())) return floor.getValue();
            float span = ceil.getKey() - floor.getKey();
            float k = span <= 1e-5f ? 0f : (t - floor.getKey()) / span;
            float[] a = floor.getValue();
            float[] b = ceil.getValue();
            return new float[]{
                    a[0] + (b[0] - a[0]) * k,
                    a[1] + (b[1] - a[1]) * k,
                    a[2] + (b[2] - a[2]) * k
            };
        }
    }
}
