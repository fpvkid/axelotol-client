package axelotol.util.render.font;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.CharacterVisitor;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import net.minecraft.text.TextColor;
import java.util.Arrays;
import java.util.Objects;

public final class VanillaLines {
    private static final int CAP = 1024;
    private static Slot[] slots = new Slot[2048];
    private static int used;
    private static OrderedText pending;
    private static int pendingHash;
    private static boolean pendingOk;
    private static final Content content = new Content();
    private static boolean reading;

    private VanillaLines() {}

    public static TextRenderer.GlyphDrawable get(OrderedText text, float x, float y, int color, boolean shadow, boolean trackEmpty, int background) {
        if (reading) return null;
        pending = text;
        pendingOk = false;
        content.reset();
        reading = true;
        try {
            pendingOk = text.accept(content);
        } finally {
            reading = false;
        }
        pendingHash = content.hash;
        if (!pendingOk) return null;
        int hash = key(pendingHash, x, y, color, shadow, trackEmpty, background);
        Slot[] tab = slots;
        int mask = tab.length - 1;
        for (int i = hash & mask; ; i = (i + 1) & mask) {
            Slot slot = tab[i];
            if (slot == null) return null;
            if (slot.hash == hash && slot.matches(pendingHash, x, y, color, shadow, trackEmpty, background) && content.matches(slot.codes, slot.styles)) return slot.drawable;
        }
    }

    public static void put(OrderedText text, float x, float y, int color, boolean shadow, boolean trackEmpty, int background, TextRenderer.GlyphDrawable drawable) {
        if (reading || !pendingOk || text != pending || drawable == null) return;
        if (used >= CAP) {
            Arrays.fill(slots, null);
            used = 0;
        }
        int hash = key(pendingHash, x, y, color, shadow, trackEmpty, background);
        Slot[] tab = slots;
        int mask = tab.length - 1;
        int i = hash & mask;
        while (tab[i] != null) {
            if (tab[i].hash == hash && tab[i].matches(pendingHash, x, y, color, shadow, trackEmpty, background) && content.matches(tab[i].codes, tab[i].styles)) {
                tab[i].drawable = drawable;
                return;
            }
            i = (i + 1) & mask;
        }
        Slot slot = new Slot();
        slot.hash = hash;
        slot.content = pendingHash;
        slot.codes = Arrays.copyOf(content.codes, content.size);
        slot.styles = Arrays.copyOf(content.styles, content.size);
        slot.x = x;
        slot.y = y;
        slot.color = color;
        slot.background = background;
        slot.shadow = shadow;
        slot.trackEmpty = trackEmpty;
        slot.drawable = drawable;
        tab[i] = slot;
        used++;
    }

    public static void clear() {
        Arrays.fill(slots, null);
        used = 0;
        pending = null;
        pendingOk = false;
        Arrays.fill(content.styles, null);
        content.reset();
    }

    static final class Content implements CharacterVisitor {
        int hash = 1;
        private Style lastStyle;
        private int styleHash;
        private int[] codes = new int[32];
        private Style[] styles = new Style[32];
        private int size;

        @Override
        public boolean accept(int index, Style style, int code) {
            if (size == 4096) return false;
            if (style != lastStyle) {
                if (style.isObfuscated()) return false;
                lastStyle = style;
                styleHash = styleBits(style);
            }
            hash = 31 * hash + code;
            hash = 31 * hash + styleHash;
            if (size == codes.length) {
                codes = Arrays.copyOf(codes, size * 2);
                styles = Arrays.copyOf(styles, size * 2);
            }
            codes[size] = code;
            styles[size++] = style;
            return true;
        }

        void reset() {
            hash = 1;
            size = 0;
            lastStyle = null;
        }

        boolean matches(int[] chars, Style[] spans) {
            if (size != chars.length) return false;
            for (int i = 0; i < size; i++) {
                if (codes[i] != chars[i] || !Objects.equals(styles[i], spans[i])) return false;
            }
            return true;
        }
    }

    private static int styleBits(Style style) {
        int bits = style.isBold() ? 1 : 0;
        if (style.isItalic()) bits |= 2;
        if (style.isUnderlined()) bits |= 4;
        if (style.isStrikethrough()) bits |= 8;
        TextColor color = style.getColor();
        bits = 31 * bits + (color == null ? 0 : color.getRgb());
        return 31 * bits + System.identityHashCode(style.getFont());
    }

    private static int key(int content, float x, float y, int color, boolean shadow, boolean trackEmpty, int background) {
        int hash = content;
        hash = 31 * hash + Float.floatToIntBits(x);
        hash = 31 * hash + Float.floatToIntBits(y);
        hash = 31 * hash + color;
        hash = 31 * hash + background;
        if (shadow) hash = 31 * hash + 1;
        if (trackEmpty) hash = 31 * hash + 2;
        return hash;
    }

    private static final class Slot {
        int hash;
        int content;
        int[] codes;
        Style[] styles;
        float x;
        float y;
        int color;
        int background;
        boolean shadow;
        boolean trackEmpty;
        TextRenderer.GlyphDrawable drawable;

        boolean matches(int contentHash, float px, float py, int tint, boolean drop, boolean empty, int back) {
            return content == contentHash && x == px && y == py && color == tint && background == back && shadow == drop && trackEmpty == empty;
        }
    }
}
