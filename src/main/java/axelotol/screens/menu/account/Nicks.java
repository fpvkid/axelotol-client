package axelotol.screens.menu.account;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

final class Nicks {
    private final String[] words;
    private final int[] kinds, groups, tags, used;
    private final int[][] choices;
    private final int emb, hidden;
    private final float[] embed, first, bias, second, output, state, logits;
    private final Set<String> recent = new LinkedHashSet<>();
    private final ArrayDeque<int[]> parts = new ArrayDeque<>();
    private final RandomGenerator rng;

    Nicks() {
        this(ThreadLocalRandom.current());
    }

    Nicks(RandomGenerator rng) {
        this.rng = rng;
        var resource = Nicks.class.getResourceAsStream("/assets/axelotol/nicks/model.bin");
        if (resource == null) throw new IllegalStateException("Nickname model is missing");
        try (var in = new DataInputStream(new BufferedInputStream(resource))) {
            if (in.readInt() != 0x4E49434B || in.readInt() != 3) throw new IOException("Invalid nickname model");
            int count = in.readInt();
            emb = in.readInt();
            hidden = in.readInt();
            if (count < 4 || count > 4096 || emb < 1 || emb > 128 || hidden < 1 || hidden > 256) throw new IOException("Invalid model dimensions");
            words = new String[count];
            kinds = new int[count];
            groups = new int[count];
            tags = new int[count];
            used = new int[count];
            choices = new int[count][];
            for (int i = 0; i < count; i++) {
                kinds[i] = in.readUnsignedByte();
                groups[i] = in.readInt();
                tags[i] = in.readUnsignedByte();
                words[i] = in.readUTF();
            }
            embed = read(in, count * emb);
            first = read(in, hidden * emb);
            bias = read(in, hidden);
            second = read(in, count * hidden);
            output = read(in, count);
            state = new float[hidden];
            logits = new float[count];
        } catch (IOException e) {
            throw new IllegalStateException("Could not load nickname model", e);
        }
    }

    private static float[] read(DataInputStream in, int size) throws IOException {
        float[] result = new float[size];
        for (int i = 0; i < size; i++) {
            result[i] = in.readFloat();
            if (!Float.isFinite(result[i])) throw new IOException("Invalid model weight");
        }
        return result;
    }

    String random(Predicate<String> taken) {
        for (int i = 0; i < 128; i++) {
            predict(0);
            int head = sample(0);
            if (head < 0) break;
            String nick = words[head];
            int tail = -1;
            if (kinds[head] == 2 || kinds[head] == 5) {
                predict(head);
                tail = sample(head);
                if (tail < 0) continue;
                nick += words[tail];
            }
            if (available(nick, taken)) return remember(nick, head, tail);
        }
        int start = rng.nextInt(words.length);
        for (int i = 0; i < words.length; i++) {
            int head = (start + i) % words.length;
            if (kinds[head] == 4 && available(words[head], taken)) return remember(words[head], head, -1);
            if (kinds[head] != 2 && kinds[head] != 5) continue;
            int[] candidates = choices(head);
            int offset = candidates.length == 0 ? 0 : rng.nextInt(candidates.length);
            for (int j = 0; j < candidates.length; j++) {
                int tail = candidates[(offset + j) % candidates.length];
                String nick = words[head] + words[tail];
                if (available(nick, taken)) return remember(nick, head, tail);
            }
        }
        throw new IllegalStateException("No unused nicknames available");
    }

    private boolean available(String name, Predicate<String> taken) {
        return name.length() >= 6 && name.length() <= 14 && !recent.contains(name.toLowerCase(Locale.ROOT)) && !taken.test(name);
    }

    private String remember(String name, int head, int tail) {
        if (recent.size() >= 512) recent.remove(recent.iterator().next());
        recent.add(name.toLowerCase(Locale.ROOT));
        if (parts.size() >= 32) {
            int[] previous = parts.removeFirst();
            used[previous[0]]--;
            if (previous[1] >= 0) used[previous[1]]--;
        }
        used[head]++;
        if (tail >= 0) used[tail]++;
        parts.addLast(new int[]{head, tail});
        return name;
    }

    private void predict(int token) {
        for (int i = 0; i < hidden; i++) {
            float sum = bias[i];
            for (int j = 0; j < emb; j++) sum += embed[token * emb + j] * first[i * emb + j];
            state[i] = (float) Math.tanh(sum);
        }
        for (int i = 0; i < words.length; i++) {
            float sum = output[i];
            for (int j = 0; j < hidden; j++) sum += state[j] * second[i * hidden + j];
            logits[i] = sum / 0.8f - used[i] * 0.85f;
        }
    }

    private int sample(int head) {
        int[] candidates = choices(head);
        float max = -Float.MAX_VALUE;
        for (int i : candidates) max = Math.max(max, logits[i]);
        double total = 0;
        for (int i : candidates) total += Math.exp(logits[i] - max);
        double draw = rng.nextDouble() * total;
        for (int i : candidates) if ((draw -= Math.exp(logits[i] - max)) <= 0) return i;
        return -1;
    }

    private int[] choices(int head) {
        if (choices[head] != null) return choices[head];
        int[] candidates = new int[words.length];
        int size = 0;
        for (int i = 0; i < words.length; i++) if (allowed(i, head)) candidates[size++] = i;
        return choices[head] = Arrays.copyOf(candidates, size);
    }

    private boolean allowed(int i, int head) {
        if (head == 0) return kinds[i] == 2 || kinds[i] == 5 || kinds[i] == 4 && words[i].length() >= 6 && words[i].length() <= 12;
        boolean shortName = kinds[head] == 5;
        return kinds[i] == (shortName ? 6 : 3) && (groups[head] & groups[i]) != 0
                && (shortName || (tags[head] & tags[i]) == 0) && fits(words[head], words[i], shortName);
    }

    private static boolean fits(String head, String tail, boolean shortName) {
        int length = head.length() + tail.length();
        if (length < (shortName ? 6 : 7) || length > (shortName ? 11 : 14)) return false;
        String left = head.toLowerCase(Locale.ROOT), right = tail.toLowerCase(Locale.ROOT);
        if (left.charAt(left.length() - 1) == right.charAt(0)) return false;
        if (!shortName) return !left.contains(right) && !right.contains(left);
        String name = left + right;
        int vowels = 0, consonants = 0;
        boolean voiced = false;
        for (int i = 0; i < name.length(); i++) {
            char ch = name.charAt(i);
            if ("aeiou".indexOf(ch) >= 0 || ch == 'y' && (i + 1 == name.length() || "aeiou".indexOf(name.charAt(i + 1)) < 0)) {
                voiced = true;
                vowels++;
                consonants = 0;
            } else {
                consonants++;
                vowels = 0;
            }
            if (vowels >= 3 || consonants >= 4) return false;
            if (i >= 3 && name.charAt(i) == name.charAt(i - 2) && name.charAt(i - 1) == name.charAt(i - 3)) return false;
            if (i >= 5 && name.charAt(i) == name.charAt(i - 3) && name.charAt(i - 1) == name.charAt(i - 4)
                    && name.charAt(i - 2) == name.charAt(i - 5)) return false;
        }
        return voiced;
    }
}
