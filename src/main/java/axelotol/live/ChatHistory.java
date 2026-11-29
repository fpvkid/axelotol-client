package axelotol.live;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ChatHistory {
    private final List<ChatLine> lines = new ArrayList<>();
    private final List<ChatLine> view = Collections.unmodifiableList(lines);
    private long revision;

    public List<ChatLine> lines() { return view; }
    public long revision() { return revision; }

    public void clear() {
        lines.clear();
        revision++;
    }

    public void add(ChatLine line) {
        if (line == null) return;
        if (line.id > 0) {
            for (int i = 0; i < lines.size(); i++) if (lines.get(i).id == line.id) {
                if (!lines.get(i).equals(line)) { lines.set(i, line); revision++; }
                return;
            }
        }
        lines.add(line);
        trim();
        revision++;
    }

    public void merge(List<ChatLine> fresh, boolean overwrite) {
        Set<Integer> matched = new HashSet<>();
        for (ChatLine line : fresh) {
            int index = -1;
            long distance = Long.MAX_VALUE;
            for (int i = 0; i < lines.size(); i++) {
                if (matched.contains(i)) continue;
                ChatLine old = lines.get(i);
                if (line.id > 0 && old.id > 0) {
                    if (line.id == old.id) { index = i; break; }
                    continue;
                }
                long gap = Math.abs(old.time - line.time);
                if (old.userId == line.userId && old.text.equals(line.text) && old.system == line.system && gap <= 5000 && gap < distance) {
                    distance = gap;
                    index = i;
                }
            }
            if (index < 0) { lines.add(line); matched.add(lines.size() - 1); revision++; }
            else {
                matched.add(index);
                if ((overwrite || lines.get(index).id == 0 && line.id > 0) && !lines.get(index).equals(line)) {
                    lines.set(index, line);
                    revision++;
                }
            }
        }
        trim();
    }

    private void trim() {
        lines.sort(Comparator.comparingLong((ChatLine line) -> line.time).thenComparingLong(line -> line.id));
        if (lines.size() > 500) lines.subList(0, lines.size() - 500).clear();
    }

    public static ChatLine row(JsonObject obj) {
        return new ChatLine(LiveApi.longNum(obj, "id"), LiveApi.num(obj, "user_id"), LiveApi.str(obj, "username"),
                LiveApi.str(obj, "role"), LiveApi.str(obj, "body"), LiveApi.flag(obj, "system"), time(obj),
                LiveApi.str(obj, "gradient"), LiveApi.str(obj, "avatar"));
    }

    public static List<ChatLine> parse(JsonArray array) {
        List<ChatLine> result = new ArrayList<>();
        for (JsonElement value : array) if (value.isJsonObject()) result.add(row(value.getAsJsonObject()));
        return result;
    }

    public static JsonArray json(List<ChatLine> lines) {
        JsonArray array = new JsonArray();
        for (ChatLine line : lines) {
            JsonObject row = new JsonObject();
            row.addProperty("id", line.id);
            row.addProperty("user_id", line.userId);
            row.addProperty("username", line.name);
            row.addProperty("role", line.role);
            row.addProperty("body", line.text);
            row.addProperty("system", line.system);
            row.addProperty("created_at", line.time);
            row.addProperty("gradient", line.gradient);
            row.addProperty("avatar", line.avatar);
            array.add(row);
        }
        return array;
    }

    public static long time(JsonObject obj) {
        long value = LiveApi.longNum(obj, "created_at");
        if (value <= 0) value = LiveApi.longNum(obj, "time");
        return value <= 0 ? System.currentTimeMillis() : value < 10000000000L ? value * 1000L : value;
    }

    public static boolean belongs(int me, int room, int sender, int target) {
        return me > 0 && room > 0 && (sender == room && target == me || sender == me && target == room);
    }
}
