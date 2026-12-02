package axelotol.util.render.shader;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import axelotol.util.render.pipeline.AtmospherePipeline;
import axelotol.util.render.Render3D;

public class AtmosphereRenderer {
    private static final AtmosphereRenderer INSTANCE = new AtmosphereRenderer();
    private static final long START = System.nanoTime();

    final MinecraftClient client = MinecraftClient.getInstance();
    AtmospherePipeline pipeline;
    GpuTexture sceneTexture;
    GpuTextureView sceneView;
    GpuTexture depthTexture;
    GpuTextureView depthView;
    GpuTexture previewTexture;
    int previewWidth;
    int previewHeight;
    volatile long previewRequestedUntilMs;
    int width;
    int height;
    float smoothedSpeed;
    long lastSpeedNanos;

    final org.joml.Vector3f forwardScratch = new org.joml.Vector3f();
    final org.joml.Vector3f rightScratch = new org.joml.Vector3f();
    final org.joml.Vector3f upScratch = new org.joml.Vector3f();

    public static AtmosphereRenderer getInstance() {
        return INSTANCE;
    }

    public void render(int tint, float strength, float blur, float shaderStyle, float presetStyle, float speed, int effectFlags) {
        render(tint, strength, blur, shaderStyle, presetStyle, speed, effectFlags, 0f, 0f, false, 0f, 0xFF88CCFF, 1.0f, 0f);
    }

    public void render(int tint, float strength, float blur, float shaderStyle, float presetStyle, float speed, int effectFlags,
                       float wetIntensity, float wetPuddles, boolean wetRipples, float atmoGlow, int wetTint, float saturation,
                       float bloomIntensity) {
        var submersion = client.gameRenderer.getCamera().getSubmersionType();
        if (submersion == net.minecraft.block.enums.CameraSubmersionType.WATER
                || submersion == net.minecraft.block.enums.CameraSubmersionType.LAVA
                || submersion == net.minecraft.block.enums.CameraSubmersionType.POWDER_SNOW) shaderStyle = -1f;

        float playerSpeed = 0.0F;
        float playerHealth = 20.0F;
        if (client.player != null) {
            if ((effectFlags & 1) != 0) {
                net.minecraft.util.math.Vec3d velocity = client.player.getVelocity();
                float vel = (float) Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
                if (client.player.isGliding()) {
                    vel = (float) velocity.length() * 2.5F;
                }
                playerSpeed = smoothSpeed(vel);
            } else {
                smoothedSpeed = 0f;
                lastSpeedNanos = 0L;
            }
            if ((effectFlags & 2) != 0) {
                playerHealth = client.player.getHealth() + client.player.getAbsorptionAmount();
            }
        } else {
            playerSpeed = 0.0F;
            smoothedSpeed = 0f;
            lastSpeedNanos = 0L;
        }

        int activeFlags = effectFlags;
        if ((activeFlags & 1) != 0 && playerSpeed <= 0.17f) {
            activeFlags &= ~1;
        }
        if ((activeFlags & 2) != 0 && playerHealth > 6.5f) {
            activeFlags &= ~2;
        }
        boolean hasSky = shaderStyle >= 0f && strength > 0f;
        boolean hasPost = activeFlags != 0 || atmoGlow > 0.01f || Math.abs(saturation - 1.0f) > 0.01f || bloomIntensity > 0.01f;
        if (!hasSky && !hasPost) return;

        Framebuffer framebuffer = client.getFramebuffer();
        if (framebuffer == null || framebuffer.getColorAttachment() == null || framebuffer.getDepthAttachmentView() == null) return;
        ensure(framebuffer.getColorAttachment().getWidth(0), framebuffer.getColorAttachment().getHeight(0));
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        if (hasPost) encoder.copyTextureToTexture(
                framebuffer.getColorAttachment(),
                sceneTexture,
                0, 0, 0, 0, 0,
                width, height
        );
        if (hasSky || (activeFlags & 8) != 0) {
            encoder.copyTextureToTexture(framebuffer.getDepthAttachment(), depthTexture, 0, 0, 0, 0, 0, width, height);
        }
        float time = (System.nanoTime() - START) / 1_000_000_000.0F;
        org.joml.Quaternionf rot = client.gameRenderer.getCamera().getRotation();
        org.joml.Vector3f forward = rot.transform(forwardScratch.set(0.0F, 0.0F, -1.0F));
        org.joml.Vector3f right = rot.transform(rightScratch.set(1.0F, 0.0F, 0.0F));
        org.joml.Vector3f up = rot.transform(upScratch.set(0.0F, 1.0F, 0.0F));
        float projectionScale = Math.abs(Render3D.lastProjMat.m11());
        float fov = projectionScale > 0.001F
                ? 2.0F * (float) Math.atan(1.0F / projectionScale)
                : (float) Math.toRadians(client.options.getFov().getValue());
        net.minecraft.util.math.Vec3d camPos = client.gameRenderer.getCamera().getCameraPos();
        float camX = (float) (camPos.x - Math.floor(camPos.x / 500.0) * 500.0);
        float camY = (float) (camPos.y - Math.floor(camPos.y / 500.0) * 500.0);
        float camZ = (float) (camPos.z - Math.floor(camPos.z / 500.0) * 500.0);
        pipeline.render(
                framebuffer.getColorAttachmentView(),
                sceneView,
                depthView,
                width,
                height,
                time,
                blur,
                tint,
                strength,
                shaderStyle,
                presetStyle,
                speed,
                forward,
                right,
                up,
                fov,
                playerSpeed,
                playerHealth,
                activeFlags,
                wetIntensity,
                wetPuddles,
                wetRipples ? 1.0f : 0.0f,
                atmoGlow,
                wetTint,
                saturation,
                camX,
                camY,
                camZ,
                bloomIntensity
        );
    }

    private float smoothSpeed(float target) {
        long now = System.nanoTime();
        float delta = lastSpeedNanos == 0L ? 0.05F : Math.min(0.25F, (now - lastSpeedNanos) / 1_000_000_000.0F);
        lastSpeedNanos = now;
        float rate = 1.0F - (float) Math.exp(-delta * 6.0F);
        smoothedSpeed += (target - smoothedSpeed) * rate;
        if (smoothedSpeed < 0.0005F) {
            smoothedSpeed = 0.0F;
        }
        return smoothedSpeed;
    }

    private void ensure(int targetWidth, int targetHeight) {
        if (sceneTexture != null && width == targetWidth && height == targetHeight) return;
        invalidate();
        width = targetWidth;
        height = targetHeight;
        sceneTexture = RenderSystem.getDevice().createTexture(
                () -> "axelotol:atmosphere_scene",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                TextureFormat.RGBA8,
                width,
                height,
                1,
                1
        );
        sceneView = RenderSystem.getDevice().createTextureView(sceneTexture);
        depthTexture = RenderSystem.getDevice().createTexture(
                () -> "axelotol:atmosphere_depth",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                TextureFormat.DEPTH32, width, height, 1, 1
        );
        depthView = RenderSystem.getDevice().createTextureView(depthTexture);
        pipeline = new AtmospherePipeline();
    }

    public void requestPreviewCapture() {
        previewRequestedUntilMs = System.currentTimeMillis() + 500L;
    }

    public GpuTexture getPreviewTexture() {
        return previewTexture;
    }

    public void capturePreviewIfNeeded(Framebuffer fb) {
        if (fb == null || fb.getColorAttachment() == null) return;
        if (System.currentTimeMillis() > previewRequestedUntilMs) return;
        int tw = fb.getColorAttachment().getWidth(0);
        int th = fb.getColorAttachment().getHeight(0);
        if (tw <= 0 || th <= 0) return;
        if (previewTexture == null || previewWidth != tw || previewHeight != th) {
            if (previewTexture != null) previewTexture.close();
            previewWidth = tw;
            previewHeight = th;
            previewTexture = RenderSystem.getDevice().createTexture(
                    () -> "axelotol:ambience_preview",
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                    TextureFormat.RGBA8,
                    previewWidth,
                    previewHeight,
                    1,
                    1
            );
        }
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
                fb.getColorAttachment(), previewTexture, 0, 0, 0, 0, 0, previewWidth, previewHeight
        );
    }

    public void invalidate() {
        if (sceneView != null) sceneView.close();
        if (sceneTexture != null) sceneTexture.close();
        if (depthView != null) depthView.close();
        if (depthTexture != null) depthTexture.close();
        if (previewTexture != null) previewTexture.close();
        if (pipeline != null) pipeline.close();
        sceneView = null;
        sceneTexture = null;
        depthView = null;
        depthTexture = null;
        previewTexture = null;
        previewWidth = 0;
        previewHeight = 0;
        pipeline = null;
        width = 0;
        height = 0;
        smoothedSpeed = 0f;
        lastSpeedNanos = 0L;
    }
}
