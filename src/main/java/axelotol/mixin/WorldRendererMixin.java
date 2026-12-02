package axelotol.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gl.DynamicUniforms;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.chunk.ChunkBuilder;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.BlockPos;
import org.joml.Matrix4fc;
import axelotol.modules.impl.cosmetics.Pets;
import axelotol.modules.impl.render.ChunkAnimator;
import axelotol.modules.impl.render.NoRender;
import axelotol.modules.impl.render.Optimizer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WorldRenderer.class)
public class WorldRendererMixin {
    @Inject(method = "fillEntityRenderStates", at = @At("TAIL"))
    private void collectPets(Camera camera, Frustum frustum, RenderTickCounter ticks, WorldRenderState state, CallbackInfo callback) {
        Pets pets = Pets.getInstance();
        if (pets != null) pets.capture(frustum, ticks.getTickProgress(false));
    }

    @Inject(method = "pushEntityRenders", at = @At("TAIL"))
    private void renderPets(MatrixStack stack, WorldRenderState state, OrderedRenderCommandQueue queue, CallbackInfo callback) {
        Pets pets = Pets.getInstance();
        if (pets != null) pets.render(stack, queue, state.cameraRenderState.pos);
    }

    @Inject(method = "hasBlindnessOrDarkness", at = @At("HEAD"), cancellable = true)
    private void onHasBlindnessOrDarkness(Camera camera, CallbackInfoReturnable<Boolean> cir) {
        if (!(camera.getFocusedEntity() instanceof LivingEntity entity)) return;
        boolean blind = entity.hasStatusEffect(StatusEffects.BLINDNESS);
        boolean dark = entity.hasStatusEffect(StatusEffects.DARKNESS);
        if ((blind || dark) && (!blind || NoRender.on("Плохие эффекты")) && (!dark || NoRender.on("Темнота"))) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "renderBlockDamage", at = @At("HEAD"), cancellable = true)
    private void onRenderBlockDamage(MatrixStack matrices, VertexConsumerProvider.Immediate vertexConsumers,
                                     WorldRenderState renderState, CallbackInfo ci) {
        if (Optimizer.removeDamage) {
            ci.cancel();
        }
    }

    @WrapOperation(
            method = "renderBlockLayers",
            at = @At(
                    value = "NEW",
                    target = "(Lorg/joml/Matrix4fc;IIIFII)Lnet/minecraft/client/gl/DynamicUniforms$ChunkSectionsValue;"
            )
    )
    private DynamicUniforms.ChunkSectionsValue axelotolAnimateChunkSection(
            Matrix4fc modelView, int x, int y, int z, float visibility, int atlasWidth, int atlasHeight,
            Operation<DynamicUniforms.ChunkSectionsValue> original,
            @Local ChunkBuilder.BuiltChunk builtChunk,
            @Local(argsOnly = true, ordinal = 0) double camX,
            @Local(argsOnly = true, ordinal = 1) double camY,
            @Local(argsOnly = true, ordinal = 2) double camZ
    ) {
        ChunkAnimator anim = ChunkAnimator.getInstance();
        Matrix4fc finalMatrix = anim != null && anim.isState()
                ? anim.transformChunkMatrix(modelView, builtChunk.getSectionPos(), builtChunk.getOrigin(), camX, camY, camZ)
                : modelView;
        return original.call(finalMatrix, x, y, z, visibility, atlasWidth, atlasHeight);
    }
}
