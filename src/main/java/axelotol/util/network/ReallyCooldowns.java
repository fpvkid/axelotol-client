package axelotol.util.network;

import java.util.EnumMap;
import java.util.Locale;
import java.util.regex.Pattern;

public final class ReallyCooldowns {
    public enum Kind {
        FIREWORK("firework_rocket", 12, true), PEARL("ender_pearl", 12, true),
        WIND("wind_charge", 6, false), APPLE("enchanted_golden_apple", 50, false),
        TRIDENT("trident", 16, true), CHORUS("chorus_fruit", 0, false);

        public final String id;
        final int seconds;
        final boolean combat;

        Kind(String id, int seconds, boolean combat) {
            this.id = id;
            this.seconds = seconds;
            this.combat = combat;
        }
    }

    private static final Pattern DELAY = Pattern.compile("(?<![\\d.,])(\\d{1,4}(?:[.,]\\d{1,2})?)\\s*(сек(?:унд[ауы]?)?|с\\.?|seconds?|secs?|s)(?![\\p{L}])");
    private static final Pattern CUE = Pattern.compile("подожд|ожида|через|остал|перезаряд|задерж|кулдаун|cooldown|wait|(?<![\\p{L}])кд(?![\\p{L}])");
    private final EnumMap<Kind, Long> ends = new EnumMap<>(Kind.class);
    private boolean enabled;
    private Kind last;
    private long lastAt;

    public void reset(String address) {
        ends.clear();
        last = null;
        enabled = supports(address);
    }

    public static boolean supports(String address) {
        return address != null && address.toLowerCase(Locale.ROOT).contains("reallyworld");
    }

    public boolean enabled() {
        return enabled;
    }

    public static Kind kind(String id) {
        for (Kind kind : Kind.values()) if (kind.id.equals(id)) return kind;
        return null;
    }

    public void attempt(Kind kind, long now) {
        if (!enabled || kind == null) return;
        last = kind;
        lastAt = now;
    }

    public void used(Kind kind, long now, boolean combat) {
        attempt(kind, now);
        if (!enabled || kind == null || kind.seconds == 0 || kind.combat && !combat || remaining(kind, now) > 0) return;
        ends.put(kind, now + kind.seconds * 1000L);
    }

    public Kind message(String text, long now) {
        if (!enabled || text == null) return null;
        String line = text.toLowerCase(Locale.ROOT).replace('ё', 'е').replace('\u00a0', ' ').replaceAll("§[0-9a-fk-orx]", "");
        if (!CUE.matcher(line).find()) return null;
        var delay = DELAY.matcher(line);
        if (!delay.find()) return null;
        Kind kind = named(line);
        if (kind == null && last != null && now - lastAt >= 0 && now - lastAt <= 2500L) kind = last;
        if (kind == null) return null;
        long ms = Math.round(Double.parseDouble(delay.group(1).replace(',', '.')) * 1000d);
        if (ms > 3600000L) return null;
        ends.put(kind, now + ms);
        return kind;
    }

    private static Kind named(String line) {
        if (line.contains("фейервер") || line.contains("феервер") || line.contains("firework")) return Kind.FIREWORK;
        if (line.contains("жемчуг") || line.contains("перл") || line.contains("перка") || line.contains("pearl")) return Kind.PEARL;
        if (line.contains("заряд") && line.contains("ветр") || line.contains("wind charge")) return Kind.WIND;
        if (line.contains("гэпл") || line.contains("гепл") || line.contains("зачарован") && line.contains("яблок")
                || line.contains("enchanted golden apple")) return Kind.APPLE;
        if (line.contains("трезуб") || line.contains("trident")) return Kind.TRIDENT;
        if (line.contains("хорус") || line.contains("chorus")) return Kind.CHORUS;
        return null;
    }

    public long remaining(Kind kind, long now) {
        if (!enabled || kind == null) return 0;
        return Math.max(0L, ends.getOrDefault(kind, 0L) - now);
    }

    public void vanilla(Kind kind) {
        if (kind != null) ends.remove(kind);
    }
}
