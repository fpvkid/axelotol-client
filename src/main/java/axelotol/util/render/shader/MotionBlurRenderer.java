package axelotol.util.render.shader;

import axelotol.modules.impl.render.MotionBlur;
import axelotol.util.render.Render3D;
import axelotol.util.render.pipeline.MotionBlurPipeline;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

public final class MotionBlurRenderer {
    private static final MotionBlurRenderer INSTANCE = new MotionBlurRenderer();

    private MotionBlurPipeline pipeline;
    private GpuTexture sceneTexture;
    private GpuTextureView sceneView;
    private GpuTexture depthTexture;
    private GpuTextureView depthView;
    private int width;
    private int height;

    private boolean hasHistory;
    private double prevCamX, prevCamY, prevCamZ;
    private final Matrix4f prevVP = new Matrix4f();
    private final Matrix4f currVP = new Matrix4f();
    private final Matrix4f invCurrVP = new Matrix4f();
    private final Matrix4f currToPrev = new Matrix4f();
    private final Matrix4f deltaTrans = new Matrix4f();

    private MotionBlurRenderer() {
    }

    public static MotionBlurRenderer getInstance() {
        return INSTANCE;
    }

    public void resetHistory() {
        hasHistory = false;
    }

    public void render(MinecraftClient client) {
        if (client == null || client.world == null || client.player == null) {
            hasHistory = false;
            return;
        }
        MotionBlur mod = MotionBlur.getInstance();
        if (mod == null || !mod.isState()) {
            hasHistory = false;
            return;
        }
        if (client.currentScreen != null) {
            hasHistory = false;
            return;
        }

        Framebuffer fb = client.getFramebuffer();
        if (fb == null || fb.getColorAttachment() == null || fb.getDepthAttachment() == null) return;

        Camera cam = client.gameRenderer.getCamera();
        Vec3d camPos = cam.getCameraPos();

        currVP.set(Render3D.lastProjMat).mul(Render3D.lastViewMatrix);

        if (!hasHistory) {
            prevVP.set(currVP);
            prevCamX = camPos.x;
            prevCamY = camPos.y;
            prevCamZ = camPos.z;
            hasHistory = true;
            return;
        }

        float dx = (float) (camPos.x - prevCamX);
        float dy = (float) (camPos.y - prevCamY);
        float dz = (float) (camPos.z - prevCamZ);

        // If teleported or huge camera jump, reset history cleanly instead of streaking
        if (dx * dx + dy * dy + dz * dz > 100.0f) {
            prevVP.set(currVP);
            prevCamX = camPos.x;
            prevCamY = camPos.y;
            prevCamZ = camPos.z;
            return;
        }

        currVP.invert(invCurrVP);
        deltaTrans.translation(dx, dy, dz);
        currToPrev.set(prevVP).mul(deltaTrans).mul(invCurrVP);

        int tw = fb.getColorAttachment().getWidth(0);
        int th = fb.getColorAttachment().getHeight(0);
        ensure(tw, th);

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(fb.getColorAttachment(), sceneTexture, 0, 0, 0, 0, 0, width, height);
        encoder.copyTextureToTexture(fb.getDepthAttachment(), depthTexture, 0, 0, 0, 0, 0, width, height);

        int flags = 0;
        if (mod.isKeepHandSharp()) flags |= 1;
        if (mod.isRadialMode()) flags |= 2;

        pipeline.render(
                fb.getColorAttachmentView(),
                sceneView,
                depthView,
                mod.getStrengthValue(),
                mod.getMaxRadiusValue(),
                mod.getSampleCount(),
                flags,
                0.78f,
                width / Math.max(1f, (float) height),
                currToPrev
        );

        prevVP.set(currVP);
        prevCamX = camPos.x;
        prevCamY = camPos.y;
        prevCamZ = camPos.z;
    }

    private void ensure(int targetWidth, int targetHeight) {
        if (sceneTexture != null && width == targetWidth && height == targetHeight) return;
        invalidate();
        width = targetWidth;
        height = targetHeight;
        sceneTexture = RenderSystem.getDevice().createTexture(
                () -> "axelotol:motion_blur_scene",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                TextureFormat.RGBA8,
                width,
                height,
                1,
                1
        );
        sceneView = RenderSystem.getDevice().createTextureView(sceneTexture);
        depthTexture = RenderSystem.getDevice().createTexture(
                () -> "axelotol:motion_blur_depth",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                TextureFormat.DEPTH32,
                width,
                height,
                1,
                1
        );
        depthView = RenderSystem.getDevice().createTextureView(depthTexture);
        pipeline = new MotionBlurPipeline();
    }

    public void invalidate() {
        if (sceneView != null) sceneView.close();
        if (sceneTexture != null) sceneTexture.close();
        if (depthView != null) depthView.close();
        if (depthTexture != null) depthTexture.close();
        if (pipeline != null) pipeline.close();
        sceneView = null;
        sceneTexture = null;
        depthView = null;
        depthTexture = null;
        pipeline = null;
        width = 0;
        height = 0;
        hasHistory = false;
    }
}
