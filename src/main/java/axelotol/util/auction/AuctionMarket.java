package axelotol.util.auction;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class AuctionMarket {

    private static final int MAX_SAMPLES = 32;

    private static final long DEDUPE_WINDOW_MS = 5_000L;

    private final Map<String, List<Sample>> samples = new HashMap<>();
    private long ttlMillis = 15 * 60 * 1000L;

    public enum Baseline {
        MEDIAN, MINIMUM, AVERAGE
    }

    private record Sample(long unitPrice, long time) {}

    public void setTtlMillis(long ttlMillis) {
        this.ttlMillis = Math.max(30_000L, ttlMillis);
    }

    public void remember(String key, long unitPrice) {
        if (key == null || key.isEmpty() || unitPrice <= 0L) return;
        List<Sample> list = samples.computeIfAbsent(key, ignored -> new ArrayList<>());
        long now = System.currentTimeMillis();

        for (int i = list.size() - 1; i >= 0; i--) {
            Sample sample = list.get(i);
            if (now - sample.time() > DEDUPE_WINDOW_MS) break;
            if (sample.unitPrice() == unitPrice) {
                list.set(i, new Sample(unitPrice, now));
                return;
            }
        }

        list.add(new Sample(unitPrice, now));
        while (list.size() > MAX_SAMPLES) list.remove(0);
    }

    public long baseline(String key, Baseline mode, int minSamples) {
        List<Sample> list = samples.get(key);
        if (list == null || list.isEmpty()) return -1L;

        long now = System.currentTimeMillis();
        List<Long> prices = new ArrayList<>(list.size());
        for (Sample sample : list) {
            if (now - sample.time() <= ttlMillis) prices.add(sample.unitPrice());
        }
        if (prices.size() < Math.max(1, minSamples)) return -1L;

        Collections.sort(prices);
        long min = prices.getFirst();
        long max = prices.getLast();
        if (min == max) return -1L;

        long avg = average(prices);
        List<Long> upper = new ArrayList<>();
        for (long p : prices) {
            if (p >= avg) upper.add(p);
        }
        if (upper.isEmpty()) upper.add(max);

        return switch (mode) {
            case MINIMUM -> upper.getFirst();
            case AVERAGE -> average(upper);
            case MEDIAN -> median(upper);
        };
    }

    public record Stats(long min, long median, long avg, long max, long[] prices) {
        public int count() {
            return prices.length;
        }
    }

    public Stats stats(String key) {
        List<Sample> list = samples.get(key);
        if (list == null || list.isEmpty()) return null;
        long now = System.currentTimeMillis();
        long[] prices = list.stream().filter(s -> now - s.time() <= ttlMillis).mapToLong(Sample::unitPrice).sorted().toArray();
        if (prices.length == 0) return null;
        List<Long> boxed = new ArrayList<>(prices.length);
        for (long p : prices) boxed.add(p);
        return new Stats(prices[0], median(boxed), average(boxed), prices[prices.length - 1], prices);
    }

    public int sampleCount(String key) {
        List<Sample> list = samples.get(key);
        if (list == null) return 0;
        long now = System.currentTimeMillis();
        int count = 0;
        for (Sample sample : list) {
            if (now - sample.time() <= ttlMillis) count++;
        }
        return count;
    }

    public void purgeExpired() {
        long now = System.currentTimeMillis();
        samples.entrySet().removeIf(entry -> {
            entry.getValue().removeIf(sample -> now - sample.time() > ttlMillis);
            return entry.getValue().isEmpty();
        });
    }

    public void reset() {
        samples.clear();
    }

    public int trackedItems() {
        return samples.size();
    }

    private static long median(List<Long> prices) {
        List<Long> sorted = new ArrayList<>(prices);
        Collections.sort(sorted);
        int size = sorted.size();
        if ((size & 1) == 1) return sorted.get(size / 2);
        return Math.round((sorted.get(size / 2 - 1) + sorted.get(size / 2)) / 2.0);
    }

    private static long average(List<Long> prices) {
        long sum = 0L;
        for (long price : prices) sum += price;
        return Math.max(1L, Math.round(sum / (double) prices.size()));
    }

    public static String fingerprint(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";

        StringBuilder builder = new StringBuilder(64);
        builder.append(Registries.ITEM.getId(stack.getItem()));
        builder.append('|').append(cleanName(stack.getName().getString()));

        var enchantments = stack.get(DataComponentTypes.ENCHANTMENTS);
        if (enchantments != null && !enchantments.isEmpty()) {
            List<String> parts = new ArrayList<>();
            for (RegistryEntry<Enchantment> entry : enchantments.getEnchantments()) {
                parts.add(entry.getIdAsString() + ':' + enchantments.getLevel(entry));
            }
            Collections.sort(parts);
            builder.append('|').append(String.join(",", parts));
        }

        PotionContentsComponent potion = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (potion != null) {
            List<String> parts = new ArrayList<>();
            for (StatusEffectInstance effect : potion.getEffects()) {
                parts.add(effect.getEffectType().getIdAsString() + ':' + effect.getAmplifier());
            }
            Collections.sort(parts);
            builder.append('|').append(String.join(",", parts));
        }

        var lore = stack.get(DataComponentTypes.LORE);
        if (lore != null && !lore.lines().isEmpty()) {
            StringBuilder descriptive = new StringBuilder();
            for (Text line : lore.lines()) {
                String raw = line.getString();
                if (AuctionPriceParser.isVolatileLine(raw)) continue;
                String normalized = normalizeLore(raw);
                if (!normalized.isEmpty()) descriptive.append(normalized).append(';');
            }
            if (descriptive.length() > 0) {
                builder.append('|').append(Integer.toHexString(descriptive.toString().hashCode()));
            }
        }

        return builder.toString();
    }

    public static String displayName(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        return stack.getName().getString().trim();
    }

    private static String cleanName(String name) {
        if (name == null) return "";
        return name.toLowerCase(Locale.ROOT)
                .replace('ё', 'е')
                .replaceAll("[§&][0-9a-zk-or]", "")
                .replaceAll("[$₽⛃⛁✦₴]\\s*\\d[\\d\\s.,]*(?:ккк|kkk|кк|kk|к|k|м|m|б|b)?", "")
                .replaceAll("\\d[\\d\\s.,]*(?:ккк|kkk|кк|kk|к|k|м|m|б|b)?\\s*[$₽⛃⛁✦₴]", "")
                .replaceAll("[^a-zа-я0-9\\[\\]()x★⚒+\\s]", "")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static String normalizeLore(String line) {
        return line.toLowerCase(Locale.ROOT)
                .replace('ё', 'е')
                .replaceAll("[§&][0-9a-zk-or]", "")
                .replaceAll("\\s+", " ")
                .trim();
    }
}
