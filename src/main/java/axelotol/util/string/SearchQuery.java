package axelotol.util.string;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class SearchQuery {
    private static final String EN = "qwertyuiop[]asdfghjkl;'zxcvbnm,.`";
    private static final String RU = "йцукенгшщзхъфывапролджэячсмитьбюё";
    private static final String[] LATIN = {"a", "b", "v", "g", "d", "e", "zh", "z", "i", "y", "k", "l", "m", "n", "o", "p",
            "r", "s", "t", "u", "f", "h", "ts", "ch", "sh", "sch", "", "y", "", "e", "yu", "ya"};
    private static final Pattern ACRONYM = Pattern.compile("([A-Z]+)([A-Z][a-z])");
    private static final Pattern CAMEL = Pattern.compile("([a-z0-9])([A-Z])");
    private static final Pattern MARKS = Pattern.compile("\\p{M}");
    private static final Pattern BREAKS = Pattern.compile("[^\\p{L}\\p{N}]+");
    private final List<Form> forms;

    public SearchQuery(String query) {
        String raw = query.toLowerCase(Locale.ROOT);
        List<String> variants = new ArrayList<>();
        variants.add(normalize(raw));
        variants.add(normalize(layout(raw, RU, EN)));
        variants.add(normalize(layout(raw, EN, RU)));
        variants.add(translit(normalize(raw)));
        forms = variants.stream().distinct().map(Form::new).toList();
    }

    public int score(String title, String details) {
        if (forms.get(0).text.isEmpty()) return 0;
        String name = normalize(CAMEL.matcher(ACRONYM.matcher(title).replaceAll("$1 $2")).replaceAll("$1 $2"));
        String flat = name.replace(" ", "");
        String description = normalize(details);
        String[] words = name.split(" ");
        StringBuilder initials = new StringBuilder();
        for (String word : words) if (!word.isEmpty()) initials.append(word.charAt(0));
        int best = Integer.MAX_VALUE;
        for (int i = 0; i < forms.size(); i++) {
            Form form = forms.get(i);
            if (form.text.isEmpty()) continue;
            int score;
            if (flat.equals(form.flat)) score = 0;
            else if (flat.startsWith(form.flat)) score = 10;
            else if (flat.contains(form.flat)) score = 22;
            else if (form.flat.length() >= 2 && initials.toString().startsWith(form.flat)) score = 26;
            else {
                int sum = 0;
                for (String part : form.parts) {
                    int match = match(part, name, words, description);
                    if (match < 0) {
                        sum = -1;
                        break;
                    }
                    sum += match;
                }
                if (sum < 0) continue;
                score = sum / form.parts.length;
            }
            best = Math.min(best, score + i * 3);
        }
        return best == Integer.MAX_VALUE ? -1 : best;
    }

    private static int match(String part, String name, String[] words, String description) {
        for (String word : words) if (word.equals(part)) return 14;
        for (String word : words) if (word.startsWith(part)) return 24;
        if (name.contains(part)) return 32;
        int limit = part.length() < 4 ? 0 : part.length() < 7 ? 1 : 2;
        if (limit > 0) {
            for (String word : words) {
                int distance = distance(part, word, limit);
                if (distance <= limit) return 40 + distance * 6;
            }
            int distance = distance(part, name.replace(" ", ""), limit);
            if (distance <= limit) return 40 + distance * 6;
        }
        return description.contains(part) ? 70 : -1;
    }

    private static int distance(String a, String b, int limit) {
        if (Math.abs(a.length() - b.length()) > limit) return limit + 1;
        int[][] table = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) table[i][0] = i;
        for (int j = 0; j <= b.length(); j++) table[0][j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int min = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                int value = Math.min(table[i - 1][j] + 1, Math.min(table[i][j - 1] + 1, table[i - 1][j - 1] + cost));
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    value = Math.min(value, table[i - 2][j - 2] + 1);
                }
                table[i][j] = value;
                min = Math.min(min, value);
            }
            if (min > limit) return limit + 1;
        }
        return table[a.length()][b.length()];
    }

    private static String normalize(String text) {
        String folded = Normalizer.normalize(text.toLowerCase(Locale.ROOT).replace('ё', 'е').replace('ł', 'l'), Normalizer.Form.NFD);
        return BREAKS.matcher(MARKS.matcher(folded).replaceAll("")).replaceAll(" ").trim();
    }

    private static String layout(String text, String from, String to) {
        StringBuilder result = new StringBuilder();
        for (char ch : text.toCharArray()) {
            int index = from.indexOf(ch);
            result.append(index < 0 ? ch : to.charAt(index));
        }
        return result.toString();
    }

    private static String translit(String text) {
        StringBuilder result = new StringBuilder();
        for (char ch : text.toCharArray()) {
            if (ch >= 'а' && ch <= 'я') result.append(LATIN[ch - 'а']);
            else result.append(ch);
        }
        return result.toString();
    }

    private record Form(String text, String flat, String[] parts) {
        Form(String text) {
            this(text, text.replace(" ", ""), text.split(" "));
        }
    }
}
