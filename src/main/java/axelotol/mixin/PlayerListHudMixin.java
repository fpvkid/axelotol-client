package axelotol.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import axelotol.modules.impl.misc.NameProtect;
import axelotol.modules.impl.render.BetterTab;
import axelotol.screens.hud.PlayerListAnimator;
import axelotol.util.ColorUtil;
import axelotol.util.repository.friend.FriendUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Mixin(PlayerListHud.class)
public abstract class PlayerListHudMixin {
    @Unique
    private List<PlayerListEntry> axelotol$entries = List.of();
    @Unique
    private int axelotol$rowIndex;
    @Unique
    private boolean axelotol$animated;
    @Unique
    private boolean axelotol$rowOpen;
    @Unique
    private float axelotol$alpha = 1f;

    @ModifyReturnValue(method = "collectPlayerEntries", at = @At("RETURN"))
    private List<PlayerListEntry> axelotol$includeFixedEntries(List<PlayerListEntry> original) {
        BetterTab tab = BetterTab.getInstance();
        MinecraftClient client = MinecraftClient.getInstance();
        if (tab == null || !tab.isState() || !tab.getFixedEntries().isValue() || client.getNetworkHandler() == null) {
            return original;
        }

        List<PlayerListEntry> result = new ArrayList<>(original);
        Set<UUID> included = new HashSet<>();
        for (PlayerListEntry entry : original) included.add(entry.getProfile().id());

        UUID selfId = client.player == null ? null : client.player.getUuid();
        if (selfId != null) {
            PlayerListEntry self = client.getNetworkHandler().getPlayerListEntry(selfId);
            if (self != null && included.add(selfId)) result.add(self);
        }

        for (PlayerListEntry entry : client.getNetworkHandler().getPlayerList()) {
            String name = entry.getProfile().name();
            UUID id = entry.getProfile().id();
            if (name != null && FriendUtils.isFriend(name) && included.add(id)) result.add(entry);
        }
        return List.copyOf(result);
    }

    @ModifyReturnValue(method = "getPlayerName", at = @At("RETURN"))
    private Text axelotol$protectPlayerName(Text original, PlayerListEntry entry) {
        if (!NameProtect.isEnabled() || original == null || entry == null || entry.getProfile() == null) return original;
        MinecraftClient client = MinecraftClient.getInstance();
        boolean self = client.player != null && client.player.getUuid().equals(entry.getProfile().id());
        String name = entry.getProfile().name();
        boolean friend = name != null && FriendUtils.isFriend(name);
        if (self || (friend && NameProtect.protectsFriends())) return Text.literal(NameProtect.getProtectedName());
        String str = original.getString();
        String rep = NameProtect.replace(str);
        return rep.equals(str) ? original : Text.literal(rep);
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/hud/PlayerListHud;collectPlayerEntries()Ljava/util/List;"))
    private List<PlayerListEntry> axelotol$prepareRows(PlayerListHud hud, Operation<List<PlayerListEntry>> original) {
        axelotol$entries = original.call(hud);
        axelotol$rowIndex = 0;
        axelotol$animated = PlayerListAnimator.isRendering();
        axelotol$alpha = axelotol$animated ? PlayerListAnimator.alpha() : 1f;
        return axelotol$entries;
    }

    @WrapOperation(method = "render", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V", ordinal = 0),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V", ordinal = 1),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V", ordinal = 3)
    })
    private void axelotol$fadePanel(DrawContext context, int x1, int y1, int x2, int y2, int color,
                                 Operation<Void> original) {
        original.call(context, x1, y1, x2, y2, axelotol$fade(color));
    }

    @WrapOperation(
            method = "render",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V", ordinal = 2)
    )
    private void axelotol$highlightRow(DrawContext context, int x1, int y1, int x2, int y2, int color,
                                     Operation<Void> original) {
        BetterTab tab = BetterTab.getInstance();
        if (tab == null || !tab.isState() || axelotol$rowIndex >= axelotol$entries.size()) {
            original.call(context, x1, y1, x2, y2, color);
            return;
        }

        PlayerListEntry entry = axelotol$entries.get(axelotol$rowIndex);
        if (axelotol$animated) {
            axelotol$alpha = PlayerListAnimator.beginRow(context, axelotol$rowIndex, axelotol$entries.size());
            axelotol$rowOpen = true;
        }
        axelotol$rowIndex++;
        MinecraftClient client = MinecraftClient.getInstance();
        String name = entry.getProfile().name();
        boolean self = client.player != null && client.player.getUuid().equals(entry.getProfile().id());
        boolean friend = name != null && FriendUtils.isFriend(name);

        int rowColor = color;
        if (self && tab.getHighlightSelf().isValue()) {
            rowColor = ColorUtil.applyAlpha(tab.getSelfColor().getColor(), 104);
        } else if (friend && tab.getHighlightFriends().isValue()) {
            rowColor = ColorUtil.applyAlpha(tab.getFriendColor().getColor(), 96);
        }
        original.call(context, x1, y1, x2, y2, axelotol$fade(rowColor));
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/hud/PlayerListHud;renderLatencyIcon(Lnet/minecraft/client/gui/DrawContext;IIILnet/minecraft/client/network/PlayerListEntry;)V"))
    private void axelotol$finishRow(PlayerListHud hud, DrawContext context, int width, int x, int y,
                                  PlayerListEntry entry, Operation<Void> original) {
        try {
            original.call(hud, context, width, x, y, entry);
        } finally {
            if (axelotol$rowOpen) {
                context.getMatrices().popMatrix();
                axelotol$rowOpen = false;
            }
            axelotol$alpha = axelotol$animated ? PlayerListAnimator.alpha() : 1f;
        }
    }

    @ModifyArg(method = {"render", "renderScoreboardObjective", "renderHearts"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;III)V"), index = 4)
    private int axelotol$fadeText(int color) {
        return axelotol$fade(color);
    }

    @ModifyArg(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/OrderedText;III)V"), index = 4)
    private int axelotol$fadeHeader(int color) {
        return axelotol$fade(color);
    }

    @ModifyArg(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/PlayerSkinDrawer;draw(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/util/Identifier;IIIZZI)V"), index = 7)
    private int axelotol$fadeSkin(int color) {
        return axelotol$fade(color);
    }

    @WrapOperation(method = {"renderLatencyIcon", "renderHearts"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V"))
    private void axelotol$fadeIcon(DrawContext context, RenderPipeline pipeline, Identifier texture,
                                 int x, int y, int width, int height, Operation<Void> original) {
        if (axelotol$alpha >= 1f) original.call(context, pipeline, texture, x, y, width, height);
        else if (axelotol$alpha > 0f) context.drawGuiTexture(pipeline, texture, x, y, width, height, axelotol$alpha);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void axelotol$finish(DrawContext context, int width, Scoreboard scoreboard,
                               ScoreboardObjective objective, CallbackInfo ci) {
        axelotol$animated = false;
        axelotol$alpha = 1f;
    }

    @Unique
    private int axelotol$fade(int color) {
        return color & 0x00FFFFFF | Math.round((color >>> 24) * axelotol$alpha) << 24;
    }
}
