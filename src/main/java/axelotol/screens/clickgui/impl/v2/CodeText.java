package axelotol.screens.clickgui.impl.v2;

import axelotol.util.render.font.Fonts;
import axelotol.util.ui.UiTheme;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

final class CodeText {
    private static final Set<String> KEYWORDS = Set.of(
            "var", "let", "const", "function", "return", "if", "else",
            "for", "while", "do", "switch", "case", "default", "break", "continue",
            "true", "false", "null", "undefined", "this", "new", "try", "catch",
            "finally", "throw", "typeof", "instanceof", "delete", "in", "of", "void"
    );
    private static final Set<String> API = Set.of(
            "script", "cfg", "module", "events", "player", "world", "mc",
            "me", "combat", "color", "commands", "worlds", "chats", "r3d", "tasks", "net", "macros",
            "ways", "container", "predict", "scoreboard", "alerts", "engine", "Java",
            "client", "util", "keys", "storage", "shader", "packets", "inv", "rotation",
            "hud", "http", "move", "math", "gfx", "block", "entity", "env", "screen",
            "sound", "interact", "files", "config", "anim", "theme", "bus", "debug", "party", "seq",
            "Fonts", "Palette", "Render2D", "Render3D", "Chat", "Ui", "UiTheme", "HudKit", "Icon",
            "Math", "JSON", "console"
    );
    private static final Set<String> GLOBALS = Set.of(
            "chat", "notify", "print", "cmd", "say", "on", "once", "off",
            "setTimeout", "setInterval", "setImmediate", "clearTimeout", "clearInterval", "clearAllTimers", "require"
    );

    private final List<List<Span>> tokens = new ArrayList<>();
    private List<String> snapshot = List.of();
    private float size, width;

    private record Span(String text, int color) {}

    void update(List<String> lines, float size) {
        if (this.size == size && lines.equals(snapshot)) return;
        this.size = size;
        snapshot = List.copyOf(lines);
        tokens.clear();
        width = 0f;
        boolean block = false, template = false;
        for (String line : lines) {
            width = Math.max(width, Fonts.CODE.getWidth(line, size));
            List<Span> spans = new ArrayList<>();
            for (int i = 0; i < line.length();) {
                int start = i;
                char c = line.charAt(i);
                int color = 0;
                if (block || !template && line.startsWith("/*", i)) {
                    int end = line.indexOf("*/", i + (block ? 0 : 2));
                    block = end < 0;
                    i = block ? line.length() : end + 2;
                    color = 0xFF7F8A9E;
                } else if (!template && line.startsWith("//", i)) {
                    i = line.length();
                    color = 0xFF7F8A9E;
                } else if (template || c == '"' || c == '\'' || c == '`') {
                    char quote = template ? '`' : c;
                    if (!template) i++;
                    template = quote == '`';
                    while (i < line.length()) {
                        char next = line.charAt(i++);
                        if (next == '\\' && i < line.length()) i++;
                        else if (next == quote) { template = false; break; }
                    }
                    color = 0xFFA6CCAC;
                } else if (Character.isDigit(c)) {
                    while (i < line.length() && (Character.isLetterOrDigit(line.charAt(i)) || line.charAt(i) == '.' || line.charAt(i) == '_')) i++;
                    color = 0xFFE3BB87;
                } else if (Character.isJavaIdentifierStart(c)) {
                    while (i < line.length() && Character.isJavaIdentifierPart(line.charAt(i))) i++;
                    String word = line.substring(start, i);
                    if (KEYWORDS.contains(word)) color = 0xFFB5A7E8;
                    else if (API.contains(word)) color = 0xFF94C5D9;
                    else if (GLOBALS.contains(word)) color = 0xFFD9C08C;
                } else {
                    i++;
                }
                spans.add(new Span(line.substring(start, i), color));
            }
            tokens.add(spans);
        }
    }

    float width() {
        return width;
    }

    void draw(int line, float x, float y, int alpha) {
        if (line < 0 || line >= tokens.size()) return;
        for (Span span : tokens.get(line)) {
            int color = span.color == 0 ? UiTheme.text(alpha) : UiTheme.alpha(UiTheme.isLight()
                    ? UiTheme.mix(span.color, UiTheme.text(255), 0.5f) : span.color, alpha);
            Fonts.CODE.draw(span.text, x, y, size, color);
            x += Fonts.CODE.getWidth(span.text, size);
        }
    }
}
