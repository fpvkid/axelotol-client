package axelotol.mixin;

import axelotol.modules.impl.render.ChunkAnimator;
import net.vulkanmod.render.chunk.buffer.DrawBuffers;
import org.joml.Vector3i;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = DrawBuffers.class, remap = false)
public class VulkanDrawBuffersMixin {
    @Shadow
    @Final
    private Vector3i origin;

    @Shadow
    long latestBuildTime;

    @Unique
    private double[] axelotolLastOffset;

    @ModifyVariable(method = "updateChunkAreaOrigin", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private double axelotolOffsetX(double camX) {
        ChunkAnimator anim = ChunkAnimator.getInstance();
        if (anim == null || !anim.isState() || origin == null) {
            axelotolLastOffset = null;
            return camX;
        }
        axelotolLastOffset = anim.computeOffset(origin.x, origin.y, origin.z, latestBuildTime, camX, 0.0, camX);
        return axelotolLastOffset != null ? camX - axelotolLastOffset[0] : camX;
    }

    @ModifyVariable(method = "updateChunkAreaOrigin", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private double axelotolOffsetY(double camY) {
        return axelotolLastOffset != null ? camY - axelotolLastOffset[1] : camY;
    }

    @ModifyVariable(method = "updateChunkAreaOrigin", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private double axelotolOffsetZ(double camZ) {
        return axelotolLastOffset != null ? camZ - axelotolLastOffset[2] : camZ;
    }
}
