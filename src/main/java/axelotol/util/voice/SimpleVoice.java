package axelotol.util.voice;

import de.maxhenkel.voicechat.api.VoicechatClientApi;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.ClientVoicechatInitializationEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.voice.client.ClientManager;
import net.minecraft.client.MinecraftClient;

import java.util.UUID;

public final class SimpleVoice implements VoicechatPlugin {
    @Override
    public String getPluginId() {
        return "axelotol_esp";
    }

    @Override
    public void registerEvents(EventRegistration events) {
        events.registerEvent(ClientVoicechatInitializationEvent.class, event -> {
            VoicechatClientApi api = event.getVoicechat();
            VoiceState.simple(id -> {
                var player = MinecraftClient.getInstance().player;
                boolean self = player != null && player.getUuid().equals(id);
                var client = ClientManager.getClient();
                return state(api, id, self, ClientManager.getPlayerStateManager().getState(id) != null,
                        client != null && client.getTalkCache().isTalking(id));
            });
        });
    }

    static VoiceState.Status state(VoicechatClientApi api, UUID id, boolean self, boolean known, boolean talking) {
        if (api.isDisconnected() || !self && (!known || api.isDisconnected(id))) return VoiceState.Status.NONE;
        if (api.isDisabled(self ? null : id) || self && api.isMuted()) return VoiceState.Status.MUTED;
        return (self ? api.isTalking() : talking) ? VoiceState.Status.SPEAKING : VoiceState.Status.CONNECTED;
    }
}
