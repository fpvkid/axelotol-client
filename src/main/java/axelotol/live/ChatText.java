package axelotol.live;

public final class ChatText {
    public static final int LIMIT = 400;
    private ChatText() {}

    public static int previous(String text, int at) {
        return at <= 0 ? 0 : text.offsetByCodePoints(Math.min(at, text.length()), -1);
    }

    public static int next(String text, int at) {
        return at >= text.length() ? text.length() : text.offsetByCodePoints(Math.max(0, at), 1);
    }

    public static String insert(String text, String value, int from, int to) {
        int start = Math.clamp(Math.min(from, to), 0, text.length());
        int end = Math.clamp(Math.max(from, to), start, text.length());
        int room = Math.max(0, LIMIT - text.length() + end - start);
        StringBuilder clean = new StringBuilder();
        for (int i = 0; i < value.length();) {
            int cp = value.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == '\r' || cp == '\n' || cp == '\t') cp = ' ';
            if (Character.isISOControl(cp)) continue;
            if (clean.length() + Character.charCount(cp) > room) break;
            clean.appendCodePoint(cp);
        }
        return text.substring(0, start) + clean + text.substring(end);
    }
}
