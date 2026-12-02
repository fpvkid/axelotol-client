package axelotol.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.render.BufferBuilderStorage;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.ProjectionMatrix3;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.command.RenderDispatcher;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import axelotol.AxelotolClient;
import axelotol.screens.hud.Drag;
import axelotol.screens.hud.HudLayer;
import axelotol.events.api.EventManager;
import axelotol.events.impl.FovEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.impl.player.NoEntityTrace;
import axelotol.modules.impl.player.ItemScroller;
import axelotol.modules.impl.render.AuctionHelper;
import axelotol.modules.impl.render.NoRender;
import axelotol.screens.clickgui.ClickGui;
import axelotol.util.perf.Lag;
import axelotol.util.render.Render3D;
import axelotol.util.render.Render2D;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {

    @Shadow
    @Final
    private MinecraftClient client;

    @Shadow
    @Final
    private Camera camera;

    @Shadow
    @Final
    GuiRenderState guiState;

    @Shadow
    @Final
    private GuiRenderer guiRenderer;

    @Shadow
    @Final
    private FogRenderer fogRenderer;

    @Shadow
    @Final
    private ProjectionMatrix3 hudProjectionMatrix;

    @Shadow
    @Final
    private RenderDispatcher entityRenderDispatcher;

    @Shadow
    @Final
    private BufferBuilderStorage buffers;

    @Shadow
    private void renderHand(float tickProgress, boolean sleeping, Matrix4f positionMatrix) {}

    @Unique
    private static final java.util.Map<Class<?>, Boolean> AXELOTOL$LOADING = new java.util.concurrent.ConcurrentHashMap<>();
    @Unique
    private static final MatrixStack AXELOTOL$BOB = new MatrixStack();
    @Unique
    private static final Matrix4f AXELOTOL$INVERT = new Matrix4f();
    @Unique
    private static final WorldRenderEvent AXELOTOL$WORLD = new WorldRenderEvent(null, 0f);
    @Unique
    private static final int WORLD = Lag.slot("World.render");

    @Shadow
    protected abstract void bobView(MatrixStack matrices, float tickDelta);

    @Shadow
    protected abstract void tiltViewWhenHurt(MatrixStack matrices, float tickDelta);

    @Shadow
    public abstract float getFov(Camera camera, float tickDelta, boolean changingFov);

    @Inject(method = "preloadPrograms", at = @At("RETURN"))
    private void preloadAxelotolPrograms(net.minecraft.resource.ResourceFactory factory, CallbackInfo ci) {
        axelotol.util.render.shader.ShaderPreload.run();
    }

    @Inject(method = "close", at = @At("RETURN"))
    private void onClose(CallbackInfo ci) {
        if (AxelotolClient.getInstance() != null && AxelotolClient.getInstance().getCore() != null && AxelotolClient.getInstance().getCore().getRenderCore() != null) {
            AxelotolClient.getInstance().getCore().getRenderCore().close();
            axelotol.util.render.Render2D.dropCore();
        }
    }

    @ModifyArg(method = "getBasicProjectionMatrix", at = @At(value = "INVOKE", target = "Lorg/joml/Matrix4f;perspective(FFFF)Lorg/joml/Matrix4f;"), index = 1)
    private float axelotol$modifyAspectRatio(float original) {
        if (axelotol.util.panic.SelfDestructGuard.isActive()) {
            return original;
        }
        axelotol.modules.impl.render.AspectRatio aspectRatio = axelotol.modules.impl.render.AspectRatio.getInstance();
        if (aspectRatio != null && aspectRatio.isState()) {
            return aspectRatio.getAspectRatio();
        }
        return original;
    }

    @ModifyExpressionValue(method = "getFov", at = @At(value = "INVOKE", target = "Ljava/lang/Integer;intValue()I", remap = false))
    private int hookGetFov(int original) {
        FovEvent event = new FovEvent();
        EventManager.callEvent(event);
        if (event.isCancelled()) return event.getFov();
        return original;
    }

    @Inject(method = "updateCrosshairTarget", at = @At("HEAD"), cancellable = true)
    private void updateCrosshairTargetHook(float tickProgress, CallbackInfo ci) {
        NoEntityTrace noEntityTrace = NoEntityTrace.getInstance();
        if (noEntityTrace != null && noEntityTrace.shouldIgnoreEntityTrace()) {
            Entity entity = this.client.getCameraEntity();
            if (entity != null && this.client.world != null && this.client.player != null) {
                double range = Math.max(
                        this.client.player.getBlockInteractionRange(),
                        this.client.player.getEntityInteractionRange()
                );
                this.client.crosshairTarget = entity.raycast(range, tickProgress, false);
                this.client.targetedEntity = null;
                ci.cancel();
            }
        }
    }

    @Inject(method = "renderWorld", at = @At(value = "INVOKE_STRING", target = "Lnet/minecraft/util/profiler/Profiler;swap(Ljava/lang/String;)V", args = {"ldc=hand"}), require = 0)
    public void hookWorldRender(RenderTickCounter tickCounter, CallbackInfo ci, @Local(ordinal = 0) Matrix4f projection, @Local(ordinal = 1) Matrix4f view, @Local(ordinal = 0) float tickDelta, @Local MatrixStack matrixStack) {
        if (axelotol.util.media.CaptureContext.isCleanPass()) return;
        if (client.world == null || client.player == null || matrixStack == null || projection == null || view == null) return;

        Render3D.lastProjMat.set(projection);
        Render3D.lastModMat.set(RenderSystem.getModelViewMatrix());
        Render3D.lastWorldSpaceMatrix.set(view);
        Render3D.lastViewMatrix.set(view);
        axelotol.util.math.Projection.newFrame();

        Render3D.setLastWorldSpaceEntry(matrixStack.peek());
        Render3D.setLastTickDelta(tickDelta);
        Render3D.setLastCameraPos(camera.getCameraPos());
        Render3D.lastCameraRotation.set(camera.getRotation());

        Matrix4fStack modelViewStack = RenderSystem.getModelViewStack();
        modelViewStack.pushMatrix().mul(view);

        AXELOTOL$BOB.push();
        try {
            tiltViewWhenHurt(AXELOTOL$BOB, camera.getLastTickProgress());
            if (client.options.getBobView().getValue()) {
                bobView(AXELOTOL$BOB, camera.getLastTickProgress());
            }
            modelViewStack.mul(AXELOTOL$BOB.peek().getPositionMatrix().invert(AXELOTOL$INVERT));
        } finally {
            AXELOTOL$BOB.pop();
        }

        long span = Lag.tick();
        AXELOTOL$WORLD.load(matrixStack, tickDelta);
        EventManager.callEvent(AXELOTOL$WORLD);
        Render3D.onWorldRender(AXELOTOL$WORLD);
        Lag.add(WORLD, span);

        modelViewStack.popMatrix();

        axelotol.util.render.shader.FrameGenRenderer.getInstance().onBeforeHand(
                client, projection, view, camera.getCameraPos(), camera.getRotation()
        );
    }

    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
    private void onTiltViewWhenHurt(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
        if (NoRender.on("Урон")) {
            ci.cancel();
        }
    }

    @ModifyExpressionValue(method = "renderWorld", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F", ordinal = 0))
    private float onNauseaDistortion(float original) {
        if (NoRender.on("Тошнота")) {
            return 0.0F;
        }
        return original;
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;renderWorld(Lnet/minecraft/client/render/RenderTickCounter;)V"))
    private void axelotol$wrapRenderWorld(GameRenderer instance, RenderTickCounter tickCounter, Operation<Void> original) {
        axelotol.util.render.shader.FrameGenRenderer.getInstance().wrapRenderWorld(
                this.client,
                tickCounter,
                () -> original.call(instance, tickCounter),
                () -> axelotol$renderNativeHand(tickCounter)
        );
        axelotol.util.render.shader.MotionBlurRenderer.getInstance().render(this.client);
        if (this.client != null && this.client.world != null) {
            axelotol.util.render.shader.AtmosphereRenderer.getInstance().capturePreviewIfNeeded(this.client.getFramebuffer());
        }
    }

    @Unique
    private void axelotol$renderNativeHand(RenderTickCounter tickCounter) {
        if (this.client == null || this.client.world == null || this.client.player == null) return;
        var fb = this.client.getFramebuffer();
        if (fb == null || fb.getDepthAttachment() == null) return;

        float tickDelta = tickCounter.getTickProgress(false);
        boolean sleeping = this.client.getCameraEntity() instanceof LivingEntity living && living.isSleeping();

        RenderSystem.setShaderFog(this.fogRenderer.getFogBuffer(FogRenderer.FogType.NONE));
        RenderSystem.setProjectionMatrix(
                this.hudProjectionMatrix.set(
                        this.client.getWindow().getFramebufferWidth(),
                        this.client.getWindow().getFramebufferHeight(),
                        this.getFov(this.camera, tickDelta, false)
                ),
                ProjectionType.PERSPECTIVE
        );
        RenderSystem.getDevice().createCommandEncoder().clearDepthTexture(fb.getDepthAttachment(), 1.0);
        this.renderHand(tickDelta, sleeping, axelotol.util.render.shader.FrameGenRenderer.getInstance().getLastViewMatrix());
        this.entityRenderDispatcher.render();
        this.buffers.getEntityVertexConsumers().draw();
        RenderSystem.setShaderFog(this.fogRenderer.getFogBuffer(FogRenderer.FogType.NONE));
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void afterGuiRender(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        if (axelotol.util.media.CaptureContext.isCleanPass()) return;
        Screen screen = client.currentScreen;
        if (isLoadingScreen(screen)) return;
        if (client.world == null || client.player == null) return;
        if (client.getOverlay() != null) return;

        guiState.clear();
        int mouseX = (int) client.mouse.getScaledX(client.getWindow());
        int mouseY = (int) client.mouse.getScaledY(client.getWindow());
        float tickDelta = tickCounter.getTickProgress(false);
        DrawContext context = new DrawContext(client, guiState, mouseX, mouseY);

        boolean flush = false;
        boolean clickGuiActive = ClickGui.isOpen() && ClickGui.INSTANCE.shouldRenderOverlay();

        if (screen == null) {
            Render2D.beginOverlay();
            int hx = (int) Math.round(Render2D.cursorFixedX());
            int hy = (int) Math.round(Render2D.cursorFixedY());
            HudLayer.renderOverlay(context, tickDelta, hx, hy, tickDelta, false);
            Render2D.endOverlay();
            flush = true;
        } else if (screen instanceof ChatScreen) {
            Render2D.beginOverlay();
            int hx = (int) Math.round(Render2D.cursorFixedX());
            int hy = (int) Math.round(Render2D.cursorFixedY());
            HudLayer.renderOverlay(context, tickDelta, hx, hy, tickDelta, true);
            Render2D.endOverlay();
            guiRenderer.render(fogRenderer.getFogBuffer(FogRenderer.FogType.NONE));
            axelotol.util.render.AfterGui.flush();
            guiState.clear();
            Render2D.beginOverlay();
            float scale = Render2D.getScaleMultiplier();
            context.getMatrices().pushMatrix();
            context.getMatrices().scale(scale, scale);
            Drag.renderDragOverlay(context, hx, hy, tickDelta);
            context.getMatrices().popMatrix();
            Render2D.endOverlay();
            flush = true;
        }

        if (flush && clickGuiActive) {
            guiRenderer.render(fogRenderer.getFogBuffer(FogRenderer.FogType.NONE));
            axelotol.util.render.AfterGui.flush();
            guiState.clear();
            flush = false;
        }

        if (screen instanceof HandledScreen<?> handled) {
            ItemScroller scroller = ItemScroller.getInstance();
            if (scroller != null && scroller.isState()) {
                Render2D.beginOverlay();
                try {
                    scroller.renderOverlay(handled);
                } finally {
                    Render2D.endOverlay();
                }
            }
            AuctionHelper auction = AuctionHelper.getInstance();
            if (auction != null && auction.isState()) {
                if (auction.renderOverlay(context, handled)) {
                    flush = true;
                }
            }
            if (handled instanceof axelotol.util.auction.HandledScreenAccessor acc && acc.axelotol$getFocusedSlot() != null) {
                acc.axelotol$drawMouseoverTooltip(context, mouseX, mouseY);
                flush = true;
            }
        }

        if (clickGuiActive) {
            Render2D.beginOverlay();
            ClickGui.INSTANCE.renderOverlay(context, tickCounter);
            Render2D.endOverlay();
            flush = true;
        }

        if (flush) {
            guiRenderer.render(fogRenderer.getFogBuffer(FogRenderer.FogType.NONE));
        }
        axelotol.util.render.AfterGui.flush();
    }

    @Unique
    private boolean isLoadingScreen(Screen screen) {
        if (screen == null) return false;
        if (screen instanceof LevelLoadingScreen) return true;
        Boolean hit = AXELOTOL$LOADING.get(screen.getClass());
        if (hit != null) return hit;
        String className = screen.getClass().getSimpleName().toLowerCase();
        boolean value = className.contains("loading")
                || className.contains("connecting")
                || className.contains("downloading")
                || className.contains("generating")
                || className.contains("terrain");
        AXELOTOL$LOADING.put(screen.getClass(), value);
        return value;
    }
}
