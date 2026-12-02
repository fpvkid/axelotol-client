package axelotol.util.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.Sprite;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import axelotol.AxelotolClient;
import axelotol.util.render.pipeline.Arc2D;
import axelotol.util.render.pipeline.ArcOutline2D;

import java.util.ArrayList;
import java.util.List;

public class Render2D {

    private static boolean inOverlayMode = false;
    private static int overlayDepth = 0;
    private static boolean blurEnabled = true;
    private static boolean blurAllowed = true;

    private static final Identifier BACKGROUND_TEXTURE = Identifier.of("axelotol", "textures/menu/backmenu.png");

    private static final List<Runnable> OVERRIDE_TASKS = new ArrayList<>();
    private static final float Z_OVERRIDE = 0.0f;
    private static final float FIXED_GUI_SCALE = 2.0f;
    private static final float[] ZERO_RADII_4 = {0f, 0f, 0f, 0f};
    private static final int[] SOLID_4 = new int[4];
    private static final int[] SOLID_8 = new int[8];
    private static final int[] SOLID_9 = new int[9];
    private static final int[] COLORS_4 = new int[4];
    private static final int[] COLORS_9 = new int[9];
    private static final float[] RADII_4 = new float[4];
    private static final float[] CUTS_4 = new float[4];
    private static final float[] THICKNESS_8 = new float[8];

    private static final Matrix4f PROJECTION = new Matrix4f();
    private static int projWidth = -1, projHeight = -1;

    private static final float[] TRANSFORMS = new float[48];
    private static int transforms;
    private static float offsetX, offsetY, zoom = 1f;

    public static void pushTransform(float dx, float dy, float pivotX, float pivotY, float scale) {
        int base = transforms++ * 3;
        TRANSFORMS[base] = offsetX;
        TRANSFORMS[base + 1] = offsetY;
        TRANSFORMS[base + 2] = zoom;
        offsetX += zoom * (pivotX * (1f - scale) + dx);
        offsetY += zoom * (pivotY * (1f - scale) + dy);
        zoom *= scale;
    }

    public static void popTransform() {
        int base = --transforms * 3;
        offsetX = TRANSFORMS[base];
        offsetY = TRANSFORMS[base + 1];
        zoom = TRANSFORMS[base + 2];
    }

    public static float tx(float x) {
        return offsetX + x * zoom;
    }

    public static float ty(float y) {
        return offsetY + y * zoom;
    }

    public static float zoom() {
        return zoom;
    }

    private static float[] scaled(float[] values) {
        if (zoom != 1f) {
            for (int i = 0; i < values.length; i++) values[i] *= zoom;
        }
        return values;
    }

    private static void rectSubmit(float x, float y, float w, float h, int[] colors, float[] radii) {
        rectSubmit(x, y, w, h, colors, radii, 0f, 0f);
    }

    private static void rectSubmit(float x, float y, float w, float h, int[] colors, float[] radii, float blur) {
        rectSubmit(x, y, w, h, colors, radii, blur, 0f);
    }

    private static void rectSubmit(float x, float y, float w, float h, int[] colors, float[] radii,
                                   float blur, float feather) {
        core().getRectPipeline().drawRect(tx(x), ty(y), w * zoom, h * zoom, colors, scaled(radii), blur, feather * zoom);
    }

    private static void outlineSubmit(float x, float y, float w, float h, int[] colors, float[] thickness,
                                      float[] radii, float smoothness) {
        core().getOutlinePipeline().drawOutline(tx(x), ty(y), w * zoom, h * zoom, colors, scaled(thickness),
                scaled(radii), smoothness);
    }

    private static void textureSubmit(Identifier id, float x, float y, float w, float h, float u0, float v0,
                                      float u1, float v1, int[] colors, float[] radii, float smoothness) {
        core().getTexturePipeline().drawTexture(id, tx(x), ty(y), w * zoom, h * zoom, u0, v0, u1, v1, colors,
                scaled(radii), smoothness);
    }

    private static void textureSubmit(Identifier id, float x, float y, float w, float h, float u0, float v0,
                                      float u1, float v1, int[] colors, float[] radii, float smoothness,
                                      float rotation, com.mojang.blaze3d.textures.FilterMode filter) {
        core().getTexturePipeline().drawTexture(id, tx(x), ty(y), w * zoom, h * zoom, u0, v0, u1, v1, colors,
                scaled(radii), smoothness, rotation, filter);
    }

    private static void blurSubmit(float x, float y, float w, float h, float radius, float[] radii, int tint) {
        core().getBlurPipeline().drawBlur(tx(x), ty(y), w * zoom, h * zoom, radius, scaled(radii), tint);
    }

    private static void bevelSubmit(float x, float y, float w, float h, int[] colors, float[] cuts) {
        core().getBeveledRectPipeline().drawBevel(tx(x), ty(y), w * zoom, h * zoom, colors, scaled(cuts));
    }

    private static void bevelOutlineSubmit(float x, float y, float w, float h, int[] colors, float[] thickness,
                                           float[] cuts, float smoothness) {
        core().getBeveledOutlinePipeline().drawBevelOutline(tx(x), ty(y), w * zoom, h * zoom, colors,
                scaled(thickness), scaled(cuts), smoothness);
    }

    private static int[] solid4(int color) {
        java.util.Arrays.fill(SOLID_4, color);
        return SOLID_4;
    }

    private static int[] solid8(int color) {
        java.util.Arrays.fill(SOLID_8, color);
        return SOLID_8;
    }

    private static int[] solid9(int color) {
        java.util.Arrays.fill(SOLID_9, color);
        return SOLID_9;
    }

    private static float[] radii4(float radius) {
        java.util.Arrays.fill(RADII_4, radius);
        return RADII_4;
    }

    private static float[] cuts4(float cut) {
        java.util.Arrays.fill(CUTS_4, cut);
        return CUTS_4;
    }

    private static float[] thickness8(float thickness) {
        java.util.Arrays.fill(THICKNESS_8, thickness);
        return THICKNESS_8;
    }

    private static float[] radii4(float topLeft, float topRight, float bottomRight, float bottomLeft) {
        RADII_4[0] = topLeft;
        RADII_4[1] = topRight;
        RADII_4[2] = bottomRight;
        RADII_4[3] = bottomLeft;
        return RADII_4;
    }

    private static float[] cuts4(float topLeft, float topRight, float bottomRight, float bottomLeft) {
        CUTS_4[0] = topLeft;
        CUTS_4[1] = topRight;
        CUTS_4[2] = bottomRight;
        CUTS_4[3] = bottomLeft;
        return CUTS_4;
    }

    private static axelotol.util.render.shader.RenderCore core;

    private static axelotol.util.render.shader.RenderCore core() {
        if (core != null) return core;
        AxelotolClient client = AxelotolClient.getInstance();
        if (client == null || client.getCore() == null) return null;
        core = client.getCore().getRenderCore();
        return core;
    }

    public static void dropCore() {
        core = null;
    }

    public static void flushText() {
        axelotol.util.render.shader.RenderCore c = core();
        if (c != null) c.flushText();
    }

    public static void flushRects() {
        axelotol.util.render.shader.RenderCore c = core();
        if (c != null) c.getRectPipeline().flush();
    }

    public static void flushOutlines() {
        axelotol.util.render.shader.RenderCore c = core();
        if (c != null) c.getOutlinePipeline().flush();
    }

    public static void flushTextures() {
        axelotol.util.render.shader.RenderCore c = core();
        if (c != null) c.getTexturePipeline().flush();
    }

    public static void flushEspBoxes() {
        axelotol.util.render.shader.RenderCore c = core();
        if (c != null) c.getEspBoxPipeline().flush();
    }

    public static void flushBatches() {
        flushRects();
        flushOutlines();
        flushTextures();
        flushEspBoxes();
        flushText();
    }

    public static int getFixedScaledWidth() {
        var mc = MinecraftClient.getInstance();
        if (mc == null) return 960;
        var window = mc.getWindow();
        if (window == null || window.getFramebufferWidth() <= 0) return 960;
        return (int) Math.ceil((double) window.getFramebufferWidth() / FIXED_GUI_SCALE);
    }

    public static int getFixedScaledHeight() {
        var mc = MinecraftClient.getInstance();
        if (mc == null) return 540;
        var window = mc.getWindow();
        if (window == null || window.getFramebufferHeight() <= 0) return 540;
        return (int) Math.ceil((double) window.getFramebufferHeight() / FIXED_GUI_SCALE);
    }

    public static float getFixedGuiScale() {
        return FIXED_GUI_SCALE;
    }

    public static float getScaleMultiplier() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null) return 1f;
        float currentScale = (float) client.getWindow().getScaleFactor();
        return currentScale > 0f ? FIXED_GUI_SCALE / currentScale : 1f;
    }

    public static double toFixedX(double mouseX) {
        var mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null || mc.getWindow().getScaledWidth() <= 0) return mouseX;
        return mouseX * (double) getFixedScaledWidth() / (double) mc.getWindow().getScaledWidth();
    }

    public static double toFixedY(double mouseY) {
        var mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null || mc.getWindow().getScaledHeight() <= 0) return mouseY;
        return mouseY * (double) getFixedScaledHeight() / (double) mc.getWindow().getScaledHeight();
    }

    public static double cursorFixedX() {
        var mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null || mc.getWindow().getWidth() <= 0) return 0;
        return mc.mouse.getX() * (double) getFixedScaledWidth() / (double) mc.getWindow().getWidth();
    }

    public static double cursorFixedY() {
        var mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null || mc.getWindow().getHeight() <= 0) return 0;
        return mc.mouse.getY() * (double) getFixedScaledHeight() / (double) mc.getWindow().getHeight();
    }

    public static boolean isBlurEnabled() {
        return blurEnabled && blurAllowed;
    }

    public static void setBlurEnabled(boolean enabled) {
        blurEnabled = enabled;
    }

    public static void setBlurAllowed(boolean allowed) {
        blurAllowed = allowed;
    }

    public static void beginOverlay() {
        if (overlayDepth++ > 0) return;
        inOverlayMode = true;

        flushBatches();

        axelotol.util.render.pipeline.BlurPipeline.nextFrame();
        axelotol.util.theme.Palette.refresh();

    }

    public static void endOverlay() {
        if (overlayDepth == 0) return;
        if (--overlayDepth > 0) return;

        flushBatches();

        inOverlayMode = false;
    }

    public static void backgroundImage(float opacity) {
        backgroundImage(opacity, 1.0f);
    }

    public static void backgroundImage(float opacity, float zoom) {
        int screenWidth = getFixedScaledWidth();
        int screenHeight = getFixedScaledHeight();

        float zoomedWidth = screenWidth * zoom;
        float zoomedHeight = screenHeight * zoom;
        float offsetX = (screenWidth - zoomedWidth) / 2f;
        float offsetY = (screenHeight - zoomedHeight) / 2f;

        int alpha = (int) (opacity * 255);
        int color = (alpha << 24) | 0xFFFFFF;
        textureSmooth(BACKGROUND_TEXTURE, offsetX, offsetY, zoomedWidth, zoomedHeight, color);
    }

    public static void backgroundImage(float x, float y, float width, float height, float opacity) {
        int alpha = (int) (opacity * 255);
        int color = (alpha << 24) | 0xFFFFFF;
        textureSmooth(BACKGROUND_TEXTURE, x, y, width, height, color);
    }

    public static void rect(float x, float y, float width, float height, int color) {
        rectSubmit(x, y, width, height, solid4(color), ZERO_RADII_4);
    }

    public static void rect(float x, float y, float width, float height, int color, float radius) {
        rectSubmit(x, y, width, height, solid4(color), radii4(radius));
    }

    public static void shadow(float x, float y, float width, float height, int color, float radius, float feather) {
        rectSubmit(x, y, width, height, solid4(color), radii4(radius), 0f, feather);
    }

    public static void rect(float x, float y, float width, float height, int color,
                            float topLeft, float topRight, float bottomRight, float bottomLeft) {
        float[] radii = radii4(topLeft, topRight, bottomRight, bottomLeft);
        rectSubmit(x, y, width, height, solid9(color), radii);
    }

    public static void gradientRect(float x, float y, float width, float height,
                                    int[] colors, float radius) {
        rectSubmit(x, y, width, height, colors, radii4(radius));
    }

    public static void gradientRect(float x, float y, float width, float height,
                                    int topLeft, int topRight, int bottomRight, int bottomLeft,
                                    float radius) {
        COLORS_4[0] = topLeft;
        COLORS_4[1] = topRight;
        COLORS_4[2] = bottomRight;
        COLORS_4[3] = bottomLeft;
        gradientRect(x, y, width, height, COLORS_4, radius);
    }

    public static void gradientRect(float x, float y, float width, float height,
                                    int topLeft, int topRight, int bottomRight, int bottomLeft,
                                    float radiusTopLeft, float radiusTopRight,
                                    float radiusBottomRight, float radiusBottomLeft) {
        COLORS_4[0] = topLeft;
        COLORS_4[1] = topRight;
        COLORS_4[2] = bottomRight;
        COLORS_4[3] = bottomLeft;
        gradientRect(x, y, width, height, COLORS_4,
                radiusTopLeft, radiusTopRight, radiusBottomRight, radiusBottomLeft);
    }

    public static void gradientRect(float x, float y, float width, float height,
                                    int[] colors, float topLeft, float topRight,
                                    float bottomRight, float bottomLeft) {
        float[] radii = radii4(topLeft, topRight, bottomRight, bottomLeft);
        rectSubmit(x, y, width, height, colors, radii);
    }

    public static void gradientRect9(float x, float y, float width, float height,
                                     int topLeft, int topCenter, int topRight,
                                     int leftCenter, int center, int rightCenter,
                                     int bottomLeft, int bottomCenter, int bottomRight,
                                     float radius) {
        int[] colors = COLORS_9;
        colors[0] = topLeft;
        colors[1] = topCenter;
        colors[2] = topRight;
        colors[3] = leftCenter;
        colors[4] = center;
        colors[5] = rightCenter;
        colors[6] = bottomLeft;
        colors[7] = bottomCenter;
        colors[8] = bottomRight;
        rectSubmit(x, y, width, height, colors, radii4(radius));
    }

    public static void gradientRect9(float x, float y, float width, float height,
                                     int[] colors9, float radius) {
        rectSubmit(x, y, width, height, colors9, radii4(radius));
    }

    public static void gradientRect9(float x, float y, float width, float height,
                                     int[] colors9, float topLeft, float topRight,
                                     float bottomRight, float bottomLeft) {
        float[] radii = radii4(topLeft, topRight, bottomRight, bottomLeft);
        rectSubmit(x, y, width, height, colors9, radii);
    }

    public static void gradientRect9(float x, float y, float width, float height,
                                     int topLeft, int topCenter, int topRight,
                                     int leftCenter, int center, int rightCenter,
                                     int bottomLeft, int bottomCenter, int bottomRight,
                                     float radius, float innerBlur) {
        int[] colors = COLORS_9;
        colors[0] = topLeft;
        colors[1] = topCenter;
        colors[2] = topRight;
        colors[3] = leftCenter;
        colors[4] = center;
        colors[5] = rightCenter;
        colors[6] = bottomLeft;
        colors[7] = bottomCenter;
        colors[8] = bottomRight;
        rectSubmit(x, y, width, height, colors, radii4(radius), innerBlur);
    }

    public static void gradientRect9(float x, float y, float width, float height,
                                     int[] colors9, float radius, float innerBlur) {
        rectSubmit(x, y, width, height, colors9, radii4(radius), innerBlur);
    }

    public static void outline(float x, float y, float width, float height, float thickness, int color) {
        float[] thicknesses = thickness8(thickness);
        outlineSubmit(x, y, width, height, solid8(color), thicknesses, ZERO_RADII_4, 1.0f);
    }

    public static void outline(float x, float y, float width, float height, float thickness, int color, float radius) {
        float[] thicknesses = thickness8(thickness);
        outlineSubmit(x, y, width, height, solid8(color), thicknesses, radii4(radius), 1.0f);
    }

    public static void outline(float x, float y, float width, float height, float thickness, int color,
                               float topLeft, float topRight, float bottomRight, float bottomLeft) {
        float[] thicknesses = thickness8(thickness);
        float[] radii = radii4(topLeft, topRight, bottomRight, bottomLeft);
        outlineSubmit(x, y, width, height, solid8(color), thicknesses, radii, 1.0f);
    }

    public static void gradientOutline(float x, float y, float width, float height, float thickness,
                                       int[] colors, float radius) {
        float[] thicknesses = thickness8(thickness);
        float[] radii = radii4(radius);
        outlineSubmit(x, y, width, height, colors, thicknesses, radii, 1.0f);
    }

    public static void bevel(float x, float y, float width, float height, int color, float cut) {
        flushBatches();
        float[] cuts = cuts4(cut);
        bevelSubmit(x, y, width, height, solid4(color), cuts);
    }

    public static void bevel(float x, float y, float width, float height, int color,
                             float topLeft, float topRight, float bottomRight, float bottomLeft) {
        flushBatches();
        float[] cuts = cuts4(topLeft, topRight, bottomRight, bottomLeft);
        bevelSubmit(x, y, width, height, solid4(color), cuts);
    }

    public static void bevelGradient(float x, float y, float width, float height,
                                     int[] colors, float cut) {
        flushBatches();
        float[] cuts = cuts4(cut);
        bevelSubmit(x, y, width, height, colors, cuts);
    }

    public static void bevelGradient(float x, float y, float width, float height,
                                     int[] colors,
                                     float topLeft, float topRight, float bottomRight, float bottomLeft) {
        flushBatches();
        float[] cuts = cuts4(topLeft, topRight, bottomRight, bottomLeft);
        bevelSubmit(x, y, width, height, colors, cuts);
    }

    public static void bevelOutline(float x, float y, float width, float height, float thickness, int color, float cut) {
        flushBatches();
        float[] thicknesses = thickness8(thickness);
        float[] cuts = cuts4(cut);
        bevelOutlineSubmit(x, y, width, height, solid8(color), thicknesses, cuts, 1.0f);
    }

    public static void bevelOutline(float x, float y, float width, float height, float thickness, int color,
                                    float topLeft, float topRight, float bottomRight, float bottomLeft) {
        flushBatches();
        float[] thicknesses = thickness8(thickness);
        float[] cuts = cuts4(topLeft, topRight, bottomRight, bottomLeft);
        bevelOutlineSubmit(x, y, width, height, solid8(color), thicknesses, cuts, 1.0f);
    }

    public static void blur(float x, float y, float width, float height, float blurRadius, int tintColor) {
        if (!blurEnabled) return;
        flushBatches();
        float[] radii = ZERO_RADII_4;
        blurSubmit(x, y, width, height, blurRadius, radii, tintColor);
    }

    public static void blur(float x, float y, float width, float height, float blurRadius, float cornerRadius, int tintColor) {
        if (!blurEnabled) return;
        flushBatches();
        float[] radii = radii4(cornerRadius);
        blurSubmit(x, y, width, height, blurRadius, radii, tintColor);
    }

    public static void blur(float x, float y, float width, float height, float blurRadius,
                            float topLeft, float topRight, float bottomRight, float bottomLeft, int tintColor) {
        if (!blurEnabled) return;
        flushBatches();
        float[] radii = radii4(topLeft, topRight, bottomRight, bottomLeft);
        blurSubmit(x, y, width, height, blurRadius, radii, tintColor);
    }

    public static void texture(Identifier id, float x, float y, float width, float height, int color) {
        texture(id, x, y, width, height, 0, 0, 1, 1, color, 1f, 0f);
    }

    public static void texture(Identifier id, float x, float y, float width, float height, float smoothness, int color) {
        texture(id, x, y, width, height, 0, 0, 1, 1, color, smoothness, 0f);
    }

    public static void texture(Identifier id, float x, float y, float width, float height, float smoothness, float radius, int color) {
        texture(id, x, y, width, height, 0, 0, 1, 1, color, smoothness, radius);
    }

    public static void texture(Identifier id, float x, float y, float width, float height,
                               float u0, float v0, float u1, float v1, int color) {
        texture(id, x, y, width, height, u0, v0, u1, v1, color, 1f, 0f);
    }

    public static void texture(Identifier id, float x, float y, float width, float height,
                               float u0, float v0, float u1, float v1, int color, float radius) {
        texture(id, x, y, width, height, u0, v0, u1, v1, color, 1f, radius);
    }

    public static void texture(Identifier id, float x, float y, float width, float height,
                               float u0, float v0, float u1, float v1, int color, float smoothness, float radius) {
        textureSubmit(id, x, y, width, height, u0, v0, u1, v1, solid4(color), radii4(radius), smoothness);
    }

    public static void textureNearest(Identifier id, float x, float y, float width, float height, int color) {
        textureSubmit(id, x, y, width, height, 0f, 0f, 1f, 1f, solid4(color), ZERO_RADII_4, 0f, 0f,
                com.mojang.blaze3d.textures.FilterMode.NEAREST);
    }

    public static void textureNearest(Identifier id, float x, float y, float width, float height,
                                      float u0, float v0, float u1, float v1, int color) {
        textureSubmit(id, x, y, width, height, u0, v0, u1, v1, solid4(color), ZERO_RADII_4, 0f, 0f,
                com.mojang.blaze3d.textures.FilterMode.NEAREST);
    }

    public static void textureSmooth(Identifier id, float x, float y, float width, float height, int color) {
        textureSubmit(id, x, y, width, height, 0f, 0f, 1f, 1f, solid4(color), ZERO_RADII_4, 0f, 0f,
                        com.mojang.blaze3d.textures.FilterMode.LINEAR);
    }

    public static void textureSmooth(Identifier id, float x, float y, float width, float height,
                                     float u0, float v0, float u1, float v1, int color) {
        textureSubmit(id, x, y, width, height, u0, v0, u1, v1, solid4(color), ZERO_RADII_4, 0f, 0f,
                        com.mojang.blaze3d.textures.FilterMode.LINEAR);
    }

    public static void textureSmooth(Identifier id, float x, float y, float width, float height, int color, float radius) {
        textureSubmit(id, x, y, width, height, 0f, 0f, 1f, 1f, solid4(color), radii4(radius), 0f, 0f,
                        com.mojang.blaze3d.textures.FilterMode.LINEAR);
    }

    public static void textureRotated(Identifier id, float x, float y, float width, float height, int color, float angle) {
        textureSubmit(id, x, y, width, height, 0f, 0f, 1f, 1f, solid4(color), ZERO_RADII_4, 0f, angle,
                        com.mojang.blaze3d.textures.FilterMode.LINEAR);
    }

    public static void drawGpuTexture(com.mojang.blaze3d.textures.GpuTexture gpuTexture,
                                      float x, float y, float width, float height,
                                      float radius, int alpha) {
        if (gpuTexture == null) return;
        float[] radii = {radius, radius, radius, radius};
        int c = (Math.max(0, Math.min(255, alpha)) << 24) | 0x00FFFFFF;
        int[] colors = {c, c, c, c};
        core().getTexturePipeline().drawGpuTexture(
                gpuTexture, tx(x), ty(y), width * zoom, height * zoom,
                0f, 0f, 1f, 1f, colors, radii, 0.5f,
                com.mojang.blaze3d.textures.FilterMode.LINEAR
        );
    }

    public static void drawTexture(DrawContext context, Identifier id,
                                   float x, float y, float width, float height,
                                   float u, float v, float regionWidth, float regionHeight,
                                   float textureWidth, float textureHeight,
                                   int color) {
        float u0 = u / textureWidth;
        float v0 = v / textureHeight;
        float u1 = (u + regionWidth) / textureWidth;
        float v1 = (v + regionHeight) / textureHeight;

        texture(id, x, y, width, height, u0, v0, u1, v1, color, 1f, 0f);
    }

    public static void drawTexture(DrawContext context, Identifier id,
                                   float x, float y, float width, float height,
                                   float u, float v, float regionWidth, float regionHeight,
                                   float textureWidth, float textureHeight,
                                   int color, float radius) {
        float u0 = u / textureWidth;
        float v0 = v / textureHeight;
        float u1 = (u + regionWidth) / textureWidth;
        float v1 = (v + regionHeight) / textureHeight;

        texture(id, x, y, width, height, u0, v0, u1, v1, color, 1f, radius);
    }

    public static void drawSprite(Sprite sprite, float x, float y, float width, float height, int color) {
        drawSprite(sprite, x, y, width, height, color, true);
    }

    public static void drawSprite(Sprite sprite, float x, float y, float width, float height, int color, boolean pixelPerfect) {
        if (sprite == null || width == 0 || height == 0) return;

        float smoothness = pixelPerfect ? 1f : 0f;
        texture(sprite.getAtlasId(), x, y, width, height,
                sprite.getMinU(), sprite.getMinV(),
                sprite.getMaxU(), sprite.getMaxV(),
                color, smoothness, 0f);
    }

    public static void drawSpriteSmooth(Sprite sprite, float x, float y, float width, float height, int color) {
        drawSprite(sprite, x, y, width, height, color, false);
    }

    public static void espBox(float x, float y, float width, float height, int color, int style,
                              float thickness) {
        core().getEspBoxPipeline()
                .draw(tx(x), ty(y), width * zoom, height * zoom, color, style, thickness * zoom);
    }

    public static void crosshair(float x, float y, float scale, int style, float length, float thickness, float gap,
                                 float radius, float dot, float outline, int indicator, float charge, float hit, int color) {
        core().getCrosshairPipeline().draw(x, y, scale, style, length, thickness, gap, radius, dot, outline, indicator, charge, hit, color);
    }

    public static void glowOutline(float x, float y, float width, float height, float thickness,
                                   int color, float radius, float progress, float baseAlpha) {
        flushBatches();
        float[] radii = radii4(radius);
        core().getGlowOutlinePipeline()
                .drawGlowOutline(x, y, width, height, color, thickness, radii, progress, baseAlpha);
    }

    public static void auraGlow(float x, float y, float width, float height, float radius,
                                int colorA, int colorB, float spread, float intensity,
                                float phase, float rim) {
        if (intensity <= 0.01f || width <= 0f || height <= 0f) return;
        flushBatches();
        core().getAuraGlowPipeline()
                .drawAura(tx(x), ty(y), width * zoom, height * zoom, radii4(radius * zoom), colorA, colorB,
                        spread * zoom, intensity, phase, rim);
    }

    public static void glowOutline(float x, float y, float width, float height, float thickness,
                                   int color, float topLeft, float topRight, float bottomRight, float bottomLeft,
                                   float progress, float baseAlpha) {
        flushBatches();
        float[] radii = radii4(topLeft, topRight, bottomRight, bottomLeft);
        core().getGlowOutlinePipeline()
                .drawGlowOutline(x, y, width, height, color, thickness, radii, progress, baseAlpha);
    }

    public static Matrix4f createProjection() {
        int width = getFixedScaledWidth();
        int height = getFixedScaledHeight();
        if (width != projWidth || height != projHeight) {
            projWidth = width;
            projHeight = height;
            PROJECTION.identity().ortho(0, width, height, 0, -1000, 1000);
        }
        return PROJECTION;
    }

    public static void arc(DrawContext context, float x, float y, float size, float thickness, float degree,
                           float rotation, int color, boolean overrideContext) {
        arc(createProjection(), x, y, size, thickness, degree, rotation, color, overrideContext);
    }

    public static void arc(DrawContext context, float x, float y, float size, float thickness, float degree,
                           float rotation, boolean overrideContext, int... colors) {
        arc(createProjection(), x, y, size, thickness, degree, rotation, overrideContext, colors);
    }

    public static void arc(Matrix4f matrix, float x, float y, float size, float thickness, float degree, float rotation,
                           int color, boolean overrideContext) {
        if (overrideContext) {
            OVERRIDE_TASKS.add(() -> Arc2D.draw(matrix, x, y, size, thickness, degree, rotation, Z_OVERRIDE, color));
            return;
        }
        flushBatches();
        Arc2D.draw(matrix, x, y, size, thickness, degree, rotation, Z_OVERRIDE, color);
    }

    public static void arc(Matrix4f matrix, float x, float y, float size, float thickness, float degree, float rotation,
                           boolean overrideContext, int... colors) {
        if (overrideContext) {
            OVERRIDE_TASKS.add(() -> Arc2D.draw(matrix, x, y, size, thickness, degree, rotation, Z_OVERRIDE, colors));
            return;
        }
        flushBatches();
        Arc2D.draw(matrix, x, y, size, thickness, degree, rotation, Z_OVERRIDE, colors);
    }

    public static void arc(float x, float y, float size, float thickness, float degree, float rotation, int color) {
        flushBatches();
        Arc2D.draw(createProjection(), tx(x), ty(y), size * zoom, thickness * zoom, degree, rotation, Z_OVERRIDE, color);
    }

    public static void sector(float x, float y, float size, float thickness, float degree, float rotation, int color) {
        flushBatches();
        Arc2D.draw(createProjection(), tx(x), ty(y), size * zoom, thickness * zoom, degree, rotation, Z_OVERRIDE, false, color);
    }

    public static void arc(float x, float y, float size, float thickness, float degree, float rotation, int... colors) {
        flushBatches();
        Arc2D.draw(createProjection(), tx(x), ty(y), size * zoom, thickness * zoom, degree, rotation, Z_OVERRIDE, colors);
    }

    public static void arcOutline(float x, float y, float size, float arcThickness, float degree,
                                  float rotation, float outlineThickness, int fillColor, int outlineColor) {
        flushBatches();
        ArcOutline2D.draw(createProjection(), tx(x), ty(y), size * zoom, arcThickness * zoom, degree, rotation, outlineThickness * zoom, fillColor, outlineColor, Z_OVERRIDE);
    }

    public static void arcOutline(DrawContext context, float x, float y, float size, float arcThickness, float degree,
                                  float rotation, float outlineThickness, int fillColor, int outlineColor, boolean overrideContext) {
        Matrix4f matrix = createProjection();
        if (overrideContext) {
            OVERRIDE_TASKS.add(() -> ArcOutline2D.draw(matrix, x, y, size, arcThickness, degree, rotation, outlineThickness, fillColor, outlineColor, Z_OVERRIDE));
            return;
        }
        flushBatches();
        ArcOutline2D.draw(matrix, x, y, size, arcThickness, degree, rotation, outlineThickness, fillColor, outlineColor, Z_OVERRIDE);
    }

    public static void arcOutline(Matrix4f matrix, float x, float y, float size, float arcThickness, float degree,
                                  float rotation, float outlineThickness, int fillColor, int outlineColor) {
        flushBatches();
        ArcOutline2D.draw(matrix, x, y, size, arcThickness, degree, rotation, outlineThickness, fillColor, outlineColor, Z_OVERRIDE);
    }

    public static void flushOverrideTasks() {
        flushBatches();
        for (Runnable task : OVERRIDE_TASKS) {
            task.run();
        }
        OVERRIDE_TASKS.clear();
    }

    public static boolean isInOverlayMode() {
        return inOverlayMode;
    }

    public static void cleanup() {
        OVERRIDE_TASKS.clear();
        Arc2D.shutdown();
        ArcOutline2D.shutdown();
    }
}
