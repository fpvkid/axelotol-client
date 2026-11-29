package axelotol.util.render.font;

final class Format {

    private static final String CODES = "0123456789abcdefklmnor";
    private static final int[] LEGACY = new int[16];

    static {
        for (int i = 0; i < 16; i++) {
            int bright = (i >> 3 & 1) * 85;
            int r = (i >> 2 & 1) * 170 + bright + (i == 6 ? 85 : 0);
            int g = (i >> 1 & 1) * 170 + bright;
            int b = (i & 1) * 170 + bright;
            LEGACY[i] = r << 16 | g << 8 | b;
        }
    }

    private Format() {}

    static int length(String text, int index) {
        char prefix = text.charAt(index);
        if (prefix != '§' && prefix != '&' || index + 1 >= text.length()) return 0;
        char code = Character.toLowerCase(text.charAt(index + 1));
        if (code == '#') return hex(text, index + 2) >= 0 ? 8 : 0;
        if (code == 'x') return split(text, index + 2) >= 0 ? 14 : hex(text, index + 2) >= 0 ? 8 : 0;
        return CODES.indexOf(code) >= 0 ? 2 : 0;
    }

    static int color(String text, int index, int base, int current) {
        char code = Character.toLowerCase(text.charAt(index + 1));
        int rgb;
        if (code == '#') {
            rgb = hex(text, index + 2);
        } else if (code == 'x') {
            rgb = split(text, index + 2);
            if (rgb < 0) rgb = hex(text, index + 2);
        } else {
            int legacy = CODES.indexOf(code);
            if (legacy >= 16) return code == 'r' ? base : current;
            rgb = LEGACY[legacy];
        }
        return base & 0xFF000000 | rgb;
    }

    private static int hex(String text, int from) {
        if (from + 6 > text.length()) return -1;
        int rgb = 0;
        for (int i = from; i < from + 6; i++) {
            int digit = Character.digit(text.charAt(i), 16);
            if (digit < 0) return -1;
            rgb = rgb << 4 | digit;
        }
        return rgb;
    }

    private static int split(String text, int from) {
        if (from + 12 > text.length()) return -1;
        int rgb = 0;
        for (int i = from; i < from + 12; i += 2) {
            char prefix = text.charAt(i);
            int digit = Character.digit(text.charAt(i + 1), 16);
            if (prefix != '§' && prefix != '&' || digit < 0) return -1;
            rgb = rgb << 4 | digit;
        }
        return rgb;
    }
}
