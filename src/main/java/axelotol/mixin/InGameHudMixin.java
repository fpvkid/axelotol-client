package axelotol.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import axelotol.events.api.EventManager;
import axelotol.events.impl.HotbarItemRenderEvent;
import axelotol.modules.impl.render.NoRender;
import axelotol.modules.impl.render.BetterTab;
import axelotol.screens.hud.PlayerListAnimator;
import axelotol.screens.hud.Hotbar;

@Mixin(InGameHud.class)
public abstract class InGameHudMixin {

    @Shadow
    @Final
    private MinecraftClient client;

    @Shadow private int renderHealthValue;
    @Shadow protected abstract PlayerEntity getCameraPlayer();
    @Shadow protected abstract LivingEntity getRiddenEntity();
    @Shadow protected abstract int getHeartCount(LivingEntity entity);
    @Shadow protected abstract int getHeartRows(int hearts);
    @Shadow protected abstract int getAirBubbleY(int hearts, int y);
    @Shadow protected abstract InGameHud.BarType getCurrentBarType();

    @WrapMethod(method = "renderMainHud")
    private void axelotol$placeHotbar(DrawContext context, RenderTickCounter ticks, Operation<Void> original) {
        if (!Hotbar.replacesVanilla()) {
            original.call(context, ticks);
            return;
        }
        int bottom = context.getScaledWindowHeight();
        int top = bottom - 18;
        if (getCurrentBarType() != InGameHud.BarType.EMPTY) top = bottom - 27;
        if (client.interactionManager.hasExperienceBar() && client.player.experienceLevel > 0) top = Math.min(top, bottom - 35);
        int hearts = getHeartCount(getRiddenEntity());
        if (hearts > 0) top = Math.min(top, bottom - 39 - (getHeartRows(hearts) - 1) * 10);
        PlayerEntity player = getCameraPlayer();
        if (player != null && client.interactionManager.hasStatusBars()) {
            float health = Math.max(player.getMaxHealth(), Math.max(renderHealthValue, player.getHealth()));
            int rows = (int) Math.ceil((health + Math.ceil(player.getAbsorptionAmount())) / 20f);
            int gap = Math.max(3, 12 - rows);
            top = Math.min(top, bottom - 42 - (rows - 1) * gap);
            if (player.getArmor() > 0) top = Math.min(top, bottom - 49 - (rows - 1) * gap);
            if (player.isSubmergedInWater() || player.getAir() < player.getMaxAir()) {
                top = Math.min(top, getAirBubbleY(hearts, bottom - (hearts == 0 ? 59 : 49)));
            }
        }
        Hotbar.placeStatus(context, bottom - 18 - top);
        try {
            original.call(context, ticks);
        } finally {
            context.getMatrices().popMatrix();
        }
    }

    @Unique
    private int axelotolCurrentHotbarIndex = 0;

    @Inject(method = "renderHotbar", at = @At("HEAD"), cancellable = true)
    private void onRenderHotbarStart(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        axelotolCurrentHotbarIndex = 0;
        if (axelotol.screens.hud.Hotbar.replacesVanilla()) ci.cancel();
    }

    @Inject(method = "renderHeldItemTooltip", at = @At("HEAD"), cancellable = true)
    private void axelotol$hideItemName(DrawContext context, CallbackInfo ci) {
        if (axelotol.screens.hud.Hotbar.replacesVanilla()) ci.cancel();
    }

    @WrapOperation(
            method = "renderHotbar",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/hud/InGameHud;renderHotbarItem(Lnet/minecraft/client/gui/DrawContext;IILnet/minecraft/client/render/RenderTickCounter;Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/item/ItemStack;I)V"
            )
    )
    private void onRenderHotbarItem(InGameHud instance, DrawContext context, int x, int y, RenderTickCounter tickCounter, PlayerEntity player, ItemStack stack, int seed, Operation<Void> original) {
        int hotbarIndex = axelotolCurrentHotbarIndex;

        if (axelotolCurrentHotbarIndex < 9) {
            axelotolCurrentHotbarIndex++;
        }

        HotbarItemRenderEvent event = new HotbarItemRenderEvent(stack, hotbarIndex);
        EventManager.callEvent(event);
        original.call(instance, context, x, y, tickCounter, player, event.getStack(), seed);
    }

    @Inject(method = "renderNauseaOverlay", at = @At("HEAD"), cancellable = true)
    private void onRenderNauseaOverlay(DrawContext context, float nauseaStrength, CallbackInfo ci) {
        if (NoRender.on("Тошнота")) {
            ci.cancel();
        }
    }

    @Inject(method = "renderPlayerList", at = @At("HEAD"), cancellable = true)
    private void axelotol$renderAnimatedPlayerList(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        BetterTab tab = BetterTab.getInstance();
        if (tab == null || !tab.isState()) {
            if (!axelotol.util.media.CaptureContext.isCleanPass()) PlayerListAnimator.reset();
            return;
        }
        PlayerListAnimator.render(context, client.inGameHud.getPlayerListHud(), tab);
        ci.cancel();
    }

    @Inject(method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V", at = @At("HEAD"), cancellable = true)
    private void onRenderScoreboard(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (NoRender.on("Скорборд")) {
            ci.cancel();
        }
    }

    @Inject(method = "renderCrosshair(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V", at = @At("HEAD"), cancellable = true, require = 1)
    private void axelotol$hideVanillaCrosshair(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (client.currentScreen instanceof axelotol.screens.GameOverlayScreen) {
            ci.cancel();
            return;
        }
        axelotol.modules.impl.render.Crosshair crosshair = axelotol.modules.impl.render.Crosshair.getInstance();
        if (crosshair != null && crosshair.isState() && crosshair.hidesVanilla()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderBossBarHud", at = @At("HEAD"), cancellable = true)
    private void onRenderBossBar(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (NoRender.on("Боссбар")) {
            ci.cancel();
        }
    }

    @Inject(method = "renderStatusEffectOverlay", at = @At("HEAD"), cancellable = true)
    private void axelotol$disableVanillaStatusEffects(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        axelotol.modules.impl.render.Hud hud = axelotol.modules.impl.render.Hud.getInstance();
        if (hud != null && hud.isState() && hud.interfaceSettings.isSelected("Potions")) {
            ci.cancel();
        }
    }

}
