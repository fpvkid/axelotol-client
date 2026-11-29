package axelotol.util.render.pipeline;

import org.joml.Matrix4f;

public final class ClipSpace {
    private ClipSpace() {}

    public static void toOpenGlDepth(Matrix4f matrix) {
        matrix.m02(2f * matrix.m02() - matrix.m03());
        matrix.m12(2f * matrix.m12() - matrix.m13());
        matrix.m22(2f * matrix.m22() - matrix.m23());
        matrix.m32(2f * matrix.m32() - matrix.m33());
    }
}
