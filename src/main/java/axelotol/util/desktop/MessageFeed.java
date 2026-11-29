package axelotol.util.desktop;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class MessageFeed {
    public record Notice(String key, AppMessage message, int count) {}
    private record Seen(int hash, long at) {}
    private record Group(AppMessage message, int count, long at) {}
    private final Map<String, Seen> seen = new LinkedHashMap<>();
    private final Map<String, Group> groups = new LinkedHashMap<>();
    private final Map<String, Long> recent = new LinkedHashMap<>();
    private boolean ready;

    public List<Notice> accept(List<WindowsToasts.Toast> toasts, long now, boolean discord, boolean telegram) {
        var pending = new LinkedHashMap<String, Notice>();
        seen.values().removeIf(value -> now - value.at > 120000L);
        recent.values().removeIf(at -> now - at > 5000L);
        groups.values().removeIf(value -> now - value.at > 7000L);
        for (var toast : toasts) {
            String id = toast.appId() + ":" + toast.order();
            int hash = Arrays.hashCode(toast.payload());
            Seen old = seen.put(id, new Seen(hash, now));
            if (!ready || old != null && old.hash == hash || now - toast.arrived() > 15000L || toast.arrived() > now + 5000L) continue;
            AppMessage message = AppMessage.parse(toast.appId(), toast.payload());
            if (message == null || message.app() == AppMessage.App.DISCORD && !discord
                    || message.app() == AppMessage.App.TELEGRAM && !telegram) continue;
            String group = message.app() + ":" + toast.group() + ":" + (message.chat().isBlank() ? message.sender() : message.chat());
            String fingerprint = group + ":" + message.sender() + ":" + message.body();
            Long last = recent.put(fingerprint, now);
            if (last != null && now - last < 1500L) continue;
            Group prev = groups.get(group);
            int count = prev == null ? 1 : prev.count + (Objects.equals(prev.message, message) ? 0 : 1);
            count = Math.min(99, count);
            groups.put(group, new Group(message, count, now));
            pending.put(group, new Notice(group, message, count));
        }
        ready = true;
        trim(seen, 256);
        trim(recent, 128);
        trim(groups, 32);
        var result = new ArrayList<>(pending.values());
        return result.size() > 3 ? List.copyOf(result.subList(result.size() - 3, result.size())) : result;
    }

    public void reset() {
        seen.clear();
        groups.clear();
        recent.clear();
        ready = false;
    }

    private static void trim(Map<?, ?> map, int limit) {
        while (map.size() > limit) map.remove(map.keySet().iterator().next());
    }
}
