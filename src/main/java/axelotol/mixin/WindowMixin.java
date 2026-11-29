package axelotol.mixin;

import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.Icons;
import net.minecraft.client.util.Window;
import net.minecraft.resource.ResourcePack;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import axelotol.AxelotolClient;
import axelotol.util.panic.SelfDestructGuard;

import java.io.InputStream;
import java.nio.ByteBuffer;

@Mixin(Window.class)
public class WindowMixin {

    @Shadow
    @Final
    private long handle;

    @Inject(method = "setIcon", at = @At("HEAD"), cancellable = true)
    private void axelotol$applyPackIcon(ResourcePack resourcePack, Icons icons, CallbackInfo ci) {
        if (icons != null) {
            axelotol.util.panic.SelfDestructGuard.originalIcons = icons;
        }
        if (SelfDestructGuard.isActive() || axelotol.modules.impl.misc.Selfmedia.enabled()) {
            return;
        }
        try (InputStream in = AxelotolClient.class.getResourceAsStream("/assets/axelotol/icon.png")) {
            if (in == null) {
                return;
            }
            NativeImage image = NativeImage.read(in);
            int w = image.getWidth();
            int h = image.getHeight();
            ByteBuffer pixels = MemoryUtil.memAlloc(w * h * 4);
            try {
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        int argb = image.getColorArgb(x, y);
                        pixels.put((byte) ((argb >> 16) & 0xFF));
                        pixels.put((byte) ((argb >> 8) & 0xFF));
                        pixels.put((byte) (argb & 0xFF));
                        pixels.put((byte) ((argb >> 24) & 0xFF));
                    }
                }
                pixels.flip();
                try (MemoryStack stack = MemoryStack.stackPush()) {
                    GLFWImage icon = GLFWImage.malloc(stack);
                    icon.set(w, h, pixels);
                    GLFWImage.Buffer buffer = GLFWImage.malloc(1, stack);
                    buffer.put(0, icon);
                    GLFW.glfwSetWindowIcon(handle, buffer);
                    ci.cancel();
                }
            } finally {
                MemoryUtil.memFree(pixels);
                image.close();
            }
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }
}
