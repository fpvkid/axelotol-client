package axelotol.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.TranslatableTextContent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import axelotol.cmd.CommandManager;
import axelotol.screens.clickgui.ClickGui;
import axelotol.screens.hud.HudLayer;

@Mixin(Screen.class)
public class ScreenMixin {

    @Unique
    private static final long RECONNECT_COOLDOWN_MS = 1500L;

    @Unique
    private ClickableWidget axelotol$reconnectBtn;
    @Unique
    private long axelotol$screenOpenedAt = -1L;

    @Inject(method = "render", at = @At("HEAD"))
    private void alignReconnectBtn(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (axelotol.util.media.CaptureContext.isCleanPass()) return;
        Screen screen = (Screen) (Object) this;

        if (screen instanceof DisconnectedScreen) {
            markScreenOpened();
            positionReconnectButton(screen, "gui.toMenu", "gui.back",
                    "back", "gui.tomenu", "назад", "меню", "списку", "сервер");
        } else if (screen instanceof GameMenuScreen) {
            markScreenOpened();
            positionReconnectButton(screen, "menu.disconnect", "menu.returnToMenu",
                    "disconnect", "отключиться", "выйти", "выход", "quit");
        } else {
            return;
        }

        updateReconnectButtonState();

        renderReconnectCooldown(context);
    }

    @Unique
    private void updateReconnectButtonState() {
        if (axelotol$reconnectBtn == null) return;
        boolean reconnecting = axelotol$reconnectBtn.getMessage().getString().equals("Reconnecting...");
        axelotol$reconnectBtn.active = !reconnecting && !reconnectOnCooldown();
    }

    @Unique
    private void markScreenOpened() {
        if (axelotol$screenOpenedAt < 0) {
            axelotol$screenOpenedAt = System.currentTimeMillis();
        }
    }

    @Unique
    private void positionReconnectButton(Screen screen, String key1, String key2, String... substrings) {
        ClickableWidget reconnectBtn = null;
        ClickableWidget targetBtn = null;
        for (var child : screen.children()) {
            if (!(child instanceof ClickableWidget button)) continue;
            String text = button.getMessage().getString();
            if (text.equals("Reconnect") || text.equals("Reconnecting...")) {
                reconnectBtn = button;
                continue;
            }
            if (isTargetButton(button, text, key1, key2, substrings)) {
                targetBtn = button;
            }
        }

        axelotol$reconnectBtn = reconnectBtn;

        if (reconnectBtn != null && targetBtn != null) {
            reconnectBtn.setX(targetBtn.getX());
            reconnectBtn.setY(targetBtn.getY() + targetBtn.getHeight() + 4);
            reconnectBtn.setWidth(targetBtn.getWidth());
            ((ClickableWidgetAccessor) reconnectBtn).setHeight(targetBtn.getHeight());
        }
    }

    @Unique
    private boolean isTargetButton(ClickableWidget button, String text, String key1, String key2, String... substrings) {
        if (button.getMessage().getContent() instanceof TranslatableTextContent translatable) {
            String key = translatable.getKey();
            if (key.equals(key1) || key.equals(key2)) {
                return true;
            }
        }
        String lower = text.toLowerCase();
        for (String s : substrings) {
            if (lower.contains(s)) return true;
        }
        return false;
    }

    @Unique
    private boolean reconnectOnCooldown() {
        return axelotol$screenOpenedAt >= 0
                && System.currentTimeMillis() - axelotol$screenOpenedAt < RECONNECT_COOLDOWN_MS;
    }

    @Unique
    private void renderReconnectCooldown(DrawContext context) {
        if (axelotol$reconnectBtn == null || !reconnectOnCooldown()) return;
        long remainingMs = RECONNECT_COOLDOWN_MS - (System.currentTimeMillis() - axelotol$screenOpenedAt);
        String label = String.format("%.1fs", remainingMs / 1000f);
        MinecraftClient client = MinecraftClient.getInstance();
        int centerX = axelotol$reconnectBtn.getX() + axelotol$reconnectBtn.getWidth() / 2;
        int y = axelotol$reconnectBtn.getY() + axelotol$reconnectBtn.getHeight() + 6;
        context.drawCenteredTextWithShadow(client.textRenderer, label, centerX, y, 0xFFAAAAAA);
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void renderHudBehindScreen(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if ((Object) this instanceof ClickGui) return;
        if ((Object) this instanceof ChatScreen) return;
        if ((Object) this instanceof axelotol.screens.GameOverlayScreen) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (!HudLayer.shouldRender(client)) return;
        if (HudLayer.isLoadingScreen((Screen) (Object) this)) return;
        HudLayer.renderBehindScreen(context, delta, mouseX, mouseY, delta);
    }

    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
    private void disableBackgroundBlurAndDimming(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if ((Object) this instanceof ClickGui || axelotol$ownScreen() || ClickGui.isOpen()) {
            ci.cancel();
        }
    }

    @Unique
    private boolean axelotol$ownScreen() {
        return getClass().getName().startsWith("axelotol.screens.");
    }

    @Inject(method = "handleClickEvent", at = @At("HEAD"), cancellable = true)
    private static void onHandleClickEvent(ClickEvent clickEvent, MinecraftClient client, Screen screenAfterRun, CallbackInfo ci) {
        if (clickEvent instanceof ClickEvent.RunCommand(String command)) {
            CommandManager manager = CommandManager.getInstance();
            if (manager != null && command != null && command.startsWith(manager.getPrefix())) {
                manager.execute(command.substring(manager.getPrefix().length()));
                ci.cancel();
            }
        }
    }
}
