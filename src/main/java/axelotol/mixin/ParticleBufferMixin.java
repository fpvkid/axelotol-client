package axelotol.mixin;

import com.mojang.blaze3d.vertex.VertexFormat;
import java.nio.ByteOrder;
import java.util.Objects;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.math.ColorHelper;
import axelotol.util.render.ParticleVertices;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import static org.joml.Math.fma;

@Mixin(BufferBuilder.class)
public abstract class ParticleBufferMixin implements ParticleVertices {
    @Unique private static final boolean AXELOTOL_LITTLE_ENDIAN = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN;
    @Shadow @Final private BufferAllocator allocator;
    @Shadow @Final private VertexFormat vertexFormat;
    @Shadow @Final private VertexFormat.DrawMode drawMode;
    @Shadow private long vertexPointer;
    @Shadow private int vertexCount;
    @Shadow private int currentMask;
    @Shadow private void ensureBuilding() { throw new AssertionError(); }
    @Shadow private void endVertex() { throw new AssertionError(); }

    @Override
    public boolean axelotol$particles(float[] quads, int[] copies, Matrix4f matrix, int color) {
        if (vertexFormat != VertexFormats.POSITION_TEXTURE_COLOR || drawMode != VertexFormat.DrawMode.QUADS) return false;
        if (quads.length % 20 != 0) throw new IllegalArgumentException("Incomplete particle quad");
        int count = quads.length / 5;
        if (copies.length != count) throw new IllegalArgumentException("Invalid particle copies");
        if (count == 0) return true;
        ensureBuilding();
        endVertex();
        if (count > 16777215 - vertexCount) throw new IllegalStateException("Too many particle vertices");
        Objects.requireNonNull(matrix);
        float m00 = matrix.m00(), m10 = matrix.m10(), m20 = matrix.m20(), m30 = matrix.m30();
        float m01 = matrix.m01(), m11 = matrix.m11(), m21 = matrix.m21(), m31 = matrix.m31();
        float m02 = matrix.m02(), m12 = matrix.m12(), m22 = matrix.m22(), m32 = matrix.m32();
        int rgba = ColorHelper.toAbgr(color);
        if (!AXELOTOL_LITTLE_ENDIAN) rgba = Integer.reverseBytes(rgba);
        long ptr = allocator.allocate(count * 24);
        vertexCount += count;
        vertexPointer = ptr + (count - 1L) * 24;
        currentMask = 0;
        for (int vertex = 0, i = 0; vertex < count; vertex++, i += 5, ptr += 24) {
            int copy = copies[vertex];
            if (copy > 0 && copy <= vertex) {
                long source = ptr - copy * 24L;
                MemoryUtil.memPutLong(ptr, MemoryUtil.memGetLong(source));
                MemoryUtil.memPutInt(ptr + 8, MemoryUtil.memGetInt(source + 8));
            } else {
                float x = quads[i], y = quads[i + 1], z = quads[i + 2];
                MemoryUtil.memPutFloat(ptr, fma(m00, x, fma(m10, y, fma(m20, z, m30))));
                MemoryUtil.memPutFloat(ptr + 4, fma(m01, x, fma(m11, y, fma(m21, z, m31))));
                MemoryUtil.memPutFloat(ptr + 8, fma(m02, x, fma(m12, y, fma(m22, z, m32))));
            }
            MemoryUtil.memPutFloat(ptr + 12, quads[i + 3]);
            MemoryUtil.memPutFloat(ptr + 16, quads[i + 4]);
            MemoryUtil.memPutInt(ptr + 20, rgba);
        }
        return true;
    }
}
