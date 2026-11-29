package axelotol.cmd;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import axelotol.AxelotolClient;
import axelotol.util.color.AnimatedGradient;

import java.util.concurrent.atomic.AtomicLong;

public final class Chat {

    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final AtomicLong MESSAGE_SEQUENCE = new AtomicLong();

    public static final int CL_TEXT   = 0xC8CDD4;
    public static final int CL_VALUE  = 0xF2F4F7;
    public static final int CL_ACCENT = 0xE8B84A;
    public static final int CL_OK     = 0x5FD38A;
    public static final int CL_WARN   = 0xE8C96A;
    public static final int CL_ERR    = 0xE86A6A;
    public static final int CL_MUTED  = 0x8A93A0;

    public static final String SEPARATOR = " » ";

    public static final String T = hex(CL_TEXT);
    public static final String V = hex(CL_VALUE);
    public static final String A = hex(CL_ACCENT);
    public static final String G = hex(CL_OK);
    public static final String W = hex(CL_WARN);
    public static final String E = hex(CL_ERR);
    public static final String M = hex(CL_MUTED);

    private Chat() {}

    public static void info(String body) {
        sendPrefixed(parse(body, CL_TEXT));
    }

    public static void ok(String body) {
        sendPrefixed(parse(body, CL_OK));
    }

    public static void warn(String body) {
        sendPrefixed(parse(body, CL_WARN));
    }

    public static void err(String body) {
        sendPrefixed(parse(body, CL_ERR));
    }

    public static void send(MutableText... parts) {
        if (mc.player == null) return;
        MutableText line = Text.empty().append(prefix());
        for (MutableText p : parts) line.append(p);
        mc.player.sendMessage(line, false);
        MESSAGE_SEQUENCE.incrementAndGet();
    }

    public static void sendRaw(Text text) {
        if (mc.player == null) return;
        mc.player.sendMessage(text, false);
        MESSAGE_SEQUENCE.incrementAndGet();
    }

    private static void sendPrefixed(MutableText body) {
        if (mc.player == null) return;
        mc.player.sendMessage(Text.empty().append(prefix()).append(body), false);
        MESSAGE_SEQUENCE.incrementAndGet();
    }

    public static long messageSequence() {
        return MESSAGE_SEQUENCE.get();
    }

    public static MutableText prefix() {
        MutableText out = Text.empty();
        String name = AxelotolClient.CHAT_NAME;
        long now = AnimatedGradient.frameTimeMillis();
        for (int i = 0; i < name.length(); i++) {
            int color = AnimatedGradient.colorRgb(i, now);
            out.append(Text.literal(String.valueOf(name.charAt(i)))
                    .setStyle(Style.EMPTY.withColor(color)));
        }
        out.append(literal(SEPARATOR, CL_MUTED));
        return out;
    }

    public static MutableText parse(String input, int defaultColor) {
        MutableText out = Text.empty();
        if (input == null || input.isEmpty()) return out;
        int color = defaultColor;
        StringBuilder buffer = new StringBuilder();
        int i = 0;
        while (i < input.length()) {
            char c = input.charAt(i);
            if (c == '#' && hasHexAt(input, i + 1)) {
                if (buffer.length() > 0) {
                    out.append(literal(buffer.toString(), color));
                    buffer.setLength(0);
                }
                color = Integer.parseInt(input.substring(i + 1, i + 7), 16);
                i += 7;
                continue;
            }
            buffer.append(c);
            i++;
        }
        if (buffer.length() > 0) {
            out.append(literal(buffer.toString(), color));
        }
        return out;
    }

    public static MutableText literal(String content, int color) {
        return Text.literal(content).setStyle(Style.EMPTY.withColor(color));
    }

    public static MutableText text(String content)   { return literal(content, CL_TEXT); }
    public static MutableText value(String content)  { return literal(content, CL_VALUE); }
    public static MutableText accent(String content) { return literal(content, CL_ACCENT); }
    public static MutableText muted(String content)  { return literal(content, CL_MUTED); }
    public static MutableText okT(String content)    { return literal(content, CL_OK); }
    public static MutableText warnT(String content)  { return literal(content, CL_WARN); }
    public static MutableText errT(String content)   { return literal(content, CL_ERR); }

    public static MutableText copy(String displayed, String value) {
        return copy(displayed, value, "Скопировать");
    }

    public static MutableText copy(String displayed, String value, String hover) {
        return Text.literal(displayed).setStyle(Style.EMPTY
                .withColor(CL_ACCENT)
                .withClickEvent(new ClickEvent.CopyToClipboard(value))
                .withHoverEvent(new HoverEvent.ShowText(
                        literal(hover, CL_MUTED))));
    }

    public static MutableText run(String displayed, String command, String hover) {
        return Text.literal(displayed).setStyle(Style.EMPTY
                .withColor(CL_ACCENT)
                .withClickEvent(new ClickEvent.RunCommand(command))
                .withHoverEvent(new HoverEvent.ShowText(
                        literal(hover, CL_MUTED))));
    }

    public static MutableText suggest(String displayed, String command, String hover) {
        return Text.literal(displayed).setStyle(Style.EMPTY
                .withColor(CL_ACCENT)
                .withClickEvent(new ClickEvent.SuggestCommand(command))
                .withHoverEvent(new HoverEvent.ShowText(
                        literal(hover, CL_MUTED))));
    }

    public static String hex(int rgb) {
        return String.format("#%06X", rgb & 0xFFFFFF);
    }

    public static String prefixString() {
        CommandManager manager = CommandManager.getInstance();
        return manager == null ? "." : manager.getPrefix();
    }

    public static void header(String title, int count) {
        if (count >= 0) {
            info(T + title + " " + M + "(" + V + count + M + ")");
        } else {
            info(T + title);
        }
    }

    public static void header(String title) {
        header(title, -1);
    }

    public static void row(String label, String value) {
        send(muted(" · "), parse(label, CL_TEXT), muted(": "), parse(value == null ? "-" : value, CL_VALUE));
    }

    public static void row(String label, MutableText value) {
        send(muted(" · "), parse(label, CL_TEXT), muted(": "), value == null ? value("-") : value);
    }

    public static void row(MutableText label, MutableText value) {
        send(muted(" · "), label == null ? text("-") : label, muted(": "), value == null ? value("-") : value);
    }

    public static void bullet(String body) {
        send(muted(" - "), parse(body, CL_TEXT));
    }

    public static void hint(String body) {
        send(muted(" ? "), parse(body, CL_MUTED));
    }

    public static void actionBar(String body) {
        if (mc.player == null) {
            return;
        }
        mc.player.sendMessage(parse(body, CL_TEXT), true);
    }

    public static void separator() {
        sendRaw(literal("                                        ", CL_MUTED)
                .setStyle(Style.EMPTY.withColor(CL_MUTED).withStrikethrough(true)));
    }

    private static boolean hasHexAt(String s, int start) {
        if (start + 6 > s.length()) return false;
        for (int j = 0; j < 6; j++) {
            char ch = s.charAt(start + j);
            if (!((ch >= '0' && ch <= '9') || (ch >= 'a' && ch <= 'f') || (ch >= 'A' && ch <= 'F'))) return false;
        }
        return true;
    }
}
