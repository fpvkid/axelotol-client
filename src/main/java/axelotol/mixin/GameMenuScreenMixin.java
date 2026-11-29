package axelotol.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import axelotol.util.panic.SelfDestructGuard;

@Mixin(GameMenuScreen.class)
public abstract class GameMenuScreenMixin extends Screen {
    protected GameMenuScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "init", at = @At("RETURN"))
    private void onInit(CallbackInfo ci) {
        if (SelfDestructGuard.isActive() || axelotol.util.media.CaptureContext.isCleanPass()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.isInSingleplayer()) return;

        ServerInfo server = client.getCurrentServerEntry();
        if (server == null) {
            server = axelotol.util.network.ReconnectManager.lastServer;
        }
        if (server == null) return;

        final ServerInfo targetServer = server;

        for (var child : this.children()) {
            if (child instanceof ClickableWidget button) {
                boolean isDisconnectBtn = false;
                if (button.getMessage().getContent() instanceof net.minecraft.text.TranslatableTextContent translatable) {
                    String key = translatable.getKey();
                    if (key.equals("menu.disconnect") || key.equals("menu.returnToMenu")) {
                        isDisconnectBtn = true;
                    }
                }
                String text = button.getMessage().getString().toLowerCase();
                if (text.contains("disconnect") || text.contains("отключиться") || text.contains("выйти") || text.contains("menu.disconnect")) {
                    isDisconnectBtn = true;
                }

                if (isDisconnectBtn) {
                    int x = button.getX();
                    int y = button.getY() + button.getHeight() + 4;
                    int w = button.getWidth();
                    int h = button.getHeight();

                    ButtonWidget reconnectBtn = ButtonWidget.builder(Text.literal("Reconnect"), btn -> {
                        btn.setMessage(Text.literal("Reconnecting..."));
                        btn.active = false;
                        client.disconnect(new TitleScreen(), false);
                        java.util.concurrent.CompletableFuture.delayedExecutor(1000, java.util.concurrent.TimeUnit.MILLISECONDS).execute(() -> {
                            client.execute(() -> {
                                ConnectScreen.connect(
                                    new MultiplayerScreen(new TitleScreen()),
                                    client,
                                    ServerAddress.parse(targetServer.address),
                                    targetServer,
                                    false,
                                    null
                                );
                            });
                        });
                    }).dimensions(x, y, w, h).build();

                    this.addDrawableChild(axelotol.util.media.CaptureWidgets.mark(reconnectBtn));
                    break;
                }
            }
        }
    }
}
