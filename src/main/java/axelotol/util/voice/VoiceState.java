package axelotol.util.voice;

import net.fabricmc.loader.api.FabricLoader;

import java.util.UUID;
import java.util.function.Function;

public final class VoiceState {
    public enum Status { NONE, MUTED, CONNECTED, SPEAKING }

    private static volatile Function<UUID, Status> simple = id -> Status.NONE;
    private static PlasmoVoice plasmo;
    private static boolean checked;

    private VoiceState() {}

    static void simple(Function<UUID, Status> source) {
        simple = source;
    }

    public static Status get(UUID id) {
        if (!checked) {
            checked = true;
            if (FabricLoader.getInstance().isModLoaded("plasmovoice")) plasmo = PlasmoVoice.open();
        }
        Status state = simple.apply(id);
        if (plasmo == null) return state;
        Status other = plasmo.get(id);
        return other.ordinal() > state.ordinal() ? other : state;
    }
}
