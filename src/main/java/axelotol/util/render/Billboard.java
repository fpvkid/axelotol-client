package axelotol.util.render;

import org.joml.Matrix4f;

public final class Billboard {
    private static final float DEG = (float) (Math.PI / 180.0);
    private final Matrix4f rotation = new Matrix4f();
    private float yaw = Float.NaN, pitch = Float.NaN;

    public Matrix4f apply(Matrix4f base, float x, float y, float z, float yaw, float pitch, Matrix4f target) {
        if (this.yaw != yaw || this.pitch != pitch) {
            this.yaw = yaw;
            this.pitch = pitch;
            rotation.identity().rotateY(-yaw * DEG).rotateX(pitch * DEG);
        }
        return target.set(base).translate(x, y, z).mul(rotation);
    }
}
