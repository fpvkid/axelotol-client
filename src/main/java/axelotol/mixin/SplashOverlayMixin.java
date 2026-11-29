package axelotol.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.resource.ResourceReload;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import axelotol.screens.menu.LoadingScreen;
import axelotol.screens.menu.MenuMusic;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SplashOverlay.class)
public abstract class SplashOverlayMixin {

    private static final int BACKDROP = 0xFF050507;

    @Shadow @Final private MinecraftClient client;
    @Shadow @Final private ResourceReload reload;
    @Shadow @Final private boolean reloading;
    @Shadow private float progress;
    @Shadow private long reloadCompleteTime;
    @Shadow private long reloadStartTime;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void resetLoading(CallbackInfo ci) {
        LoadingScreen.get().reset();
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void axelotolSplash(DrawContext context, int mouseX, int mouseY, float deltaTicks, CallbackInfo ci) {
        long time = Util.getMeasuringTimeMs();
        if (this.reloading && this.reloadStartTime == -1L) this.reloadStartTime = time;

        float done = this.reloadCompleteTime > -1L ? (time - this.reloadCompleteTime) / 220f : -1f;
        float start = this.reloadStartTime > -1L ? (time - this.reloadStartTime) / 180f : -1f;
        float opacity;

        if (done >= 0f) {
            if (this.client.currentScreen != null) {
                this.client.currentScreen.renderWithTooltip(context, 0, 0, deltaTicks);
            }
            opacity = 1f - MathHelper.clamp(done, 0f, 1f);
        } else if (this.reloading) {
            if (this.client.currentScreen != null && start < 1f) {
                this.client.currentScreen.renderWithTooltip(context, mouseX, mouseY, deltaTicks);
            }
            opacity = MathHelper.clamp(start, 0f, 1f);
        } else {
            RenderSystem.getDevice().createCommandEncoder()
                    .clearColorTexture(this.client.getFramebuffer().getColorAttachment(), BACKDROP);
            opacity = 1f;
        }

        this.progress = done >= 0f ? 1f : MathHelper.clamp(this.reload.getProgress(), 0f, 1f);
        LoadingScreen.get().render(this.progress, opacity);
        MenuMusic.play();

        if (done >= 1f) this.client.setOverlay(null);
        ci.cancel();
    }
}
