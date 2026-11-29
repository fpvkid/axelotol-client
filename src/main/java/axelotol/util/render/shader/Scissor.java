package axelotol.util.render.shader;

import com.mojang.blaze3d.systems.RenderPass;
import net.minecraft.client.MinecraftClient;
import axelotol.util.render.Render2D;

public final class Scissor {
    private static final Rect[] stack = new Rect[32];
    private static int depth;

    public static void enable(float x, float y, float width, float height, float guiScale) {
        if (depth == stack.length) throw new IllegalStateException("Scissor stack overflow");
        var window = MinecraftClient.getInstance().getWindow();
        Rect rect = Rect.scaled(Render2D.tx(x), Render2D.ty(y), width * Render2D.zoom(),
                height * Render2D.zoom(), guiScale, window.getFramebufferWidth(), window.getFramebufferHeight());
        if (depth > 0) rect = rect.intersect(stack[depth - 1]);
        Render2D.flushBatches();
        stack[depth++] = rect;
    }

    public static void enable(float x, float y, float width, float height) {
        enable(x, y, width, height, (float) MinecraftClient.getInstance().getWindow().getScaleFactor());
    }

    public static void disable() {
        if (depth == 0) return;
        Render2D.flushBatches();
        stack[--depth] = null;
    }

    public static void reset() {
        if (depth == 0) return;
        Render2D.flushBatches();
        while (depth > 0) stack[--depth] = null;
    }

    public static void apply(RenderPass pass) {
        if (depth == 0) return;
        Rect rect = stack[depth - 1];
        pass.enableScissor(rect.x, rect.y, rect.width, rect.height);
    }

    record Rect(int x, int y, int width, int height) {
        static Rect scaled(float x, float y, float width, float height, float scale, int screenWidth, int screenHeight) {
            int left = (int) Math.floor(x * scale);
            int bottom = (int) Math.floor(screenHeight - (y + height) * scale);
            int right = (int) Math.ceil((x + width) * scale);
            int top = (int) Math.ceil(screenHeight - y * scale);
            return new Rect(left, bottom, Math.max(0, right - left), Math.max(0, top - bottom))
                    .intersect(new Rect(0, 0, screenWidth, screenHeight));
        }

        Rect intersect(Rect other) {
            int left = Math.max(x, other.x);
            int bottom = Math.max(y, other.y);
            int right = Math.min(x + width, other.x + other.width);
            int top = Math.min(y + height, other.y + other.height);
            return new Rect(left, bottom, Math.max(0, right - left), Math.max(0, top - bottom));
        }
    }
}
