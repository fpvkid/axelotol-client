package axelotol.modules.impl.cosmetics;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.player.PlayerEntity;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.util.render.PreviewHook;
import axelotol.util.repository.friend.FriendUtils;

public final class CosmeticView {
    private CosmeticView() {}

    static boolean visible(PlayerEntityRenderState state, ModuleStructure module, MultiSelectSetting targets) {
        if (state.spectator || state.invisible) return false;
        if (PreviewHook.staged(state)) return PreviewHook.active(module.getName());
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null) return false;
        if (!(client.world.getEntityById(state.id) instanceof PlayerEntity player)) return false;
        return visible(player, module, targets);
    }

    public static boolean visible(PlayerEntity player, ModuleStructure module, MultiSelectSetting targets) {
        if (!module.isState() || player.isSpectator() || player.isInvisible() || !player.isAlive()) return false;
        MinecraftClient client = MinecraftClient.getInstance();
        if (player == client.player) return targets.isSelected("Себя");
        return targets.isSelected(FriendUtils.isFriend(player) ? "Друзей" : "Других");
    }
}
