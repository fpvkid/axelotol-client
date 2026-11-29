package axelotol.util.math;

import lombok.experimental.UtilityClass;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.FrustumIntersection;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4d;
import org.joml.Vector4f;
import axelotol.util.render.pipeline.ClipSpace;
import axelotol.util.IMinecraft;
import axelotol.util.render.Render2D;
import axelotol.util.render.Render3D;

@UtilityClass
public class Projection implements IMinecraft {

    private static final int[] EDGES = {
            0, 1, 0, 2, 1, 3, 2, 3,
            4, 5, 4, 6, 5, 7, 6, 7,
            0, 4, 1, 5, 2, 6, 3, 7
    };

    private static final Matrix4d WORLD_SPACE = new Matrix4d();
    private static final Matrix4d COMBINED = new Matrix4d();
    private static final Matrix4f CLIP_MAT = new Matrix4f();
    private static final Matrix4f PROJECTION = new Matrix4f();
    private static final FrustumIntersection FRUSTUM = new FrustumIntersection();
    private static final int[] VIEWPORT = new int[4];
    private static final double[] CLIP = new double[32];
    private static final Vector4d SCRATCH = new Vector4d();
    private static final Vector4f SCREEN_IN = new Vector4f();
    private static final Vector3f SCREEN_OUT = new Vector3f();

    private static int frameId;
    private static int cachedFrame = -1;
    private static double camX, camY, camZ;
    private static double displayHeight, scale, screenW, screenH;
    private static double screenX, screenY;
    private static boolean frameValid;

    public void newFrame() {
        frameId++;
    }

    private boolean prepareFrame() {
        if (cachedFrame == frameId) return frameValid;
        cachedFrame = frameId;
        frameValid = false;

        Camera camera = mc.getEntityRenderDispatcher().camera;
        if (camera == null) return false;

        Vec3d cameraPos = camera.getCameraPos();
        camX = cameraPos.x;
        camY = cameraPos.y;
        camZ = cameraPos.z;

        load(WORLD_SPACE, Render3D.lastWorldSpaceMatrix);
        PROJECTION.set(Render3D.lastProjMat);
        ClipSpace.toOpenGlDepth(PROJECTION);
        load(COMBINED, PROJECTION);
        COMBINED.mul(WORLD_SPACE);
        CLIP_MAT.set(PROJECTION).mul(Render3D.lastWorldSpaceMatrix);
        FRUSTUM.set(CLIP_MAT, true);

        VIEWPORT[0] = 0;
        VIEWPORT[1] = 0;
        VIEWPORT[2] = mc.getWindow().getFramebufferWidth();
        VIEWPORT[3] = mc.getWindow().getFramebufferHeight();
        displayHeight = mc.getWindow().getFramebufferHeight();
        scale = Render2D.getFixedGuiScale();
        screenW = Render2D.getFixedScaledWidth();
        screenH = Render2D.getFixedScaledHeight();

        frameValid = true;
        return true;
    }

    private void load(Matrix4d target, Matrix4f source) {
        target.m00(source.m00()).m01(source.m01()).m02(source.m02()).m03(source.m03());
        target.m10(source.m10()).m11(source.m11()).m12(source.m12()).m13(source.m13());
        target.m20(source.m20()).m21(source.m21()).m22(source.m22()).m23(source.m23());
        target.m30(source.m30()).m31(source.m31()).m32(source.m32()).m33(source.m33());
    }

    public Vec3d worldSpaceToScreenSpace(Vec3d pos) {
        if (!prepareFrame()) return Vec3d.ZERO;

        SCREEN_IN.set((float) (pos.x - camX), (float) (pos.y - camY), (float) (pos.z - camZ), 1.0F);
        SCREEN_IN.mul(Render3D.lastWorldSpaceMatrix);
        PROJECTION.project(SCREEN_IN.x, SCREEN_IN.y, SCREEN_IN.z, VIEWPORT, SCREEN_OUT);

        double invScale = 1.0 / scale;
        return new Vec3d(SCREEN_OUT.x * invScale, (displayHeight - SCREEN_OUT.y) * invScale, SCREEN_OUT.z);
    }

    public Vector4d getVector4D(Entity ent, float tickDelta, Vector4d out) {
        if (ent == null || !prepareFrame()) return null;

        Vec3d interp = ent.getLerpedPos(tickDelta);
        Box bounds = ent.getBoundingBox().offset(interp.x - ent.getX(), interp.y - ent.getY(), interp.z - ent.getZ());
        if (bounds.contains(camX, camY, camZ)) return null;
        double minWX = bounds.minX, maxWX = bounds.maxX;
        double minWY = bounds.minY, maxWY = bounds.maxY;
        double minWZ = bounds.minZ, maxWZ = bounds.maxZ;
        if (!inFrustum(minWX, minWY, minWZ, maxWX, maxWY, maxWZ)) return null;

        fillCorner(0, minWX, minWY, minWZ);
        fillCorner(1, minWX, minWY, maxWZ);
        fillCorner(2, maxWX, minWY, minWZ);
        fillCorner(3, maxWX, minWY, maxWZ);
        fillCorner(4, minWX, maxWY, minWZ);
        fillCorner(5, minWX, maxWY, maxWZ);
        fillCorner(6, maxWX, maxWY, minWZ);
        fillCorner(7, maxWX, maxWY, maxWZ);

        double minX = Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        int visibleCount = 0;

        for (int i = 0; i < 8; i++) {
            int c = i * 4;
            if (CLIP[c + 2] + CLIP[c + 3] < 0.0 || CLIP[c + 3] <= 1e-6) continue;
            visibleCount++;
            project(CLIP[c], CLIP[c + 1], CLIP[c + 3]);
            minX = Math.min(minX, screenX);
            minY = Math.min(minY, screenY);
            maxX = Math.max(maxX, screenX);
            maxY = Math.max(maxY, screenY);
        }

        for (int e = 0; e < EDGES.length; e += 2) {
            int a = EDGES[e] * 4;
            int b = EDGES[e + 1] * 4;
            double nearA = CLIP[a + 2] + CLIP[a + 3];
            double nearB = CLIP[b + 2] + CLIP[b + 3];
            if ((nearA >= 0.0) == (nearB >= 0.0)) continue;
            double t = nearA / (nearA - nearB);
            double w = CLIP[a + 3] + t * (CLIP[b + 3] - CLIP[a + 3]);
            if (w <= 1e-6) continue;
            project(CLIP[a] + t * (CLIP[b] - CLIP[a]),
                    CLIP[a + 1] + t * (CLIP[b + 1] - CLIP[a + 1]), w);

            minX = Math.min(minX, screenX);
            minY = Math.min(minY, screenY);
            maxX = Math.max(maxX, screenX);
            maxY = Math.max(maxY, screenY);
        }

        if (visibleCount == 0 && minX == Double.MAX_VALUE) return null;
        if (maxX < 0 || minX > screenW || maxY < 0 || minY > screenH) return null;
        minX = Math.max(-screenW, minX);
        minY = Math.max(-screenH, minY);
        maxX = Math.min(screenW * 2, maxX);
        maxY = Math.min(screenH * 2, maxY);

        return out.set(minX, minY, maxX, maxY);
    }

    private void fillCorner(int index, double x, double y, double z) {
        double dx = x - camX, dy = y - camY, dz = z - camZ;
        SCRATCH.set(dx, dy, dz, 1.0);
        COMBINED.transform(SCRATCH);
        int c = index * 4;
        CLIP[c] = SCRATCH.x;
        CLIP[c + 1] = SCRATCH.y;
        CLIP[c + 2] = SCRATCH.z;
        CLIP[c + 3] = SCRATCH.w;
    }

    private void project(double clipX, double clipY, double w) {
        double invW = 1.0 / w;
        screenX = (VIEWPORT[0] + (clipX * invW * 0.5 + 0.5) * VIEWPORT[2]) / scale;
        screenY = (displayHeight - VIEWPORT[1] - (clipY * invW * 0.5 + 0.5) * VIEWPORT[3]) / scale;
    }

    public boolean inFrustum(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        if (!prepareFrame()) return true;
        return FRUSTUM.testAab(
                (float) (minX - camX), (float) (minY - camY), (float) (minZ - camZ),
                (float) (maxX - camX), (float) (maxY - camY), (float) (maxZ - camZ));
    }

    public boolean sphereInFrustum(double x, double y, double z, float radius) {
        if (!prepareFrame()) return true;
        return FRUSTUM.testSphere((float) (x - camX), (float) (y - camY), (float) (z - camZ), radius);
    }

    public boolean cantSee(Vector4d vec) {
        if (vec == null) return true;
        if (!prepareFrame()) return true;

        if (Double.isNaN(vec.x) || Double.isNaN(vec.y) || Double.isNaN(vec.z) || Double.isNaN(vec.w)) return true;
        if (Double.isInfinite(vec.x) || Double.isInfinite(vec.y) || Double.isInfinite(vec.z) || Double.isInfinite(vec.w)) return true;

        if (vec.z < -100 || vec.x > screenW + 100) return true;
        if (vec.w < -100 || vec.y > screenH + 100) return true;

        return false;
    }

    public double centerX(Vector4d vec) {
        return vec.x + (vec.z - vec.x) / 2;
    }

    public boolean isInFrontOfCamera(Vec3d worldPos) {
        if (worldPos == null) return false;
        return isInFrontOfCamera(worldPos.x, worldPos.y, worldPos.z);
    }

    public boolean isInFrontOfCamera(double x, double y, double z) {
        Camera camera = mc.gameRenderer.getCamera();
        if (camera == null || !camera.isReady()) return false;

        Vec3d cameraPos = camera.getCameraPos();
        double toPointX = x - cameraPos.x;
        double toPointY = y - cameraPos.y;
        double toPointZ = z - cameraPos.z;

        double yaw = camera.getYaw();
        double pitch = camera.getPitch();

        double yawRad = Math.toRadians(yaw);
        double pitchRad = Math.toRadians(pitch);

        double cosPitch = Math.cos(pitchRad);
        double lookX = -Math.sin(yawRad) * cosPitch;
        double lookY = -Math.sin(pitchRad);
        double lookZ = Math.cos(yawRad) * cosPitch;

        double dot = lookX * toPointX + lookY * toPointY + lookZ * toPointZ;

        return dot > -10.0;
    }
}
