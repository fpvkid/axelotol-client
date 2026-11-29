package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.BossBarHud;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.Text;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ScriptScoreboardApi {
    private static final Pattern COLOR_CODES = Pattern.compile("§[0-9a-fk-orA-FK-OR]");
    private static final Pattern NUMBER_RE = Pattern.compile("-?\\d+(?:[.,\\s]\\d+)*");
    private static Field bossBarMapField;
    private static boolean bossBarMapResolved;

    private static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    public String title() {
        ScoreboardObjective obj = sidebar();
        return obj == null ? "" : strip(obj.getDisplayName().getString());
    }

    public List<String> rawLines() {
        List<String> out = new ArrayList<>();
        MinecraftClient mc = mc();
        ScoreboardObjective obj = sidebar();
        if (mc == null || mc.world == null || obj == null) return out;
        Scoreboard sb = mc.world.getScoreboard();
        List<ScoreboardEntry> entries = new ArrayList<>(sb.getScoreboardEntries(obj));
        entries.sort(Comparator.comparingInt(ScoreboardEntry::value).reversed());
        for (ScoreboardEntry e : entries) {
            if (e.hidden()) continue;
            String owner = e.owner();
            Team team = sb.getScoreHolderTeam(owner);
            Text name = e.name();
            String text = team != null ? Team.decorateName(team, name).getString() : name.getString();
            out.add(text);
        }
        return out;
    }

    public List<String> lines() {
        List<String> raw = rawLines();
        List<String> clean = new ArrayList<>(raw.size());
        for (String line : raw) clean.add(strip(line).trim());
        return clean;
    }

    public String findLine(String contains) {
        if (contains == null || contains.isEmpty()) return "";
        String needle = contains.toLowerCase(Locale.ROOT);
        for (String line : lines()) {
            if (line.toLowerCase(Locale.ROOT).contains(needle)) return line;
        }
        return "";
    }

    public double numberAfter(String prefix) {
        String line = findLine(prefix);
        if (line.isEmpty()) return Double.NaN;
        int idx = line.toLowerCase(Locale.ROOT).indexOf(prefix.toLowerCase(Locale.ROOT));
        String tail = idx >= 0 ? line.substring(idx + prefix.length()) : line;
        Matcher m = NUMBER_RE.matcher(tail);
        if (!m.find()) return Double.NaN;
        String num = m.group().replace(" ", "").replace(",", "");
        try {
            return Double.parseDouble(num);
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    public String teamOf(String playerName) {
        Team t = team(playerName);
        return t == null ? "" : t.getName();
    }

    public String prefixOf(String playerName) {
        Team t = team(playerName);
        return t == null ? "" : strip(t.getPrefix().getString());
    }

    public String suffixOf(String playerName) {
        Team t = team(playerName);
        return t == null ? "" : strip(t.getSuffix().getString());
    }

    public List<Map<String, Object>> bossBars() {
        List<Map<String, Object>> out = new ArrayList<>();
        MinecraftClient mc = mc();
        if (mc == null || mc.inGameHud == null) return out;
        BossBarHud hud = mc.inGameHud.getBossBarHud();
        Map<?, ?> map = readBossBars(hud);
        if (map == null) return out;
        for (Object val : map.values()) {
            if (val instanceof BossBar bar) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("name", strip(bar.getName().getString()));
                m.put("rawName", bar.getName().getString());
                m.put("percent", bar.getPercent());
                m.put("color", bar.getColor().getName());
                out.add(m);
            }
        }
        return out;
    }

    public String tabHeader() {
        return readTabText(true);
    }

    public String tabFooter() {
        return readTabText(false);
    }

    private static ScoreboardObjective sidebar() {
        MinecraftClient mc = mc();
        if (mc == null || mc.world == null) return null;
        return mc.world.getScoreboard().getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
    }

    private static Team team(String playerName) {
        MinecraftClient mc = mc();
        if (mc == null || mc.world == null || playerName == null) return null;
        return mc.world.getScoreboard().getScoreHolderTeam(playerName);
    }

    private static Map<?, ?> readBossBars(BossBarHud hud) {
        if (hud == null) return null;
        if (!bossBarMapResolved) {
            bossBarMapResolved = true;
            for (Field f : BossBarHud.class.getDeclaredFields()) {
                if (Map.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    bossBarMapField = f;
                    break;
                }
            }
        }
        if (bossBarMapField == null) return null;
        try {
            Object val = bossBarMapField.get(hud);
            return val instanceof Map<?, ?> m ? m : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String readTabText(boolean header) {
        MinecraftClient mc = mc();
        if (mc == null || mc.inGameHud == null) return "";
        PlayerListHud hud = mc.inGameHud.getPlayerListHud();
        if (hud == null) return "";
        List<Text> found = new ArrayList<>();
        for (Field f : PlayerListHud.class.getDeclaredFields()) {
            if (f.getType() == Text.class) {
                try {
                    f.setAccessible(true);
                    found.add((Text) f.get(hud));
                } catch (Throwable ignored) {
                }
            }
        }
        int idx = header ? 0 : 1;
        if (found.size() > idx && found.get(idx) != null) {
            return strip(found.get(idx).getString());
        }
        return "";
    }

    private static String strip(String text) {
        return text == null ? "" : COLOR_CODES.matcher(text).replaceAll("");
    }
}
