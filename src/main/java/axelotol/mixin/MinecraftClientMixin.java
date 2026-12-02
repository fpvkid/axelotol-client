package axelotol.mixin;

import net.minecraft.client.MinecraftClient;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.consume.UseAction;
import net.minecraft.sound.MusicSound;
import axelotol.events.impl.*;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import axelotol.AxelotolClient;
import axelotol.events.api.EventManager;
import axelotol.modules.impl.combat.TriggerBot;
import axelotol.modules.impl.combat.kkkkk;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.player.NoInteract;
import axelotol.util.perf.Lag;
import axelotol.util.perf.PerfLog;
import axelotol.screens.clickgui.ClickGui;
import axelotol.screens.menu.LangPickerScreen;
import axelotol.screens.menu.MainMenu;
import axelotol.screens.menu.TutorialScreen;
import axelotol.screens.menu.account.AccountsScreen;
import axelotol.util.config.impl.client.ClientConfig;
import axelotol.util.config.ConfigSystem;
import axelotol.util.render.font.FontRenderer;
import axelotol.util.session.SessionChanger;
import axelotol.util.window.WindowStyle;

import static axelotol.util.IMinecraft.mc;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    @Shadow
    @Nullable
    public ClientPlayerEntity player;

    @Shadow
    @Nullable
    public ClientPlayerInteractionManager interactionManager;

    @Shadow
    @Final
    public GameRenderer gameRenderer;

    @Shadow
    public ClientWorld world;

    private static boolean fontsInitialized = false;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void onInit(CallbackInfo ci) {
        AxelotolClient client = AxelotolClient.getInstance();
        if (client == null) {
            client = new AxelotolClient();
        }
        client.init();
    }

    @Inject(method = "stop", at = @At("HEAD"))
    private void onStop(CallbackInfo ci) {
        axelotol.util.media.SelfmediaRenderer.stop();
        SessionChanger.cancel();
        PerfLog.stop();
        ConfigSystem configSystem = ConfigSystem.getInstance();
        if (configSystem != null) {
            configSystem.shutdown();
        }
    }

    @Inject(method = "setScreen", at = @At("HEAD"))
    private void onSetScreen(Screen screen, CallbackInfo ci) {
        if (((MinecraftClient) (Object) this).currentScreen != screen) SessionChanger.cancel();
        if (!fontsInitialized && screen != null) {
            try {
                FontRenderer fontRenderer = AxelotolClient.getInstance().getCore().getRenderCore().getFontRenderer();
                if (fontRenderer != null && !fontRenderer.isInitialized()) {
                    fontRenderer.initialize();
                    fontsInitialized = true;
                }
            } catch (Exception ignored) {}
        }
    }

    @Inject(method = "setScreen", at = @At("TAIL"))
    private void openMainMenu(Screen screen, CallbackInfo ci) {
        MinecraftClient client = (MinecraftClient) (Object) this;
        if (axelotol.util.panic.SelfDestructGuard.isActive()) return;
        if (client.currentScreen instanceof TitleScreen title) {
            ClientConfig config = ClientConfig.getInstance();
            if (!config.isLanguageChosen()) {
                client.setScreen(new LangPickerScreen());
            } else if (config.isFirstLaunchSession() && !config.isTutorialSeen()) {
                client.setScreen(new TutorialScreen(title));
            } else {
                client.setScreen(new MainMenu(title));
            }
        } else if (client.currentScreen != null && client.currentScreen.getClass().getName().equals("ru.vidtu.ias.screen.AccountScreen")) {
            Screen parent = null;
            try {
                java.lang.reflect.Field field = client.currentScreen.getClass().getDeclaredField("parent");
                field.setAccessible(true);
                parent = (Screen) field.get(client.currentScreen);
            } catch (Throwable ignored) {}
            client.setScreen(new AccountsScreen(parent));
        }
    }

    @Shadow
    @Nullable
    public abstract net.minecraft.client.network.ServerInfo getCurrentServerEntry();

    @Unique
    private static boolean authDisconnecting;

    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screen/Screen;Z)V", at = @At("HEAD"))
    private void onDisconnect(Screen screen, boolean transferring, CallbackInfo info) {
        authDisconnecting = false;
        axelotol.util.render.shader.FrameGenRenderer.getInstance().resetHistory();
        axelotol.util.render.shader.MotionBlurRenderer.getInstance().invalidate();
        axelotol.util.render.item.ItemBoxes.clear();
        axelotol.util.render.font.VanillaLines.clear();
        ClickGui.INSTANCE.forceClose();
        if (world != null) {
            EventManager.callEvent(GameLeftEvent.get());
        }
        net.minecraft.client.network.ServerInfo currentServer = getCurrentServerEntry();
        if (currentServer != null) {
            axelotol.util.network.ReconnectManager.lastServer = currentServer;
        }
    }

    @Inject(method = "getMusicInstance", at = @At("HEAD"), cancellable = true)
    private void onGetMusicInstance(CallbackInfoReturnable<MusicSound> cir) {
        if (axelotol.screens.menu.MenuMusic.isMenu((MinecraftClient) (Object) this) || axelotol.util.desktop.MediaTracker.isPlaying()) cir.setReturnValue(null);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void onTick(CallbackInfo ci) {
        axelotol.screens.menu.MenuMusic.update();
    }

    @Inject(method = "setScreen", at = @At(value = "HEAD"), cancellable = true)
    public void setScreenHook(Screen screen, CallbackInfo ci) {
        MinecraftClient client = (MinecraftClient) (Object) this;
        if (axelotol.util.panic.SelfDestructGuard.isActive() && screen instanceof ClickGui) {
            ci.cancel();
            return;
        }

        if (ClickGui.isOpen()) {
            if (screen instanceof net.minecraft.client.gui.screen.GameMenuScreen) {
                ci.cancel();
                return;
            }
            ClickGui gui = ClickGui.INSTANCE;
            if (!gui.isClosing() && screen != client.currentScreen) {
                gui.close(screen == null);
            }
        }

        SetScreenEvent event = new SetScreenEvent(screen);
        EventManager.callEvent(event);

        AxelotolClient instance = AxelotolClient.getInstance();

        Screen eventScreen = event.getScreen();
        if (screen != eventScreen) {
            mc.setScreen(eventScreen);
            ci.cancel();
        }
    }

    @org.spongepowered.asm.mixin.injection.Redirect(method = "setScreen", at = @org.spongepowered.asm.mixin.injection.At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/Screen;removed()V"))
    private void redirectRemoved(Screen instance) {
        if (!ClickGui.preservingRemoved) {
            instance.removed();
        }
    }

    @Inject(method = "getWindowTitle", at = @At("RETURN"), cancellable = true)
    private void getWindowTitle(CallbackInfoReturnable<String> cir) {
        if (axelotol.modules.impl.misc.Selfmedia.enabled()) return;
        if (axelotol.util.panic.SelfDestructGuard.isActive()) {

            return;
        }
        cir.setReturnValue("Axelotol Client | " + axelotol.AxelotolClient.VERSION);
    }

    @Unique
    private int lastCombatPulseAge = Integer.MIN_VALUE;

    @Inject(method = "handleInputEvents", at = @At("HEAD"))
    private void combatPulse(CallbackInfo ci) {
        if (player != null) lastCombatPulseAge = player.age;
        var noWeb = axelotol.modules.impl.movement.NoWeb.getInstance();
        if (noWeb != null) noWeb.beforeInput();
        var backtrack = axelotol.modules.impl.combat.Backtrack.getInstance();
        if (backtrack != null) backtrack.beforeInput();
        var criticals = axelotol.modules.impl.combat.Criticals.getInstance();
        if (criticals != null) criticals.beforeInput();
        AngleConnection.INSTANCE.tickUpdate();
        axelotol.util.network.Outbox.flush();
        axelotol.modules.impl.combat.kkkshkea.UseAim.beforeInput();
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState()) {
            aura.pulse();
        }
        TriggerBot trigger = TriggerBot.getInstance();
        if (trigger != null && trigger.isState()) {
            trigger.pulse();
        }
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;tick()V"))
    private void combatPulseInScreen(CallbackInfo ci) {
        if (player != null && lastCombatPulseAge != player.age) {
            combatPulse(ci);
        }
    }

    @Inject(method = "handleInputEvents", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;getInventory()Lnet/minecraft/entity/player/PlayerInventory;"), cancellable = true)
    public void handleInputEventsHook(CallbackInfo ci) {
        HotBarUpdateEvent event = new HotBarUpdateEvent();
        EventManager.callEvent(event);
        if (event.isCancelled()) ci.cancel();
    }

    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
    private void onDoAttack(CallbackInfoReturnable<Boolean> cir) {
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState() && kkkkk.target != null && kkkkk.target.isAlive()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "handleBlockBreaking", at = @At("HEAD"), cancellable = true)
    private void onHandleBlockBreaking(boolean breaking, CallbackInfo ci) {
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState() && kkkkk.target != null && kkkkk.target.isAlive()) {
            if (interactionManager != null) interactionManager.cancelBlockBreaking();
            ci.cancel();
        }
    }

    @Inject(method = "doItemUse", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Hand;values()[Lnet/minecraft/util/Hand;"), cancellable = true)
    public void doItemUseHook(CallbackInfo ci) {
        if (player == null || interactionManager == null) return;
        kkkkk aura = kkkkk.getInstance();
        boolean auraCombat = aura != null && aura.isState() && kkkkk.target != null && kkkkk.target.isAlive();
        if (aura != null && aura.isState()) {
            aura.noteItemUse();
        }
        if (auraCombat) {
            for (Hand hand : Hand.values()) {
                if (axelotol.modules.impl.combat.kkkshkea.UseAim.request(hand)) {
                    ci.cancel();
                    return;
                }
                if (!player.getStackInHand(hand).isEmpty() && canUseItemInCombat(player.getStackInHand(hand))) break;
            }
            var attackHandler = AxelotolClient.getInstance().getCore().getAttackPerpetrator().getAttackHandler();
            if (attackHandler.shouldBlockRightClickInCombat() || axelotol.modules.impl.combat.CombatLock.isActionLocked()) {
                ci.cancel();
                return;
            }
            for (Hand hand : Hand.values()) {
                ItemStack stack = player.getStackInHand(hand);
                if (!canUseItemInCombat(stack)) continue;
                ActionResult result = interactionManager.interactItem(player, hand);
                if (result.isAccepted()) {
                    if (result instanceof ActionResult.Success success && success.swingSource().equals(ActionResult.SwingSource.CLIENT)) {
                        gameRenderer.firstPersonRenderer.resetEquipProgress(hand);
                        player.swingHand(hand);
                    }
                    ci.cancel();
                    return;
                }
            }
            ci.cancel();
            return;
        }
        if (NoInteract.getInstance().shouldBlockCurrentTarget()) {
            for (Hand hand : Hand.values()) {
                if (player.getStackInHand(hand).isEmpty()) continue;
                ActionResult result = interactionManager.interactItem(player, hand);
                if (result.isAccepted()) {
                    if (result instanceof ActionResult.Success success && success.swingSource().equals(ActionResult.SwingSource.CLIENT)) {
                        gameRenderer.firstPersonRenderer.resetEquipProgress(hand);
                        player.swingHand(hand);
                    }
                    ci.cancel();
                    return;
                }
            }
            ci.cancel();
        }
    }

    @Unique
    private boolean canUseItemInCombat(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.getUseAction() != UseAction.NONE) return true;
        return stack.isOf(Items.ENDER_PEARL)
                || stack.isOf(Items.WIND_CHARGE)
                || stack.isOf(Items.SPLASH_POTION)
                || stack.isOf(Items.LINGERING_POTION)
                || stack.isOf(Items.EXPERIENCE_BOTTLE)
                || stack.isOf(Items.SNOWBALL)
                || stack.isOf(Items.EGG)
                || stack.isOf(Items.CROSSBOW)
                || (stack.isOf(Items.FIREWORK_ROCKET) && player != null && player.isGliding());
    }

    @Inject(method = "onResolutionChanged", at = @At("TAIL"))
    private void applyDarkMode(CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        WindowStyle.setDarkMode(client.getWindow().getHandle());
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void tickProfileAvatarCache(CallbackInfo ci) {
        axelotol.util.discord.DiscordRPC.getInstance().tickRpc();
        axelotol.modules.impl.misc.Duplicate.applyStartupSlotIfPresent();
    }

    @Inject(method = "reloadResources()Ljava/util/concurrent/CompletableFuture;", at = @At("HEAD"))
    private void dropMeshes(CallbackInfoReturnable<java.util.concurrent.CompletableFuture<Void>> cir) {
        axelotol.util.render.shader.GlassHandsRenderer.resetTrail();
        axelotol.util.render.shader.FrameGenRenderer.getInstance().resetHistory();
        axelotol.util.render.shader.MotionBlurRenderer.getInstance().invalidate();
        axelotol.modules.impl.render.opt.CullEngine.clear();
        axelotol.util.render.item.ItemBoxes.clear();
        axelotol.util.render.font.VanillaLines.clear();
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void render(CallbackInfo ci) {
        EventManager.callEvent(McRenderEvent.INSTANCE);
        Lag.frame();
        PerfLog.endFrame((MinecraftClient) (Object) this);
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void beginFrame(CallbackInfo ci) {
        PerfLog.beginFrame();
        axelotol.util.render.pipeline.UboRing.beginFrame();
        axelotol.util.render.item.ItemRender.beginFrame();
        MinecraftClient mc = (MinecraftClient) (Object) this;
        if (mc.world != null && mc.gameRenderer != null && mc.gameRenderer.getCamera() != null) {
            var pos = mc.gameRenderer.getCamera().getCameraPos();
            axelotol.modules.impl.render.opt.CullEngine.beginFrame(pos.x, pos.y, pos.z);
        }
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;render(Lnet/minecraft/client/render/RenderTickCounter;Z)V"))
    private void beginRender(CallbackInfo ci) {
        PerfLog.beginRender();
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/GameRenderer;render(Lnet/minecraft/client/render/RenderTickCounter;Z)V"))
    private void selfmediaRender(GameRenderer renderer, net.minecraft.client.render.RenderTickCounter ticks,
                                 boolean tick, Operation<Void> original) {
        axelotol.util.media.SelfmediaRenderer.render(() -> original.call(renderer, ticks, tick));
    }

    @com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "isWindowFocused", at = @At("RETURN"))
    private boolean selfmediaWindowFocus(boolean focused) {
        return focused || axelotol.util.media.SelfmediaRenderer.isActiveWindow();
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;render(Lnet/minecraft/client/render/RenderTickCounter;Z)V", shift = At.Shift.AFTER))
    private void endRender(CallbackInfo ci) {
        PerfLog.endRender();
    }

    @Inject(method = "reloadResources()Ljava/util/concurrent/CompletableFuture;", at = @At("RETURN"))
    private void logReload(CallbackInfoReturnable<java.util.concurrent.CompletableFuture<Void>> cir) {
        PerfLog.reload(cir.getReturnValue());
        cir.getReturnValue().thenRunAsync(axelotol.util.render.item.ItemRender::clearCache, (MinecraftClient) (Object) this);
    }
}
