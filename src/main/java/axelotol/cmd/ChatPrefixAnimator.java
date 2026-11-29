package axelotol.cmd;

import net.minecraft.text.CharacterVisitor;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import axelotol.AxelotolClient;
import axelotol.util.color.AnimatedGradient;

public final class ChatPrefixAnimator {
    private static final String PREFIX = AxelotolClient.CHAT_NAME;

    private ChatPrefixAnimator() {}

    public static OrderedText apply(OrderedText original) {
        Prefix prefix = new Prefix();
        original.accept(prefix);
        if (prefix.end < 0) return original;
        return visitor -> original.accept(new Paint(visitor, prefix));
    }

    private static final class Prefix implements CharacterVisitor {
        int start = -1;
        int end = -1;
        int separatorEnd = -1;
        int offset;
        int matched;
        boolean separator;

        @Override
        public boolean accept(int index, Style style, int code) {
            int position = offset;
            offset += Character.charCount(code);
            if (end < 0) {
                if (start < 0 && Character.isWhitespace(code)) return true;
                if (start < 0) start = position;
                if (code != PREFIX.codePointAt(matched)) return false;
                matched += Character.charCount(code);
                if (matched == PREFIX.length()) end = offset;
                return true;
            }
            if (!separator) {
                if (Character.isWhitespace(code)) return true;
                if (code != 0x00BB && code != 0x203A) return false;
                separator = true;
                separatorEnd = offset;
                return true;
            }
            if (!Character.isWhitespace(code)) return false;
            separatorEnd = offset;
            return true;
        }
    }

    private static final class Paint implements CharacterVisitor {
        private final CharacterVisitor visitor;
        private final Prefix prefix;
        private final long now = AnimatedGradient.frameTimeMillis();
        private int offset;

        Paint(CharacterVisitor visitor, Prefix prefix) {
            this.visitor = visitor;
            this.prefix = prefix;
        }

        @Override
        public boolean accept(int index, Style style, int code) {
            int position = offset;
            offset += Character.charCount(code);
            if (position >= prefix.start && position < prefix.end) {
                style = style.withColor(AnimatedGradient.colorRgb(position - prefix.start, now) & 0xFFFFFF);
            } else if (prefix.separatorEnd >= 0 && position >= prefix.end && position < prefix.separatorEnd) {
                style = style.withColor(Chat.CL_MUTED);
            }
            return visitor.accept(position, style, code);
        }
    }
}
