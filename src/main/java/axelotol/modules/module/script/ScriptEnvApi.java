package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import axelotol.util.tps.TPSCalculate;

import java.util.ArrayList;
import java.util.List;

public final class ScriptEnvApi {
    private static final MinecraftClient MC = MinecraftClient.getInstance();

    public long time() {
        return MC.world == null ? 0 : MC.world.getTimeOfDay() % 24000L;
    }

    public long ticks() {
        return MC.world == null ? 0 : MC.world.getTime();
    }

    public long day() {
        return MC.world == null ? 0 : MC.world.getTimeOfDay() / 24000L;
    }

    public double hour() {
        return ((time() / 1000.0) + 6.0) % 24.0;
    }

    public boolean night() {
        long value = time();
        return value > 13000L && value < 23000L;
    }

    public boolean raining() {
        return MC.world != null && MC.world.isRaining();
    }

    public boolean thundering() {
        return MC.world != null && MC.world.isThundering();
    }

    public int moon() {
        return MC.world == null ? 0 : (int) (MC.world.getTimeOfDay() / 24000L % 8L + 8L) % 8;
    }

    public String difficulty() {
        return MC.world == null ? "" : MC.world.getDifficulty().getName();
    }

    public String dimension() {
        return MC.world == null ? "" : MC.world.getRegistryKey().getValue().getPath();
    }

    public boolean nether() {
        return MC.world != null && MC.world.getRegistryKey() == net.minecraft.world.World.NETHER;
    }

    public boolean end() {
        return MC.world != null && MC.world.getRegistryKey() == net.minecraft.world.World.END;
    }

    public boolean singleplayer() {
        return MC.isInSingleplayer();
    }

    public String server() {
        var entry = MC.getCurrentServerEntry();
        return entry == null || entry.address == null ? "singleplayer" : entry.address;
    }

    public double tps() {
        return TPSCalculate.getInstance().getTpsRounded();
    }

    public double tickMs() {
        return TPSCalculate.getInstance().getServerTickMs();
    }

    public double tickRatio() {
        return TPSCalculate.getInstance().getTickRatio();
    }

    public boolean lagging() {
        return TPSCalculate.getInstance().isLagSpike();
    }

    public boolean tpsFresh() {
        return TPSCalculate.getInstance().isDataFresh();
    }

    public int ping() {
        return ping(MC.getSession() == null ? "" : MC.getSession().getUsername());
    }

    public int ping(String playerName) {
        PlayerListEntry entry = entry(playerName);
        return entry == null ? -1 : entry.getLatency();
    }

    public int online() {
        return MC.getNetworkHandler() == null ? 0 : MC.getNetworkHandler().getPlayerList().size();
    }

    public List<String> names() {
        List<String> names = new ArrayList<>();
        if (MC.getNetworkHandler() == null) return names;
        for (PlayerListEntry entry : MC.getNetworkHandler().getPlayerList()) {
            names.add(entry.getProfile().name());
        }
        return names;
    }

    public int bottom() {
        return MC.world == null ? 0 : MC.world.getBottomY();
    }

    public int topY() {
        return MC.world == null ? 0 : MC.world.getTopYInclusive();
    }

    private static PlayerListEntry entry(String playerName) {
        if (MC.getNetworkHandler() == null || playerName == null || playerName.isBlank()) return null;
        for (PlayerListEntry entry : MC.getNetworkHandler().getPlayerList()) {
            if (entry.getProfile().name().equalsIgnoreCase(playerName)) return entry;
        }
        return null;
    }
}
