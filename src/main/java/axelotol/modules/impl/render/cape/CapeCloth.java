package axelotol.modules.impl.render.cape;

import java.util.ArrayList;
import java.util.List;

public final class CapeCloth {
    public static final int ROWS = 16, COLS = 8, STRIDE = COLS + 1, POINTS = (ROWS + 1) * STRIDE;
    private static final float LENGTH = 1f, WIDTH = 10f / 16f, ROW = LENGTH / ROWS, COL = WIDTH / COLS;
    private static final float STEP = 1f / 120f;
    private static final Link[] LINKS = createLinks();
    private final float[] px = new float[POINTS], py = new float[POINTS], pz = new float[POINTS];
    private final float[] ox = new float[POINTS], oy = new float[POINTS], oz = new float[POINTS];
    private final float[] prevX = new float[POINTS], prevY = new float[POINTS], prevZ = new float[POINTS];
    final float[] lx = new float[POINTS], ly = new float[POINTS], lz = new float[POINTS];
    final float[] nx = new float[POINTS], ny = new float[POINTS], nz = new float[POINTS];
    private final float seed;
    private double acc;
    private float clock, wet, crouch, legR, legL, vx, vy, vz, turn;
    private float targetX, targetY, targetZ, targetTurn, targetR, targetL;
    private boolean water, sneak;

    private record Link(int a, int b, float rest, float k, float wa, float wb) {}

    public CapeCloth(int id) {
        seed = Math.floorMod(id, 617) * 0.618034f;
        reset();
    }

    public void reset() {
        acc = 0;
        clock = wet = crouch = legR = legL = vx = vy = vz = turn = 0f;
        for (int r = 0; r <= ROWS; r++) {
            float t = (float) r / ROWS;
            for (int c = 0; c <= COLS; c++) {
                int i = r * STRIDE + c;
                px[i] = ox[i] = prevX[i] = lx[i] = ((float) c / COLS - 0.5f) * WIDTH;
                py[i] = oy[i] = prevY[i] = ly[i] = t * LENGTH;
                pz[i] = oz[i] = prevZ[i] = lz[i] = t * 0.045f;
            }
        }
        normals();
    }

    public void update(float dt, float x, float y, float z, float yaw, float phase, float stride, boolean sneaking, boolean inWater) {
        if (!Float.isFinite(dt) || dt < 0 || dt > 0.25f) {
            reset();
            return;
        }
        targetX = clamp(x, -18f, 18f);
        targetY = clamp(y, -18f, 18f);
        targetZ = clamp(z, -18f, 18f);
        targetTurn = clamp(yaw, -10f, 10f);
        targetR = Math.max(0f, (float) Math.cos(phase * 0.6662f)) * clamp(stride, 0f, 1f);
        targetL = Math.max(0f, -(float) Math.cos(phase * 0.6662f)) * clamp(stride, 0f, 1f);
        sneak = sneaking;
        water = inWater;
        acc += dt;
        while (acc + 1e-8 >= STEP) {
            step();
            acc = Math.max(0, acc - STEP);
        }
        float alpha = clamp((float) (acc / STEP), 0f, 1f);
        for (int i = 0; i < POINTS; i++) {
            lx[i] = prevX[i] + (px[i] - prevX[i]) * alpha;
            ly[i] = prevY[i] + (py[i] - prevY[i]) * alpha;
            lz[i] = prevZ[i] + (pz[i] - prevZ[i]) * alpha;
        }
        normals();
    }

    public float crouch() {
        return crouch;
    }

    private static Link[] createLinks() {
        List<Link> out = new ArrayList<>();
        float diag = (float) Math.hypot(ROW, COL);
        for (int r = 0; r <= ROWS; r++) for (int c = 0; c <= COLS; c++) {
            int i = r * STRIDE + c;
            float wa = r == 0 ? 0f : 0.35f, wb = r == 0 ? 1f : 0.65f;
            if (r < ROWS) out.add(new Link(i, i + STRIDE, ROW, 1f, wa, wb));
            if (c < COLS && r > 0) out.add(new Link(i, i + 1, COL, 1f, 0.5f, 0.5f));
            if (r < ROWS && c < COLS) {
                out.add(new Link(i, i + STRIDE + 1, diag, 0.72f, wa, wb));
                out.add(new Link(i + 1, i + STRIDE, diag, 0.72f, wa, wb));
            }
            if (r < ROWS - 1) out.add(new Link(i, i + 2 * STRIDE, ROW * 2f, 0.3f, wa, wb));
            if (c < COLS - 1 && r > 0) out.add(new Link(i, i + 2, COL * 2f, 0.24f, 0.5f, 0.5f));
        }
        return out.toArray(Link[]::new);
    }

    private void step() {
        System.arraycopy(px, 0, prevX, 0, POINTS);
        System.arraycopy(py, 0, prevY, 0, POINTS);
        System.arraycopy(pz, 0, prevZ, 0, POINTS);
        clock += STEP;
        float blend = 1f - (float) Math.exp(-14f * STEP);
        float ax = (targetX - vx) * blend / STEP;
        float ay = (targetY - vy) * blend / STEP;
        float az = (targetZ - vz) * blend / STEP;
        vx += ax * STEP;
        vy += ay * STEP;
        vz += az * STEP;
        turn += (targetTurn - turn) * blend;
        crouch += ((sneak ? 1f : 0f) - crouch) * blend;
        wet += ((water ? 1f : 0f) - wet) * (1f - (float) Math.exp(-4f * STEP));
        legR += (targetR - legR) * blend;
        legL += (targetL - legL) * blend;
        ax = clamp(ax, -35f, 35f);
        ay = clamp(ay, -35f, 35f);
        az = clamp(az, -35f, 35f);
        float damp = (float) Math.exp(-(3.2f + wet * 6f) * STEP);
        float dtSq = STEP * STEP;
        float speed = (float) Math.hypot(vx, vz);
        float lift = Math.max(0f, -vz);
        float air = 1f - wet * 0.65f;
        float pressure = (0.7f + crouch * 1.2f + lift * Math.min(lift, 6f) * 0.65f) * air;
        float flutter = (0.08f + Math.min(speed, 8f) * 0.22f) * air;
        for (int r = 1; r <= ROWS; r++) {
            float t = (float) r / ROWS, flex = t * (0.4f + 0.6f * t);
            for (int c = 0; c <= COLS; c++) {
                int i = r * STRIDE + c;
                float dx = clamp((px[i] - ox[i]) * damp, -0.08f, 0.08f);
                float dy = clamp((py[i] - oy[i]) * damp, -0.08f, 0.08f);
                float dz = clamp((pz[i] - oz[i]) * damp, -0.08f, 0.08f);
                ox[i] = px[i];
                oy[i] = py[i];
                oz[i] = pz[i];
                float ripple = (float) Math.sin(clock * (3f + speed * 0.65f) - t * 5f + c * 0.35f + seed) * flutter * flex;
                float fx = (-vx * 1.8f - ax * 0.65f - turn * (py[i] + pz[i]) * 1.4f) * flex;
                float fy = 15.5f * (1f - wet * 0.55f) - (vy * 1.2f + ay * 0.55f) * flex;
                float fz = pressure * (0.65f + t * 0.55f) - Math.max(0f, vz) * 1.5f * flex
                        - az * 0.8f * flex + turn * px[i] * 1.6f + ripple;
                px[i] += dx + fx * dtSq;
                py[i] += dy + fy * dtSq;
                pz[i] += dz + fz * dtSq;
            }
        }
        for (int it = 0; it < 10; it++) {
            for (Link link : LINKS) solve(link);
            collide(false);
        }
        collide(true);
    }

    private void solve(Link l) {
        int i = l.a, j = l.b;
        float dx = px[j] - px[i], dy = py[j] - py[i], dz = pz[j] - pz[i];
        float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d < 1e-6f) return;
        float diff = (d - l.rest) / d * l.k;
        px[i] += dx * diff * l.wa;
        py[i] += dy * diff * l.wa;
        pz[i] += dz * diff * l.wa;
        px[j] -= dx * diff * l.wb;
        py[j] -= dy * diff * l.wb;
        pz[j] -= dz * diff * l.wb;
    }

    private void collide(boolean friction) {
        for (int i = STRIDE; i < POINTS; i++) {
            float x = px[i], y = py[i];
            if (y < 0 || y > 1.15f || Math.abs(x) >= 0.36f) continue;
            float edge = clamp((0.36f - Math.abs(x)) / 0.09f, 0f, 1f);
            float leg = clamp((y - 0.4f) / 0.55f, 0f, 1f);
            float side = clamp(x / 0.12f + 0.5f, 0f, 1f);
            float floor = (0.012f + (legR + (legL - legR) * side) * 0.24f * leg * leg) * edge;
            if (pz[i] > floor + 0.0001f) continue;
            pz[i] = floor;
            if (friction) {
                oz[i] = Math.min(oz[i], floor);
                ox[i] += (px[i] - ox[i]) * 0.08f;
                oy[i] += (py[i] - oy[i]) * 0.04f;
            }
        }
    }

    private void normals() {
        for (int r = 0; r <= ROWS; r++) {
            int up = Math.max(r - 1, 0) * STRIDE, down = Math.min(r + 1, ROWS) * STRIDE;
            for (int c = 0; c <= COLS; c++) {
                int l = r * STRIDE + Math.max(c - 1, 0), rt = r * STRIDE + Math.min(c + 1, COLS);
                float rx = lx[down + c] - lx[up + c], ry = ly[down + c] - ly[up + c], rz = lz[down + c] - lz[up + c];
                float tx = lx[rt] - lx[l], ty = ly[rt] - ly[l], tz = lz[rt] - lz[l];
                float cx = ty * rz - tz * ry, cy = tz * rx - tx * rz, cz = tx * ry - ty * rx;
                float len = (float) Math.sqrt(cx * cx + cy * cy + cz * cz);
                int i = r * STRIDE + c;
                nx[i] = len < 1e-6f ? 0f : cx / len;
                ny[i] = len < 1e-6f ? 0f : cy / len;
                nz[i] = len < 1e-6f ? 1f : cz / len;
            }
        }
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
