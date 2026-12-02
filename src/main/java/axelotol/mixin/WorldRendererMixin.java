package axelotol.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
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
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WorldRenderer.class)
public class WorldRendererMixin {
    @Unique
    private ChunkBuilder.BuiltChunk axelotolLastBuiltChunk;
    @Unique
    private double axelotolCamX, axelotolCamY, axelotolCamZ;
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

    @Inject(method = "renderBlockLayers", at = @At("HEAD"))
    private void axelotolCaptureCamera(Matrix4fc matrix, double camX, double camY, double camZ,
                                      CallbackInfoReturnable<?> cir) {
        this.axelotolCamX = camX;
        this.axelotolCamY = camY;
        this.axelotolCamZ = camZ;
        this.axelotolLastBuiltChunk = null;
    }

    @WrapOperation(
            method = "renderBlockLayers",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/chunk/ChunkBuilder$BuiltChunk;getOrigin()Lnet/minecraft/util/math/BlockPos;"
            )
    )
    private BlockPos axelotolCaptureBuiltChunk(ChunkBuilder.BuiltChunk instance, Operation<BlockPos> original) {
        this.axelotolLastBuiltChunk = instance;
        return original.call(instance);
    }

    @ModifyArg(
            method = "renderBlockLayers",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gl/DynamicUniforms$ChunkSectionsValue;<init>(Lorg/joml/Matrix4fc;IIIFII)V"
            ),
            index = 0
    )
    private Matrix4fc axelotolAnimateChunkSection(Matrix4fc modelView) {
        ChunkAnimator anim = ChunkAnimator.getInstance();
        if (anim != null && anim.isState() && axelotolLastBuiltChunk != null) {
            return anim.transformChunkMatrix(
                    modelView,
                    axelotolLastBuiltChunk.getSectionPos(),
                    axelotolLastBuiltChunk.getOrigin(),
                    axelotolCamX, axelotolCamY, axelotolCamZ
            );
        }
        return modelView;
    }
}
