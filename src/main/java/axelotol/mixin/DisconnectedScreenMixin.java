package axelotol.mixin;

import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import axelotol.util.network.ReconnectManager;
import axelotol.util.panic.SelfDestructGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DisconnectedScreen.class)
public abstract class DisconnectedScreenMixin extends Screen {
    protected DisconnectedScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "init", at = @At("RETURN"))
    private void onInit(CallbackInfo ci) {
        if (SelfDestructGuard.isActive() || this.client == null) return;
        ServerInfo targetServer = ReconnectManager.lastServer;
        if (targetServer == null || targetServer.address == null || targetServer.address.isBlank()) return;
        ClickableWidget anchor = null;
        int maxBottom = 0;
        for (var child : this.children()) {
            if (!(child instanceof ClickableWidget widget)) continue;
            maxBottom = Math.max(maxBottom, widget.getY() + widget.getHeight());
            if (anchor == null && isMenuButton(widget)) {
                anchor = widget;
            }
        }
        if (anchor == null) return;
        int x = anchor.getX();
        int y = Math.max(anchor.getY() + anchor.getHeight(), maxBottom) + 4;
        int w = anchor.getWidth();
        int h = anchor.getHeight();
        this.addDrawableChild(axelotol.util.media.CaptureWidgets.mark(ButtonWidget.builder(Text.literal("Reconnect"), btn -> {
            btn.active = false;
            ConnectScreen.connect(
                    new MultiplayerScreen(new TitleScreen()),
                    this.client,
                    ServerAddress.parse(targetServer.address),
                    targetServer,
                    false,
                    null
            );
        }).dimensions(x, y, w, h).build()));
    }

    private boolean isMenuButton(ClickableWidget button) {
        if (button.getMessage().getContent() instanceof TranslatableTextContent translatable) {
            String key = translatable.getKey();
            if ("gui.toMenu".equals(key) || "gui.back".equals(key)) return true;
        }
        String text = button.getMessage().getString().toLowerCase();
        return text.contains("back") || text.contains("gui.tomenu")
                || text.contains("назад") || text.contains("меню")
                || text.contains("списку") || text.contains("сервер");
    }
}
