package axelotol.modules.impl.render.killeffect;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Random;

public final class KillBurst {
    public final Vec3d pos;
    private final long start;
    private final float life, scale, brightness, height, radius, floor, phase;
    private final int primary, secondary;
    private final Style style;
    private final Mote[] motes;
    private final Matrix4f space = new Matrix4f();
    private final Matrix4f face = new Matrix4f();
    private final Vector3f right = new Vector3f();
    private final Vector3f up = new Vector3f();
    private final Vector3f view = new Vector3f();
    private VertexConsumer out;
    private Quaternionf rotation;
    private boolean glow;

    public KillBurst(Vec3d pos, double ground, float width, float height, long start, float duration,
                     float scale, float density, float brightness, String mode, int primary, int secondary, long seed) {
        this.pos = pos;
        this.start = start;
        this.life = Math.max(1f, duration * 1000f);
        this.scale = scale;
        this.brightness = brightness;
        this.height = MathHelper.clamp(height, 0.6f, 3f);
        this.radius = MathHelper.clamp(width * 0.75f, 0.4f, 1.2f);
        this.floor = (float) ((ground - pos.y) / scale);
        this.primary = primary;
        this.secondary = secondary;
        this.style = switch (mode) {
            case "Взлёт" -> Style.ASCEND;
            case "Имплозия" -> Style.IMPLODE;
            case "Молния" -> Style.LIGHTNING;
            case "Осколки" -> Style.SHATTER;
            case "Пепел" -> Style.ASH;
            default -> Style.DISSOLVE;
        };
        Random random = new Random(seed);
        phase = random.nextFloat() * MathHelper.TAU;
        motes = new Mote[MathHelper.clamp(Math.round(32 * density), 12, 48)];
        for (int i = 0; i < motes.length; i++) {
            motes[i] = new Mote(phase + i * 2.3999632f, random.nextFloat(), random.nextFloat(),
                    random.nextFloat(), random.nextFloat());
        }
    }

    public float progress(long now) {
        return MathHelper.clamp((now - start) / life, 0f, 1f);
    }

    public void render(Matrix4f base, Quaternionf rotation, Vec3d camera, VertexConsumer out, float progress, boolean glow) {
        if (progress <= 0f || progress >= 1f) return;
        this.out = out;
        this.rotation = rotation;
        this.glow = glow;
        space.set(base).translate((float) (pos.x - camera.x), (float) (pos.y - camera.y), (float) (pos.z - camera.z))
                .scale(scale);
        rotation.transform(right.set(1, 0, 0));
        rotation.transform(up.set(0, 1, 0));
        rotation.transform(view.set(0, 0, 1));
        float fade = smooth(progress / 0.055f) * (1f - smooth((progress - 0.35f) / 0.65f));
        switch (style) {
            case DISSOLVE -> dissolve(progress, fade, false);
            case ASH -> dissolve(progress, fade, true);
            case ASCEND -> ascend(progress, fade);
            case IMPLODE -> implode(progress, fade);
            case LIGHTNING -> lightning(progress, fade);
            case SHATTER -> shatter(progress, fade);
        }
    }

    private void dissolve(float p, float fade, boolean ash) {
        float sweep = ease(p);
        if (!ash) {
            wave(p, 1.6f, 0.55f);
            for (int i = 0; i < 3; i++) {
                float angle = phase + i * MathHelper.TAU / 3f + p * 1.8f;
                arc(radius * (1f - p * 0.5f), height * sweep + 0.06f, 0.018f,
                        angle, 1.2f, tint(i / 3f, fade * 0.55f));
            }
        }
        for (int i = 0; i < motes.length; i++) {
            Mote m = motes[i];
            float t = MathHelper.clamp((p - m.c * 0.2f) / (1f - m.c * 0.2f), 0f, 1f);
            if (t <= 0f) continue;
            float alpha = fade * smooth(t * 10f) * (0.6f + m.b * 0.4f);
            float angle = m.angle + t * (ash ? 0.9f : 1.5f);
            float r = radius * (0.25f + m.b * 0.8f) + t * (ash ? 0.2f : 0.65f);
            float y = m.a * height + ease(t) * (ash ? 1.7f : 1.2f);
            float x = MathHelper.cos(angle) * r;
            float z = MathHelper.sin(angle) * r;
            float size = (ash ? 0.022f : 0.035f) + m.d * 0.024f;
            int color = tint(m.c, alpha);
            fleck(x, y, z, size * (1f - t * 0.6f), angle + t * 2f, color);
            spark(x, y, z, size * 2.2f, tint(m.c, alpha * 0.55f));
            float prev = angle - 0.12f;
            line(x, y, z, MathHelper.cos(prev) * r, y - 0.12f - t * 0.15f, MathHelper.sin(prev) * r,
                    0.009f, color, tint(m.c, 0f));
        }
        spark(0, height * sweep, 0, radius * 1.25f, tint(p, fade * (ash ? 0.10f : 0.16f)));
    }

    private void ascend(float p, float fade) {
        wave(p, 1.25f, 0.45f);
        float rise = height * 0.55f + p * p * 3.2f;
        for (int strand = 0; strand < 3; strand++) {
            float angle = phase + strand * MathHelper.TAU / 3f + p * 4.5f;
            for (int j = 0; j < 28; j++) {
                float t = j / 28f;
                float next = (j + 1) / 28f;
                float a = angle - t * 5f;
                float b = angle - next * 5f;
                float r = radius * (0.4f + t * 0.9f) * (1f - p * 0.4f);
                float rn = radius * (0.4f + next * 0.9f) * (1f - p * 0.4f);
                float y = rise - t * Math.min(rise, 1.9f);
                float yn = rise - next * Math.min(rise, 1.9f);
                float alpha = fade * (1f - t) * 0.75f;
                line(MathHelper.cos(a) * r, y, MathHelper.sin(a) * r,
                        MathHelper.cos(b) * rn, yn, MathHelper.sin(b) * rn,
                        0.014f * (1f - t * 0.7f), tint(strand / 3f, alpha), tint(strand / 3f, alpha * 0.94f));
            }
            float r = radius * 0.4f * (1f - p * 0.4f);
            spark(MathHelper.cos(angle) * r, rise, MathHelper.sin(angle) * r, 0.11f, tint(strand / 3f, fade));
        }
        arc(radius * (0.8f - p * 0.35f), rise + 0.13f, 0.022f, phase - p, MathHelper.TAU, tint(0.4f, fade * 0.65f));
        for (Mote m : motes) {
            float angle = m.angle + p * 2f;
            float r = radius * (0.5f + m.b) * (1f - p * 0.5f);
            float y = m.a * height + ease(p) * (1f + m.c * 2.6f);
            float x = MathHelper.cos(angle) * r, z = MathHelper.sin(angle) * r;
            fleck(x, y, z, 0.028f * (1f - p * 0.5f), angle, tint(m.d, fade * 0.8f));
            line(x, y, z, x, y - 0.15f - p * 0.25f, z, 0.008f, tint(m.d, fade * 0.7f), tint(m.d, 0f));
            spark(x, y, z, 0.075f, tint(m.d, fade * 0.35f));
        }
        spark(0, rise, 0, 0.38f, tint(0.1f, fade * 0.35f));
    }

    private void implode(float p, float fade) {
        float pull = smooth(p / 0.68f);
        float y = height * 0.55f;
        float r = (radius + 1.3f) * (1f - pull) + 0.04f;
        if (p < 0.7f) {
            for (int i = 0; i < 3; i++) {
                float angle = phase + i * MathHelper.TAU / 3f + pull * 4f;
                arc(r, y + (i - 1) * 0.14f * (1f - pull), 0.018f,
                        angle, 1.4f, tint(i / 3f, fade * 0.65f * (1f - pull)));
            }
            for (Mote m : motes) {
                float angle = m.angle + pull * (3f + m.c);
                float reach = r * (0.55f + m.a * 0.55f);
                float x = MathHelper.cos(angle) * reach, z = MathHelper.sin(angle) * reach;
                float py = y + (m.b - 0.5f) * height * (1f - pull);
                float tail = angle - 0.15f;
                int col = tint(m.d, fade * (1f - pull * 0.5f));
                line(x, py, z, MathHelper.cos(tail) * (reach + 0.14f), py, MathHelper.sin(tail) * (reach + 0.14f),
                        0.015f, col, tint(m.d, 0f));
                spark(x, py, z, 0.055f + 0.025f * m.c, col);
            }
        }
        float pop = MathHelper.clamp((p - 0.62f) / 0.38f, 0f, 1f);
        float flash = smooth(p / 0.08f) * (1f - smooth(pop));
        spark(0, y, 0, 0.16f + pull * 0.2f + pop * 0.5f, tint(0.35f, flash * 0.75f));
        if (pop > 0f) {
            float ringFade = smooth(pop * 12f) * (1f - pop) * (1f - pop);
            arc(0.1f + ease(pop) * 2f, y, 0.026f * (1f - pop), phase, MathHelper.TAU, tint(pop, ringFade));
            arc(0.08f + ease(pop) * 1.5f, y + 0.05f, 0.012f, -phase, MathHelper.TAU, tint(0.8f, ringFade * 0.5f));
        }
    }

    private void lightning(float p, float fade) {
        float strike = smooth(p / 0.025f) * (1f - smooth((p - 0.12f) / 0.25f));
        strike *= 0.7f + 0.3f * MathHelper.cos(p * 65f);
        if (strike > 0.005f) {
            float x = 0, y = 0.12f, z = 0;
            for (int i = 1; i <= 14; i++) {
                float step = i / 14f;
                float nx = MathHelper.sin(phase + i * 7.3f) * (0.12f + step * 0.5f);
                float nz = MathHelper.cos(phase + i * 4.7f) * (0.12f + step * 0.5f);
                float ny = step * (height + 4f);
                bolt(x, y, z, nx, ny, nz, strike * (1f - step * 0.45f));
                if (i == 4 || i == 8) {
                    float bx = nx + MathHelper.sin(phase + i) * 0.8f;
                    float bz = nz + MathHelper.cos(phase + i) * 0.8f;
                    bolt(nx, ny, nz, bx, ny - 0.65f, bz, strike * 0.45f);
                    bolt(bx, ny - 0.65f, bz, bx * 1.3f, ny - 1.3f, bz * 1.3f, strike * 0.2f);
                }
                x = nx; y = ny; z = nz;
            }
            spark(0, 0.2f, 0, 0.7f, tint(0.1f, strike * 0.65f));
        }
        wave(p, 2.1f, 0.9f);
        scatter(p, fade, false);
    }

    private void bolt(float x, float y, float z, float nx, float ny, float nz, float alpha) {
        line(x, y, z, nx, ny, nz, 0.075f, tint(0f, alpha * 0.25f), tint(0.25f, alpha * 0.25f));
        line(x, y, z, nx, ny, nz, 0.019f, light(alpha * 1.3f), light(alpha * 1.2f));
    }

    private void shatter(float p, float fade) {
        wave(p, 1.8f, 0.6f);
        scatter(p, fade, true);
        spark(0, height * 0.5f, 0, 0.55f + p * 0.8f, tint(0.15f, fade * (1f - smooth(p * 4f)) * 0.5f));
    }

    private void scatter(float p, float fade, boolean shards) {
        float travel = ease(p);
        for (Mote m : motes) {
            float reach = radius * m.b + travel * (0.8f + m.c * 1.8f);
            float x = MathHelper.cos(m.angle) * reach, z = MathHelper.sin(m.angle) * reach;
            float y = m.a * height + (1f + m.b * 1.6f) * p - 3.8f * p * p;
            float size = (0.04f + m.d * 0.055f) * (1f - smooth((p - 0.65f) / 0.35f));
            if (Float.isFinite(floor)) y = Math.max(floor + (shards ? size * 1.9f : 0.05f), y);
            int col = tint(m.c, fade * 0.85f);
            if (shards) shard(x, y, z, size, m.angle + p * (3f + m.d * 5f), col);
            else fleck(x, y, z, size * 0.45f, m.angle, col);
            float tail = Math.max(0f, reach - 0.12f);
            line(x, y, z, MathHelper.cos(m.angle) * tail, y + 0.08f, MathHelper.sin(m.angle) * tail,
                    0.008f, tint(m.c, fade * 0.6f), tint(m.c, 0f));
            spark(x, y, z, size * (shards ? 1.6f : 2.2f), tint(m.c, fade * 0.45f));
        }
    }

    private void wave(float p, float reach, float alpha) {
        if (!Float.isFinite(floor)) return;
        for (int i = 0; i < 2; i++) {
            float t = MathHelper.clamp(p * 1.65f - i * 0.12f, 0f, 1f);
            if (t <= 0f || t >= 1f) continue;
            float a = smooth(t * 10f) * (1f - t) * (1f - t) * alpha;
            float r = 0.08f + ease(t) * reach * (i == 0 ? 1f : 0.78f);
            arc(r, floor + i * 0.012f, 0.026f * (1f - t * 0.7f), phase, MathHelper.TAU, tint(i * 0.7f, a));
            arc(r, floor + i * 0.012f, 0.10f * (1f - t * 0.5f), phase, MathHelper.TAU, tint(i * 0.7f, a * 0.12f));
        }
    }

    private void arc(float radius, float y, float width, float angle, float sweep, int color) {
        if (glow || (color >>> 24) <= 1 || width <= 0f) return;
        int count = Math.max(8, (int) (56 * sweep / MathHelper.TAU));
        float inner = Math.max(0f, radius - width), outer = radius + width;
        for (int i = 0; i < count; i++) {
            float a = angle + sweep * i / count;
            float b = angle + sweep * (i + 1) / count;
            int c = sweep < 6f ? alpha(color, (float) Math.sin(Math.PI * (i + 0.5) / count)) : color;
            vertex(MathHelper.cos(a) * inner, y, MathHelper.sin(a) * inner, c);
            vertex(MathHelper.cos(a) * outer, y, MathHelper.sin(a) * outer, c);
            vertex(MathHelper.cos(b) * outer, y, MathHelper.sin(b) * outer, c);
            vertex(MathHelper.cos(b) * inner, y, MathHelper.sin(b) * inner, c);
        }
    }

    private void line(float x, float y, float z, float nx, float ny, float nz, float width, int start, int end) {
        if (glow || ((start | end) >>> 24) <= 1) return;
        float dx = nx - x, dy = ny - y, dz = nz - z;
        float sx = dy * view.z - dz * view.y;
        float sy = dz * view.x - dx * view.z;
        float sz = dx * view.y - dy * view.x;
        float len = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (len < 0.0001f) {
            sx = right.x * width; sy = right.y * width; sz = right.z * width;
        } else {
            sx *= width / len; sy *= width / len; sz *= width / len;
        }
        vertex(x - sx, y - sy, z - sz, start);
        vertex(x + sx, y + sy, z + sz, start);
        vertex(nx + sx, ny + sy, nz + sz, end);
        vertex(nx - sx, ny - sy, nz - sz, end);
    }

    private void fleck(float x, float y, float z, float size, float angle, int color) {
        if (glow || (color >>> 24) <= 1 || size <= 0f) return;
        float c = MathHelper.cos(angle) * size, s = MathHelper.sin(angle) * size;
        float rx = right.x * c + up.x * s, ry = right.y * c + up.y * s, rz = right.z * c + up.z * s;
        float ux = up.x * c - right.x * s, uy = up.y * c - right.y * s, uz = up.z * c - right.z * s;
        vertex(x + ux, y + uy, z + uz, color);
        vertex(x + rx, y + ry, z + rz, color);
        vertex(x - ux, y - uy, z - uz, color);
        vertex(x - rx, y - ry, z - rz, color);
    }

    private void shard(float x, float y, float z, float size, float angle, int color) {
        if (glow || (color >>> 24) <= 1 || size <= 0f) return;
        face.set(space).translate(x, y, z).rotateXYZ(angle, angle * 0.7f, angle * 0.3f).scale(size);
        for (int i = 0; i < 4; i++) {
            float a = i * MathHelper.HALF_PI, b = (i + 1) * MathHelper.HALF_PI;
            float ax = MathHelper.cos(a), az = MathHelper.sin(a) * 0.4f;
            float bx = MathHelper.cos(b), bz = MathHelper.sin(b) * 0.4f;
            for (int side = -1; side <= 1; side += 2) {
                int c = alpha(color, side == 1 ? 1f : 0.45f);
                out.vertex(face, 0, side * 1.8f, 0).color(c);
                out.vertex(face, ax, 0, az).color(c);
                out.vertex(face, bx, 0, bz).color(c);
                out.vertex(face, 0, side * 1.8f, 0).color(c);
            }
        }
    }

    private void spark(float x, float y, float z, float size, int color) {
        if (!glow || (color >>> 24) <= 1 || size <= 0f) return;
        face.set(space).translate(x, y, z).rotate(rotation);
        out.vertex(face, -size, -size, 0).texture(0, 0).color(color);
        out.vertex(face, -size, size, 0).texture(0, 1).color(color);
        out.vertex(face, size, size, 0).texture(1, 1).color(color);
        out.vertex(face, size, -size, 0).texture(1, 0).color(color);
    }

    private void vertex(float x, float y, float z, int color) {
        out.vertex(space, x, y, z).color(color);
    }

    private int tint(float t, float opacity) {
        return alpha(mix(primary, secondary, t), opacity * brightness);
    }

    private int light(float opacity) {
        return alpha(mix(primary, (primary & 0xFF000000) | 0xFFFFFF, 0.78f), opacity * brightness);
    }

    private static int mix(int a, int b, float t) {
        int result = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int ca = a >>> shift & 255, cb = b >>> shift & 255;
            result |= Math.round(ca + (cb - ca) * t) << shift;
        }
        return result;
    }

    private static int alpha(int color, float alpha) {
        return (color & 0xFFFFFF) | (Math.round((color >>> 24) * MathHelper.clamp(alpha, 0f, 1f)) << 24);
    }

    private static float smooth(float t) {
        t = MathHelper.clamp(t, 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static float ease(float t) {
        float inv = 1f - t;
        return 1f - inv * inv * inv;
    }

    private enum Style { DISSOLVE, ASCEND, IMPLODE, LIGHTNING, SHATTER, ASH }

    private record Mote(float angle, float a, float b, float c, float d) {}
}
