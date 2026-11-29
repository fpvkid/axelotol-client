package axelotol.util.voice;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

final class PlasmoVoice {
    private final Field instance;
    private final Method connection, udp, connected, player, muted, disabled, microphone, sources, playerSources, active, closed;
    private final Method localPlayer, playerId, activationManager, activations, activationActive, activationDisabled;
    private boolean failed;

    private PlasmoVoice() throws ReflectiveOperationException {
        instance = Class.forName("su.plo.voice.client.ModVoiceClient").getField("INSTANCE");
        Class<?> client = Class.forName("su.plo.voice.api.client.PlasmoVoiceClient");
        connection = client.getMethod("getServerConnection");
        udp = client.getMethod("getUdpClientManager");
        sources = client.getMethod("getSourceManager");
        connected = Class.forName("su.plo.voice.api.client.connection.UdpClientManager").getMethod("isConnected");
        player = Class.forName("su.plo.voice.api.client.connection.ServerConnection").getMethod("getPlayerById", UUID.class);
        localPlayer = player.getDeclaringClass().getMethod("getLocalPlayer");
        Class<?> info = Class.forName("su.plo.voice.proto.data.player.VoicePlayerInfo");
        muted = info.getMethod("isMuted");
        disabled = info.getMethod("isVoiceDisabled");
        microphone = info.getMethod("isMicrophoneMuted");
        playerId = info.getMethod("getPlayerId");
        playerSources = Class.forName("su.plo.voice.api.client.audio.source.ClientSourceManager").getMethod("getPlayerSources", UUID.class);
        Class<?> source = Class.forName("su.plo.voice.api.client.audio.source.ClientAudioSource");
        active = source.getMethod("isActivated");
        closed = source.getMethod("isClosed");
        activationManager = client.getMethod("getActivationManager");
        activations = Class.forName("su.plo.voice.api.audio.capture.ActivationManager").getMethod("getActivations");
        Class<?> activation = Class.forName("su.plo.voice.api.client.audio.capture.ClientActivation");
        activationActive = activation.getMethod("isActive");
        activationDisabled = activation.getMethod("isDisabled");
    }

    static PlasmoVoice open() {
        try {
            return new PlasmoVoice();
        } catch (ReflectiveOperationException | LinkageError error) {
            return null;
        }
    }

    VoiceState.Status get(UUID id) {
        if (failed) return VoiceState.Status.NONE;
        try {
            Object client = instance.get(null);
            if (client == null || !Boolean.TRUE.equals(connected.invoke(udp.invoke(client)))) return VoiceState.Status.NONE;
            Object server = ((Optional<?>) connection.invoke(client)).orElse(null);
            if (server == null) return VoiceState.Status.NONE;
            Object info = ((Optional<?>) player.invoke(server, id)).orElse(null);
            if (info == null) return VoiceState.Status.NONE;
            if (Boolean.TRUE.equals(muted.invoke(info)) || Boolean.TRUE.equals(disabled.invoke(info))
                    || Boolean.TRUE.equals(microphone.invoke(info))) return VoiceState.Status.MUTED;
            Object local = ((Optional<?>) localPlayer.invoke(server)).orElse(null);
            if (local != null && id.equals(playerId.invoke(local))) {
                for (Object activation : (Collection<?>) activations.invoke(activationManager.invoke(client))) {
                    if (Boolean.TRUE.equals(activationActive.invoke(activation))
                            && !Boolean.TRUE.equals(activationDisabled.invoke(activation))) return VoiceState.Status.SPEAKING;
                }
            }
            for (Object source : (Collection<?>) playerSources.invoke(sources.invoke(client), id)) {
                if (Boolean.TRUE.equals(active.invoke(source)) && !Boolean.TRUE.equals(closed.invoke(source))) return VoiceState.Status.SPEAKING;
            }
            return VoiceState.Status.CONNECTED;
        } catch (ReflectiveOperationException error) {
            return VoiceState.Status.NONE;
        } catch (LinkageError error) {
            failed = true;
            return VoiceState.Status.NONE;
        }
    }
}
