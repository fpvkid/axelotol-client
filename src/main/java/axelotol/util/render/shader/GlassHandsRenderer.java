package axelotol.util.render.shader;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.util.math.MathHelper;
import axelotol.util.render.pipeline.HandFxPipeline;

public final class GlassHandsRenderer {
    private static GlassHandsRenderer instance;
    private final MinecraftClient client;
    private HandFxPipeline pipeline;
    private GpuTexture sceneBefore, sceneAfter, depthBefore, depthAfter, maskTex;
    private GpuTexture downHalf, downQuarter, downEighth, upQuarter, upHalf;
    private GpuTexture trailRead, trailWrite;
    private GpuTextureView sceneBeforeView, sceneAfterView, depthBeforeView, depthAfterView, maskView;
    private GpuTextureView downHalfView, downQuarterView, downEighthView, upQuarterView, upHalfView;
    private GpuTextureView trailReadView, trailWriteView;
    private int lastW, lastH, halfW, halfH, qW, qH, eW, eH;
    private boolean enabled, capturing, hasCamYaw;
    private boolean trailEnabled, trailValid;
    private long lastTrailNanos;
    private int style;
    private int tintColor = 0xFF60CDFF;
    private float opacity = 0.78f;
    private float glow = 0.90f;
    private float prevCamYaw;
    private double camYawAcc;
    private long startNanos = System.nanoTime();

    public GlassHandsRenderer() {
        this.client = MinecraftClient.getInstance();
        instance = this;
    }

    public static GlassHandsRenderer getInstance() {
        if (instance == null) instance = new GlassHandsRenderer();
        return instance;
    }

    public static void resetInstance() {
        if (instance != null) instance.close();
    }

    public static void resetTrail() {
        if (instance != null) {
            instance.startNanos = System.nanoTime();
            instance.hasCamYaw = false;
            instance.camYawAcc = 0.0;
            instance.resetTrailHistory();
        }
    }

    public void setEnabled(boolean value) {
        if (enabled != value) resetTrailHistory();
        enabled = value;
        if (value && pipeline == null) pipeline = new HandFxPipeline();
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void configure(int style, int color, float opacity, float glow, boolean trail) {
        boolean useTrail = (style == 7 || style == 8) && trail && glow > 0.0f;
        if (this.style != style || trailEnabled != useTrail) resetTrailHistory();
        this.style = style;
        this.tintColor = (color >>> 24) == 0 ? (color | 0xFF000000) : color;
        this.opacity = opacity;
        this.glow = glow;
        this.trailEnabled = useTrail;
    }

    public void captureSceneBeforeHands() {
        capturing = false;
        if (!enabled) return;
        if (pipeline == null) pipeline = new HandFxPipeline();
        Framebuffer fb = client.getFramebuffer();
        if (fb == null || fb.getColorAttachment() == null || fb.getDepthAttachment() == null) return;
        int w = fb.getColorAttachment().getWidth(0);
        int h = fb.getColorAttachment().getHeight(0);
        if (w <= 0 || h <= 0) return;
        ensureTextures(w, h);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(fb.getColorAttachment(), sceneBefore, 0, 0, 0, 0, 0, w, h);
        encoder.copyTextureToTexture(fb.getDepthAttachment(), depthBefore, 0, 0, 0, 0, 0, w, h);
        capturing = true;
    }

    public void captureSceneAfterHands() {
        if (!enabled || !capturing) return;
        Framebuffer fb = client.getFramebuffer();
        if (fb == null || fb.getColorAttachment() == null || fb.getDepthAttachment() == null) return;
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(fb.getColorAttachment(), sceneAfter, 0, 0, 0, 0, 0, lastW, lastH);
        encoder.copyTextureToTexture(fb.getDepthAttachment(), depthAfter, 0, 0, 0, 0, 0, lastW, lastH);
    }

    public void render() {
        if (!enabled || !capturing) return;
        Framebuffer fb = client.getFramebuffer();
        if (fb == null || fb.getColorAttachmentView() == null) {
            capturing = false;
            return;
        }
        pipeline.extractMask(maskView, sceneBeforeView, sceneAfterView, depthBeforeView, depthAfterView);
        pipeline.seedPyramid(downHalfView, sceneBeforeView, maskView, lastW, lastH);
        pipeline.kawasePass(downQuarterView, downHalfView, halfW, halfH, false, 1.0f);
        pipeline.kawasePass(downEighthView, downQuarterView, qW, qH, false, 1.0f);
        pipeline.kawasePass(upQuarterView, downEighthView, eW, eH, true, 1.15f);
        pipeline.kawasePass(upHalfView, upQuarterView, qW, qH, true, 1.15f);
        GpuTextureView trailView = upHalfView;
        if (trailEnabled) trailView = updateTrail();
        float time = (float) ((System.nanoTime() - startNanos) * 1e-9 % 3600.0);
        float camYaw = 0.0f;
        float camPitch = 0.0f;
        if (client.gameRenderer != null && client.gameRenderer.getCamera() != null) {
            var cam = client.gameRenderer.getCamera();
            float rawYaw = cam.getYaw();
            if (!hasCamYaw) {
                prevCamYaw = rawYaw;
                camYawAcc = 0.0;
                hasCamYaw = true;
            } else {
                camYawAcc += MathHelper.wrapDegrees(rawYaw - prevCamYaw);
                prevCamYaw = rawYaw;
                if (Math.abs(camYawAcc) > 14400.0) camYawAcc %= 360.0;
            }
            camYaw = (float) Math.toRadians(camYawAcc);
            camPitch = (float) Math.toRadians(cam.getPitch());
        }
        pipeline.composite(
                fb.getColorAttachmentView(),
                sceneBeforeView,
                sceneAfterView,
                maskView,
                depthAfterView,
                upHalfView,
                upQuarterView,
                trailView,
                lastW, lastH,
                time, style, tintColor, opacity, glow, camYaw, camPitch, trailEnabled
        );
    }

    private GpuTextureView updateTrail() {
        ensureTrailTextures();
        long now = System.nanoTime();
        double elapsed = (now - lastTrailNanos) * 1e-9;

        boolean useHistory = trailValid && elapsed >= 0.0 && elapsed < 0.25;
        float decay = useHistory ? (float) Math.exp(-elapsed * 14.0) : 0.0f;
        pipeline.accumulateTrail(trailWriteView, upHalfView, upQuarterView,
                useHistory ? trailReadView : upHalfView, decay, useHistory);
        GpuTexture previous = trailRead;
        trailRead = trailWrite;
        trailWrite = previous;
        GpuTextureView previousView = trailReadView;
        trailReadView = trailWriteView;
        trailWriteView = previousView;
        trailValid = true;
        lastTrailNanos = now;
        return trailReadView;
    }

    private void resetTrailHistory() {
        trailValid = false;
        lastTrailNanos = 0L;
    }

    private void ensureTrailTextures() {
        if (trailRead != null) return;
        var dev = RenderSystem.getDevice();
        int usage = GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT;
        trailRead = dev.createTexture(() -> "minecraft:hand_trail_read", usage, TextureFormat.RGBA8, halfW, halfH, 1, 1);
        trailReadView = dev.createTextureView(trailRead);
        trailWrite = dev.createTexture(() -> "minecraft:hand_trail_write", usage, TextureFormat.RGBA8, halfW, halfH, 1, 1);
        trailWriteView = dev.createTextureView(trailWrite);
    }

    public void finishCapture() {
        capturing = false;
    }

    public boolean isCapturing() {
        return capturing;
    }

    private void ensureTextures(int w, int h) {
        if (w == lastW && h == lastH && sceneBefore != null) return;
        cleanupTextures();
        var dev = RenderSystem.getDevice();
        int rw = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT;
        int ro = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING;
        int hw = Math.max(1, (w + 1) / 2);
        int hh = Math.max(1, (h + 1) / 2);
        int qw = Math.max(1, (hw + 1) / 2);
        int qh = Math.max(1, (hh + 1) / 2);
        int ew = Math.max(1, (qw + 1) / 2);
        int eh = Math.max(1, (qh + 1) / 2);
        sceneBefore = dev.createTexture(() -> "minecraft:hand_scene_before", rw, TextureFormat.RGBA8, w, h, 1, 1);
        sceneBeforeView = dev.createTextureView(sceneBefore);
        sceneAfter = dev.createTexture(() -> "minecraft:hand_scene_after", rw, TextureFormat.RGBA8, w, h, 1, 1);
        sceneAfterView = dev.createTextureView(sceneAfter);
        depthBefore = dev.createTexture(() -> "minecraft:hand_depth_before", rw, TextureFormat.DEPTH32, w, h, 1, 1);
        depthBeforeView = dev.createTextureView(depthBefore);
        depthAfter = dev.createTexture(() -> "minecraft:hand_depth_after", ro, TextureFormat.DEPTH32, w, h, 1, 1);
        depthAfterView = dev.createTextureView(depthAfter);
        maskTex = dev.createTexture(() -> "minecraft:hand_mask", rw, TextureFormat.RGBA8, w, h, 1, 1);
        maskView = dev.createTextureView(maskTex);
        downHalf = dev.createTexture(() -> "minecraft:hand_down_half", rw, TextureFormat.RGBA8, hw, hh, 1, 1);
        downHalfView = dev.createTextureView(downHalf);
        downQuarter = dev.createTexture(() -> "minecraft:hand_down_quarter", rw, TextureFormat.RGBA8, qw, qh, 1, 1);
        downQuarterView = dev.createTextureView(downQuarter);
        downEighth = dev.createTexture(() -> "minecraft:hand_down_eighth", rw, TextureFormat.RGBA8, ew, eh, 1, 1);
        downEighthView = dev.createTextureView(downEighth);
        upQuarter = dev.createTexture(() -> "minecraft:hand_up_quarter", rw, TextureFormat.RGBA8, qw, qh, 1, 1);
        upQuarterView = dev.createTextureView(upQuarter);
        upHalf = dev.createTexture(() -> "minecraft:hand_up_half", rw, TextureFormat.RGBA8, hw, hh, 1, 1);
        upHalfView = dev.createTextureView(upHalf);
        lastW = w; lastH = h;
        halfW = hw; halfH = hh;
        qW = qw; qH = qh;
        eW = ew; eH = eh;
    }

    private void cleanupTextures() {
        resetTrailHistory();
        trailReadView = closeView(trailReadView);
        trailRead = closeTex(trailRead);
        trailWriteView = closeView(trailWriteView);
        trailWrite = closeTex(trailWrite);
        sceneBeforeView = closeView(sceneBeforeView);
        sceneBefore = closeTex(sceneBefore);
        sceneAfterView = closeView(sceneAfterView);
        sceneAfter = closeTex(sceneAfter);
        depthBeforeView = closeView(depthBeforeView);
        depthBefore = closeTex(depthBefore);
        depthAfterView = closeView(depthAfterView);
        depthAfter = closeTex(depthAfter);
        maskView = closeView(maskView);
        maskTex = closeTex(maskTex);
        downHalfView = closeView(downHalfView);
        downHalf = closeTex(downHalf);
        downQuarterView = closeView(downQuarterView);
        downQuarter = closeTex(downQuarter);
        downEighthView = closeView(downEighthView);
        downEighth = closeTex(downEighth);
        upQuarterView = closeView(upQuarterView);
        upQuarter = closeTex(upQuarter);
        upHalfView = closeView(upHalfView);
        upHalf = closeTex(upHalf);
    }

    private static GpuTextureView closeView(GpuTextureView v) {
        if (v != null) v.close();
        return null;
    }

    private static GpuTexture closeTex(GpuTexture t) {
        if (t != null) t.close();
        return null;
    }

    public void invalidate() {
        cleanupTextures();
        if (pipeline != null) {
            pipeline.close();
            pipeline = null;
        }
        lastW = lastH = halfW = halfH = qW = qH = eW = eH = 0;
        capturing = false;
    }

    public void close() {
        invalidate();
    }
}
