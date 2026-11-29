package axelotol.util.auction;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AuctionPriceParser {

    private static final int MIN_CONFIDENCE = 25;

    private static final String NUMBER = "(\\d{1,3}(?:[ \\u00A0\\u202F.,]\\d{3})+|\\d+(?:[.,]\\d+)?)";
    private static final String SUFFIX = "ккк|kkk|кк|kk|kк|кk|миллиардов|миллиард|млрд|миллионов|миллион|млн|тысяч|тыс|к|k|м|m|b|б|t|т";

    private static final Pattern NUMBER_PATTERN = Pattern.compile(
            NUMBER + "(?:\\s*(" + SUFFIX + ")(?![а-яёa-z]))?", Pattern.CASE_INSENSITIVE);

    private static final Pattern CURRENCY_SYMBOL = Pattern.compile("[$₽⛃⛁✦₴€¥₸₩¤]");

    private static final Pattern CURRENCY_WORD = Pattern.compile(
            "(?:монет|коин|coin|руб|доллар|dollar|\\bар\\b|\\bap\\b|эмеральд|emerald|голд|\\bgold\\b|токен|token|валют|кредит|credit)",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern PRICE_LABEL = Pattern.compile(
            "(?:цена|стоимость|стоит|price|cost|buyout|выкуп|купить\\s*за|прода[ею]тся\\s*за|покупка|\\bbuy\\b)",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern BID_LABEL = Pattern.compile(
            "(?:ставка|ставок|\\bbid\\b|текущая\\s*цена)", Pattern.CASE_INSENSITIVE);

    private static final Pattern PER_UNIT = Pattern.compile(
            "(?:за\\s*(?:шт\\.?|штуку|1\\b|единицу|единицы)|/\\s*шт|\\beach\\b|per\\s*(?:item|unit|pc))",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern PER_STACK = Pattern.compile(
            "(?:за\\s*(?:вс[её]|стак|лот|партию)|\\btotal\\b|итого)", Pattern.CASE_INSENSITIVE);

    private static final Pattern REJECT_LINE = Pattern.compile(
            "(?:осталось|до\\s*конца|истека|заканчива|время|time\\s*left|expir|"
                    + "продавец|seller|владелец|owner|автор|"
                    + "нажми|нажать|клик|click|\\bлкм\\b|\\bпкм\\b|\\bshift\\b|\\bctrl\\b|"
                    + "прочность|durability|"
                    + "количеств|кол-во|amount|quantity|"
                    + "просмотр|views|\\bid\\b|#\\d+|лот\\b|lot\\b|дата|date|баланс|balance)",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern FORMATTING = Pattern.compile("[§&][0-9a-fk-orA-FK-OR]");

    private AuctionPriceParser() {}

    public record Price(long total, boolean perUnit, int confidence, String source) {
        public static final Price NONE = new Price(-1L, false, 0, "");

        public boolean valid() {
            return total > 0L;
        }

        public long unit(int count) {
            if (!valid()) return -1L;
            if (perUnit) return total;
            return Math.max(1L, Math.round(total / (double) Math.max(1, count)));
        }

        public long lot(int count) {
            if (!valid()) return -1L;
            return perUnit ? total * Math.max(1, count) : total;
        }
    }

    public static Price parse(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return Price.NONE;

        Price best = Price.NONE;

        var lore = stack.get(DataComponentTypes.LORE);
        if (lore != null) {
            for (Text line : lore.lines()) {
                Price candidate = parseLine(line.getString(), false);
                if (candidate.confidence() > best.confidence()) best = candidate;
            }
        }

        Price fromName = parseLine(stack.getName().getString(), true);
        if (fromName.confidence() > best.confidence()) best = fromName;

        return best.confidence() >= MIN_CONFIDENCE ? best : Price.NONE;
    }

    public static Price parseLine(String raw) {
        return parseLine(raw, false);
    }

    public static boolean isVolatileLine(String raw) {
        if (raw == null || raw.isBlank()) return true;
        String line = normalize(raw);
        if (line.isBlank()) return true;
        if (REJECT_LINE.matcher(line).find()) return true;
        if (PRICE_LABEL.matcher(line).find() || BID_LABEL.matcher(line).find()) return true;
        if (CURRENCY_SYMBOL.matcher(line).find() || CURRENCY_WORD.matcher(line).find()) return true;
        return isMostlyNumber(line);
    }

    private static Price parseLine(String raw, boolean isName) {
        if (raw == null || raw.isBlank()) return Price.NONE;

        String line = normalize(raw);
        if (line.isBlank()) return Price.NONE;
        if (REJECT_LINE.matcher(line).find()) return Price.NONE;

        boolean hasLabel = PRICE_LABEL.matcher(line).find();
        boolean hasBidLabel = !hasLabel && BID_LABEL.matcher(line).find();
        boolean hasSymbol = CURRENCY_SYMBOL.matcher(line).find();
        boolean hasWord = CURRENCY_WORD.matcher(line).find();
        boolean perUnit = PER_UNIT.matcher(line).find();
        boolean perStack = PER_STACK.matcher(line).find();

        long amount = 0L;
        int found = 0;
        Matcher matcher = NUMBER_PATTERN.matcher(line);
        while (matcher.find()) {
            long value = toAmount(matcher.group(1), matcher.group(2));
            if (value <= 0L) continue;
            found++;
            if (value > amount) amount = value;
        }
        if (found == 0) return Price.NONE;

        int confidence = 0;
        if (hasLabel) confidence += 60;
        if (hasBidLabel) confidence += 40;
        if (hasSymbol) confidence += 45;
        if (hasWord) confidence += 35;
        if (perUnit || perStack) confidence += 15;
        if (isName) confidence -= 25;
        if (!hasLabel && !hasBidLabel && !hasSymbol && !hasWord && found == 1 && isMostlyNumber(line)) {
            confidence += 30;
        }

        if (confidence <= 0) return Price.NONE;
        if (amount < 10L && !hasSymbol && !hasWord && !hasLabel) return Price.NONE;

        return new Price(amount, perUnit && !perStack, confidence, raw);
    }

    private static String normalize(String raw) {
        String line = FORMATTING.matcher(raw).replaceAll("");
        line = line.replace('\u00A0', ' ').replace('\u202F', ' ').replace('ё', 'е').replace('Ё', 'Е');
        return line.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean isMostlyNumber(String line) {
        int digits = 0;
        int letters = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (Character.isDigit(c)) digits++;
            else if (Character.isLetter(c)) letters++;
        }
        return digits > 0 && letters <= 3;
    }

    static long toAmount(String number, String suffix) {
        if (number == null || number.isBlank()) return -1L;
        long multiplier = multiplier(suffix);
        try {
            if (multiplier == 1L) {
                String digits = stripSeparators(number);
                return digits.isEmpty() ? -1L : Long.parseLong(digits);
            }
            double value = toDecimal(number);
            if (value <= 0.0) return -1L;
            return Math.max(1L, Math.round(value * multiplier));
        } catch (NumberFormatException exception) {
            return -1L;
        }
    }

    private static long multiplier(String suffix) {
        if (suffix == null || suffix.isBlank()) return 1L;
        return switch (suffix.toLowerCase(Locale.ROOT)) {
            case "к", "k", "тыс", "тысяч" -> 1_000L;
            case "кк", "kk", "kк", "кk", "м", "m", "млн", "миллион", "миллионов" -> 1_000_000L;
            case "ккк", "kkk", "b", "б", "млрд", "миллиард", "миллиардов" -> 1_000_000_000L;
            case "t", "т" -> 1_000_000_000_000L;
            default -> 1L;
        };
    }

    private static String stripSeparators(String number) {
        return number.replaceAll("[^0-9]", "");
    }

    private static double toDecimal(String number) {
        String cleaned = number.replaceAll("[ \\u00A0\\u202F]", "");
        int lastSeparator = Math.max(cleaned.lastIndexOf('.'), cleaned.lastIndexOf(','));
        if (lastSeparator < 0) {
            return Double.parseDouble(cleaned);
        }
        String tail = cleaned.substring(lastSeparator + 1);
        if (tail.length() == 3) {
            return Double.parseDouble(stripSeparators(cleaned));
        }
        String head = cleaned.substring(0, lastSeparator).replaceAll("[.,]", "");
        return Double.parseDouble(head + "." + tail);
    }
}
