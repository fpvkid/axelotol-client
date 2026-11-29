package axelotol.util.render.shader;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.math.Vec3d;
import axelotol.modules.impl.misc.Selfmedia;
import axelotol.modules.impl.render.FrameGen;
import axelotol.util.media.CaptureContext;
import axelotol.util.panic.SelfDestructGuard;
import axelotol.util.render.pipeline.FrameGenPipeline;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.concurrent.locks.LockSupport;

public final class FrameGenRenderer {
    private static final float MAX_FLOW_UV = 0.12f;

    private static FrameGenRenderer instance;

    private FrameGenPipeline pipeline;

    private GpuTexture colorA, colorB;
    private GpuTexture depthA, depthB;
    private GpuTexture flowTex;
    private GpuTextureView colorAView, colorBView;
    private GpuTextureView depthAView, depthBView;
    private GpuTextureView flowView;

    private int lastW, lastH;
    private int flowW, flowH;

    private int currSlot;
    private int historyCount;
    private int subFrame;
    private boolean activeRealPass;
    private boolean capturedThisFrame;

    private final Matrix4f currProj = new Matrix4f();
    private final Matrix4f currView = new Matrix4f();
    private final Matrix4f currVP = new Matrix4f();
    private final Matrix4f invCurrVP = new Matrix4f();
    private final Matrix4f prevVP = new Matrix4f();
    private final Matrix4f invPrevVP = new Matrix4f();
    private final Matrix4f currToPrev = new Matrix4f();
    private final Matrix4f prevToCurr = new Matrix4f();
    private final Matrix4f tmpMat = new Matrix4f();
    private final Matrix4f liveVP = new Matrix4f();
    private final Matrix4f invLiveVP = new Matrix4f();
    private final Matrix4f liveToCurr = new Matrix4f();
    private final Quaternionf currRot = new Quaternionf();
    private final Quaternionf prevRot = new Quaternionf();
    private final Quaternionf tmpQuat = new Quaternionf();

    private double currCamX, currCamY, currCamZ;
    private double prevCamX, prevCamY, prevCamZ;

    private long smoothedRealNs = 8_000_000L;
    private long lastPresentNs;
    private int generatedFpsCounter;
    private int realFpsCounter;
    private long statsWindowStartNs;
    private int reportedGeneratedFps;
    private int reportedRealFps;

    public FrameGenRenderer() {
        instance = this;
    }

    public static FrameGenRenderer getInstance() {
        if (instance == null) {
            instance = new FrameGenRenderer();
        }
        return instance;
    }

    public Matrix4f getLastViewMatrix() {
        return currView;
    }

    public void onBeforeHand(MinecraftClient client, Matrix4f projection, Matrix4f view,
                             Vec3d cameraPos, Quaternionf rotation) {
        if (!activeRealPass) return;
        if (projection == null || view == null || cameraPos == null || rotation == null) return;

        FrameGen mod = FrameGen.getInstance();
        if (!canRun(client, mod)) return;

        Framebuffer fb = client.getFramebuffer();
        GpuTexture fbColor = fb.getColorAttachment();
        GpuTexture fbDepth = fb.getDepthAttachment();
        GpuTextureView fbColorView = fb.getColorAttachmentView();
        if (fbColor == null || fbDepth == null || fbColorView == null) return;

        int w = fbColor.getWidth(0);
        int h = fbColor.getHeight(0);
        if (w <= 0 || h <= 0) return;

        ensureResources(w, h);

        int multiplier = mod.getMultiplier();
        boolean reprojMode = mod.isReprojectionMode();
        boolean useFlow = mod.isOpticalFlow();
        float sharpness = mod.getSharpness();
        int requiredHistory = reprojMode ? 1 : 2;

        boolean sceneCut = false;
        if (historyCount >= 1) {
            double dx = cameraPos.x - currCamX;
            double dy = cameraPos.y - currCamY;
            double dz = cameraPos.z - currCamZ;
            double distSq = dx * dx + dy * dy + dz * dz;
            float rotDot = Math.abs(rotation.dot(currRot));
            if (distSq > 64.0 || rotDot < 0.78f) {
                sceneCut = true;
            }
        }

        prevVP.set(currVP);
        invPrevVP.set(invCurrVP);
        prevRot.set(currRot);
        prevCamX = currCamX;
        prevCamY = currCamY;
        prevCamZ = currCamZ;

        currSlot ^= 1;
        GpuTexture dstColor = currSlot == 0 ? colorA : colorB;
        GpuTexture dstDepth = currSlot == 0 ? depthA : depthB;
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(fbColor, dstColor, 0, 0, 0, 0, 0, w, h);
        encoder.copyTextureToTexture(fbDepth, dstDepth, 0, 0, 0, 0, 0, w, h);

        currProj.set(projection);
        currView.set(view);
        currVP.set(projection).mul(view);
        currVP.invert(invCurrVP);
        currRot.set(rotation);
        currCamX = cameraPos.x;
        currCamY = cameraPos.y;
        currCamZ = cameraPos.z;
        capturedThisFrame = true;

        if (sceneCut) {
            historyCount = 1;
            subFrame = reprojMode && multiplier > 1 ? 1 : 0;
            return;
        }

        historyCount = Math.min(historyCount + 1, 2);

        if (!reprojMode && historyCount >= 2) {
            buildPairMatrices();
            if (useFlow) {
                pipeline.computeFlow(
                        flowView, prevColorView(), currColorView(), currDepthView(),
                        currToPrev, flowW, flowH, w, h, MAX_FLOW_UV
                );
            }

            float alpha = 1.0f / (float) multiplier;
            pipeline.interpolate(
                    fbColorView,
                    prevColorView(), currColorView(),
                    prevDepthView(), currDepthView(),
                    flowView,
                    currToPrev, prevToCurr,
                    alpha, useFlow, sharpness, MAX_FLOW_UV,
                    w, h, flowW, flowH
            );
        }

        subFrame = (historyCount >= requiredHistory && multiplier > 1) ? 1 : 0;
    }

    public void wrapRenderWorld(MinecraftClient client, RenderTickCounter tickCounter,
                                Runnable renderWorld, Runnable renderNativeHand) {
        FrameGen mod = FrameGen.getInstance();
        if (!canRun(client, mod)) {
            resetHistory();
            renderWorld.run();
            return;
        }

        Framebuffer fb = client.getFramebuffer();
        GpuTexture fbColor = fb.getColorAttachment();
        GpuTexture fbDepth = fb.getDepthAttachment();
        GpuTextureView fbColorView = fb.getColorAttachmentView();
        if (fbColor == null || fbDepth == null || fbColorView == null) {
            resetHistory();
            renderWorld.run();
            return;
        }

        int w = fbColor.getWidth(0);
        int h = fbColor.getHeight(0);
        if (w <= 0 || h <= 0) {
            resetHistory();
            renderWorld.run();
            return;
        }

        ensureResources(w, h);

        int multiplier = mod.getMultiplier();
        boolean reprojMode = mod.isReprojectionMode();
        boolean useFlow = mod.isOpticalFlow();
        float sharpness = mod.getSharpness();
        int pacingMode = mod.getPacingMode();
        int requiredHistory = reprojMode ? 1 : 2;

        if (subFrame >= multiplier) {
            subFrame = 0;
        }

        boolean shouldRenderReal = (subFrame == 0) || (historyCount < requiredHistory);

        if (shouldRenderReal) {
            capturedThisFrame = false;
            activeRealPass = true;
            long startNs = System.nanoTime();
            try {
                renderWorld.run();
            } finally {
                activeRealPass = false;
            }
            long realNs = System.nanoTime() - startNs;

            if (realNs > 100_000L && realNs < 200_000_000L) {
                smoothedRealNs = (smoothedRealNs * 7L + realNs) / 8L;
            }
            recordFrameStat(true);

            if (!capturedThisFrame) {
                resetHistory();
                return;
            }
            lastPresentNs = System.nanoTime();
        } else {
            applyPacing(client, pacingMode, multiplier);
            recordFrameStat(false);

            if (!reprojMode) {
                float alpha = (float) (subFrame + 1) / (float) multiplier;
                pipeline.interpolate(
                        fbColorView,
                        prevColorView(), currColorView(),
                        prevDepthView(), currDepthView(),
                        flowView,
                        currToPrev, prevToCurr,
                        alpha, useFlow, sharpness, MAX_FLOW_UV,
                        w, h, flowW, flowH
                );
            } else {
                buildLiveReprojMatrix(client, tickCounter);
                pipeline.reproject(
                        fbColorView,
                        currColorView(), currDepthView(),
                        liveToCurr, sharpness, w, h
                );
            }

            if (renderNativeHand != null) {
                renderNativeHand.run();
            }

            subFrame = (subFrame + 1) % multiplier;
            lastPresentNs = System.nanoTime();
        }
    }

    private void buildPairMatrices() {
        float dx = (float) (currCamX - prevCamX);
        float dy = (float) (currCamY - prevCamY);
        float dz = (float) (currCamZ - prevCamZ);

        currToPrev.set(prevVP).translate(dx, dy, dz).mul(invCurrVP);
        prevToCurr.set(currVP).translate(-dx, -dy, -dz).mul(invPrevVP);
    }

    private void buildLiveReprojMatrix(MinecraftClient client, RenderTickCounter tickCounter) {
        Camera cam = client.gameRenderer.getCamera();
        if (cam == null || client.world == null || client.getCameraEntity() == null) {
            liveToCurr.identity();
            return;
        }
        float tickDelta = tickCounter.getTickProgress(false);
        var perspective = client.options.getPerspective();
        cam.update(client.world, client.getCameraEntity(), !perspective.isFirstPerson(), perspective.isFrontView(), tickDelta);

        Vec3d livePos = cam.getCameraPos();
        tmpQuat.set(cam.getRotation()).conjugate();
        tmpMat.identity().rotation(tmpQuat);
        liveVP.set(currProj).mul(tmpMat);
        liveVP.invert(invLiveVP);

        float dx = (float) (livePos.x - currCamX);
        float dy = (float) (livePos.y - currCamY);
        float dz = (float) (livePos.z - currCamZ);

        liveToCurr.set(currVP).translate(dx, dy, dz).mul(invLiveVP);
    }

    private void applyPacing(MinecraftClient client, int pacingMode, int multiplier) {
        if (pacingMode == 0 || lastPresentNs == 0L) return;
        if (client.options != null && client.options.getEnableVsync().getValue()) return;
        if (smoothedRealNs < 4_000_000L) return;

        long targetNs;
        if (pacingMode == 1) {
            targetNs = Math.min(2_500_000L, smoothedRealNs / (multiplier * 2L));
        } else {
            targetNs = Math.min(6_000_000L, (long) (smoothedRealNs * 0.42f / Math.max(1, multiplier - 1)));
        }

        long elapsed = System.nanoTime() - lastPresentNs;
        long remain = targetNs - elapsed;
        if (remain > 250_000L) {
            LockSupport.parkNanos(remain - 150_000L);
        }
    }

    private void recordFrameStat(boolean isReal) {
        long now = System.nanoTime();
        if (statsWindowStartNs == 0L) statsWindowStartNs = now;
        if (isReal) realFpsCounter++;
        generatedFpsCounter++;
        if (now - statsWindowStartNs >= 1_000_000_000L) {
            reportedRealFps = realFpsCounter;
            reportedGeneratedFps = generatedFpsCounter;
            realFpsCounter = 0;
            generatedFpsCounter = 0;
            statsWindowStartNs = now;
        }
    }

    public int getReportedRealFps() {
        return reportedRealFps;
    }

    public int getReportedGeneratedFps() {
        return reportedGeneratedFps;
    }

    private boolean canRun(MinecraftClient client, FrameGen mod) {
        if (mod == null || !mod.isState()) return false;
        if (SelfDestructGuard.isActive()) return false;
        if (Selfmedia.enabled() || CaptureContext.isCleanPass()) return false;
        if (client == null || client.world == null || client.player == null) return false;
        if (client.currentScreen != null || client.getOverlay() != null) return false;
        return client.getFramebuffer() != null;
    }

    private GpuTextureView currColorView() {
        return currSlot == 0 ? colorAView : colorBView;
    }

    private GpuTextureView prevColorView() {
        return currSlot == 0 ? colorBView : colorAView;
    }

    private GpuTextureView currDepthView() {
        return currSlot == 0 ? depthAView : depthBView;
    }

    private GpuTextureView prevDepthView() {
        return currSlot == 0 ? depthBView : depthAView;
    }

    private void ensureResources(int w, int h) {
        if (pipeline == null) {
            pipeline = new FrameGenPipeline();
        }
        if (w == lastW && h == lastH && colorA != null) return;
        cleanupTextures();
        resetHistory();

        var dev = RenderSystem.getDevice();
        int rw = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT;
        int ro = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING;

        int fw = Math.max(1, (w + 3) / 4);
        int fh = Math.max(1, (h + 3) / 4);

        colorA = dev.createTexture(() -> "minecraft:framegen_color_a", rw, TextureFormat.RGBA8, w, h, 1, 1);
        colorAView = dev.createTextureView(colorA);
        colorB = dev.createTexture(() -> "minecraft:framegen_color_b", rw, TextureFormat.RGBA8, w, h, 1, 1);
        colorBView = dev.createTextureView(colorB);

        depthA = dev.createTexture(() -> "minecraft:framegen_depth_a", ro, TextureFormat.DEPTH32, w, h, 1, 1);
        depthAView = dev.createTextureView(depthA);
        depthB = dev.createTexture(() -> "minecraft:framegen_depth_b", ro, TextureFormat.DEPTH32, w, h, 1, 1);
        depthBView = dev.createTextureView(depthB);

        flowTex = dev.createTexture(() -> "minecraft:framegen_flow", rw, TextureFormat.RGBA8, fw, fh, 1, 1);
        flowView = dev.createTextureView(flowTex);

        lastW = w;
        lastH = h;
        flowW = fw;
        flowH = fh;
    }

    public void resetHistory() {
        historyCount = 0;
        subFrame = 0;
        activeRealPass = false;
        capturedThisFrame = false;
        lastPresentNs = 0L;
    }

    private void cleanupTextures() {
        colorAView = closeView(colorAView);
        colorA = closeTex(colorA);
        colorBView = closeView(colorBView);
        colorB = closeTex(colorB);
        depthAView = closeView(depthAView);
        depthA = closeTex(depthA);
        depthBView = closeView(depthBView);
        depthB = closeTex(depthB);
        flowView = closeView(flowView);
        flowTex = closeTex(flowTex);
        lastW = lastH = flowW = flowH = 0;
    }

    private static GpuTextureView closeView(GpuTextureView v) {
        if (v != null) v.close();
        return null;
    }

    private static GpuTexture closeTex(GpuTexture t) {
        if (t != null) t.close();
        return null;
    }

    public void close() {
        resetHistory();
        cleanupTextures();
        if (pipeline != null) {
            pipeline.close();
            pipeline = null;
        }
    }
}
