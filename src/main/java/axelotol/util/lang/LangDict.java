package axelotol.util.lang;

import java.util.HashMap;
import java.util.Map;

public final class LangDict {

    private static final Map<String, String[]> TABLE = new HashMap<>(2048);

    private LangDict() {}

    static void t(String ru, String ua, String en, String pl) {
        TABLE.put(ru, new String[]{ua, en, pl});
    }

    public static String tr(String source) {
        if (source == null || source.isEmpty()) return source;
        Language language = Language.active();
        if (language == Language.RU) return source;
        String[] row = TABLE.get(source);
        if (row == null) return source;
        String value = row[language.ordinal() - 1];
        return value == null || value.isEmpty() ? source : value;
    }

    public static String trPad(String source) {
        if (source == null || source.isEmpty()) return source;
        if (Language.active() == Language.RU) return source;
        int start = 0;
        int end = source.length();
        while (start < end && source.charAt(start) == ' ') start++;
        while (end > start && source.charAt(end - 1) == ' ') end--;
        if (start == 0 && end == source.length()) return tr(source);
        String core = source.substring(start, end);
        String value = tr(core);
        if (value.equals(core)) return source;
        return source.substring(0, start) + value + source.substring(end);
    }

    static {
        LangModules.load();
        LangSettings.load();
        LangHints.load();
        LangUi.load();
        LangHud.load();
    }
}
