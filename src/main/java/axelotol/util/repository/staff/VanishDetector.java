package axelotol.util.repository.staff;

import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRemoveS2CPacket;
import net.minecraft.network.packet.s2c.play.TeamS2CPacket;
import axelotol.events.api.EventHandler;
import axelotol.events.api.EventManager;
import axelotol.events.impl.GameLeftEvent;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.WorldChangeEvent;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public class VanishDetector {

    private static final VanishDetector INSTANCE = new VanishDetector();

    public static VanishDetector getInstance() {
        return INSTANCE;
    }

    private static final Pattern COLOR_PATTERN = Pattern.compile("§[0-9a-fk-orA-FK-OR]");

    private final Set<String> playerInfoUpdate = ConcurrentHashMap.newKeySet();
    private final Set<UUID> playerInfoRemove = ConcurrentHashMap.newKeySet();
    private final Map<String, Set<String>> teams = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> teamsNpc = new ConcurrentHashMap<>();
    private final Map<String, Long> lastSeenInPacket = new ConcurrentHashMap<>();

    public VanishDetector() {
        try {
            EventManager.register(this);
        } catch (Throwable ignored) {}
    }

    public static String stripColor(String text) {
        if (text == null) return "";
        return COLOR_PATTERN.matcher(text).replaceAll("");
    }

    public static String normalizeFont(String text) {
        if (text == null || text.isEmpty()) return "";
        String clean = stripColor(text);
        StringBuilder sb = new StringBuilder(clean.length());
        for (int i = 0; i < clean.length(); i++) {
            char c = clean.charAt(i);
            sb.append(normalizeChar(c));
        }
        return sb.toString().toLowerCase(Locale.ROOT);
    }

    private static char normalizeChar(char c) {
        switch (c) {
            case 'ᴀ': case 'A': return 'a';
            case 'ʙ': case 'B': return 'b';
            case 'ᴄ': case 'C': return 'c';
            case 'ᴅ': case 'D': return 'd';
            case 'ᴇ': case 'E': case 'є': case 'Є': return 'e';
            case 'ꜰ': case 'F': return 'f';
            case 'ɢ': case 'G': return 'g';
            case 'ʜ': case 'H': return 'h';
            case 'ɪ': case 'I': case 'ⲛ': return 'i';
            case 'ᴊ': case 'J': return 'j';
            case 'ᴋ': case 'K': return 'k';
            case 'ʟ': case 'L': return 'l';
            case 'ᴍ': case 'M': return 'm';
            case 'ɴ': case 'N': return 'n';
            case 'ᴏ': case 'O': return 'o';
            case 'ᴘ': case 'P': return 'p';
            case 'ʀ': case 'R': return 'r';
            case 'ѕ': case 'S': return 's';
            case 'ᴛ': case 'T': return 't';
            case 'ᴜ': case 'U': return 'u';
            case 'ᴠ': case 'V': return 'v';
            case 'ᴡ': case 'W': return 'w';
            case 'x': case 'X': return 'x';
            case 'ʏ': case 'Y': return 'y';
            case 'ᴢ': case 'Z': return 'z';
            case 'А': case 'а': return 'а';
            case 'Б': case 'б': return 'б';
            case 'В': case 'в': return 'в';
            case 'Г': case 'г': return 'г';
            case 'Д': case 'д': case 'ⲇ': return 'д';
            case 'Е': case 'е': case 'Ё': case 'ё': return 'е';
            case 'Ж': case 'ж': return 'ж';
            case 'З': case 'з': return 'з';
            case 'И': case 'и': case 'Й': case 'й': return 'и';
            case 'К': case 'к': return 'к';
            case 'Л': case 'л': return 'л';
            case 'М': case 'м': return 'м';
            case 'Н': case 'н': return 'н';
            case 'О': case 'о': return 'о';
            case 'П': case 'п': return 'п';
            case 'Р': case 'р': return 'р';
            case 'С': case 'с': return 'с';
            case 'Т': case 'т': return 'т';
            case 'У': case 'у': return 'у';
            case 'Ф': case 'ф': return 'ф';
            case 'Х': case 'х': return 'х';
            case 'Ц': case 'ц': return 'ц';
            case 'Ч': case 'ч': return 'ч';
            case 'Ш': case 'ш': return 'ш';
            case 'Щ': case 'щ': return 'щ';
            default: return Character.toLowerCase(c);
        }
    }

    public static String formatName(String name) {
        if (name == null) return "";
        return stripColor(name).trim();
    }

    private final Map<UUID, String> uuidToNameMap = new ConcurrentHashMap<>();
    private final Map<String, Long> vanishedStaff = new ConcurrentHashMap<>();

    public void onPacket(PacketEvent event) {
        if (event == null || event.getType() != PacketEvent.Type.RECEIVE || event.getPacket() == null) return;

        var packet = event.getPacket();

        if (packet instanceof PlayerListS2CPacket playerListPacket) {
            try {
                for (PlayerListS2CPacket.Entry entry : playerListPacket.getEntries()) {
                    var profile = entry.profile();
                    if (profile != null && profile.name() != null) {
                        String clean = formatName(profile.name());
                        if (!clean.isEmpty()) {
                            playerInfoUpdate.add(clean);
                            if (profile.id() != null) {
                                uuidToNameMap.put(profile.id(), clean);
                            }
                            lastSeenInPacket.put(clean.toLowerCase(Locale.ROOT), System.currentTimeMillis());
                        }
                    }
                }
            } catch (Throwable ignored) {}
        } else if (packet instanceof PlayerRemoveS2CPacket playerRemovePacket) {
            try {
                if (playerRemovePacket.profileIds() != null) {
                    long now = System.currentTimeMillis();
                    for (UUID id : playerRemovePacket.profileIds()) {
                        playerInfoRemove.add(id);
                        String name = uuidToNameMap.get(id);
                        if (name != null && !name.isEmpty()) {
                            String lower = name.toLowerCase(Locale.ROOT);
                            vanishedStaff.put(lower, now);
                        }
                    }
                }
            } catch (Throwable ignored) {}
        } else if (packet instanceof TeamS2CPacket teamPacket) {
            handleTeamPacket(teamPacket);
        }
    }

    private void handleTeamPacket(TeamS2CPacket packet) {
        try {
            String teamName = packet.getTeamName();
            if (teamName == null) return;
            String cleanTeamName = formatName(teamName);
            if (cleanTeamName.startsWith("o_st_") || cleanTeamName.startsWith("o_st") || cleanTeamName.toLowerCase(Locale.ROOT).contains("fake")) return;
            Collection<String> playerNames = packet.getPlayerNames();
            if (playerNames == null || playerNames.isEmpty()) return;

            Map<String, Set<String>> targetMap = cleanTeamName.startsWith("CIT-") ? teamsNpc : teams;
            Set<String> memberSet = targetMap.computeIfAbsent(cleanTeamName, k -> ConcurrentHashMap.newKeySet());

            long now = System.currentTimeMillis();
            for (String pName : playerNames) {
                String clean = formatName(pName);
                if (!clean.isEmpty()) {
                    memberSet.add(clean);
                    lastSeenInPacket.put(clean.toLowerCase(Locale.ROOT), now);
                }
            }
        } catch (Throwable ignored) {}
    }

    @EventHandler
    public void onGameLeft(GameLeftEvent event) {
        clear();
    }

    @EventHandler
    public void onWorldChange(WorldChangeEvent event) {
        clear();
    }

    public void clear() {
        playerInfoUpdate.clear();
        playerInfoRemove.clear();
        teams.clear();
        teamsNpc.clear();
        lastSeenInPacket.clear();
    }

    public Set<String> getTrackedTeamPlayers() {
        Set<String> result = new HashSet<>();
        for (Set<String> playerSet : teams.values()) {
            result.addAll(playerSet);
        }
        return result;
    }

    public Map<String, Set<String>> getTeams() {
        return teams;
    }

    public Map<String, Set<String>> getTeamsNpc() {
        return teamsNpc;
    }

    public Set<String> getPlayerInfoUpdate() {
        return playerInfoUpdate;
    }

    public Set<UUID> getPlayerInfoRemove() {
        return playerInfoRemove;
    }

    public Map<String, Long> getLastSeenInPacket() {
        return lastSeenInPacket;
    }

    public Map<String, Long> getVanishedStaff() {
        return vanishedStaff;
    }

    public Map<UUID, String> getUuidToNameMap() {
        return uuidToNameMap;
    }
}
