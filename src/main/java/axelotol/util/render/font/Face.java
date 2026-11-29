package axelotol.util.render.font;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.text.CharacterVisitor;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

final class Face {

    private static final int FAST = 0x500;
    private static final int CACHE = 4096;

    final float lineHeight, ascender, xHeight;
    final boolean formatted;
    Face bold = this;

    private final Glyph[] fast = new Glyph[FAST];
    private final Map<Integer, Glyph> rest = new HashMap<>();
    private final Map<String, Integer> icons = new HashMap<>();
    private final LinkedHashMap<String, Float> widths = new LinkedHashMap<>(1024, 0.75f, true);
    private final Measure measure = new Measure();
    private final Glyph fallback;
    private int[] kernKeys;
    private float[] kernValues;

    Face() {
        lineHeight = 1.2f;
        ascender = 0.95f;
        xHeight = 0f;
        formatted = false;
        fallback = null;
    }

    Face(JsonObject json, float atlasW, float atlasH, boolean bottomOrigin, boolean formatted) {
        JsonObject metrics = json.getAsJsonObject("metrics");
        lineHeight = number(metrics, "lineHeight", 1.2f);
        ascender = number(metrics, "ascender", 0.95f);
        xHeight = number(metrics, "xHeight", 0f);
        this.formatted = formatted;
        for (JsonElement element : json.getAsJsonArray("glyphs")) {
            parse(element.getAsJsonObject(), atlasW, atlasH, bottomOrigin);
        }
        if (json.has("kerning")) kerning(json.getAsJsonArray("kerning"));
        if (json.has("icons")) {
            for (var entry : json.getAsJsonObject("icons").entrySet()) {
                icons.put(entry.getKey(), entry.getValue().getAsInt());
            }
        }
        fallback = fast['?'];
    }

    private void parse(JsonObject json, float atlasW, float atlasH, boolean bottomOrigin) {
        int code = json.get("unicode").getAsInt();
        float advance = number(json, "advance", 0f);
        Glyph glyph;
        if (json.has("planeBounds") && json.has("atlasBounds")) {
            JsonObject plane = json.getAsJsonObject("planeBounds");
            JsonObject box = json.getAsJsonObject("atlasBounds");
            float left = number(plane, "left", 0f);
            float top = number(plane, "top", 0f);
            float high = Math.max(number(box, "top", 0f), number(box, "bottom", 0f));
            float low = Math.min(number(box, "top", 0f), number(box, "bottom", 0f));
            float v0 = bottomOrigin ? atlasH - high : low;
            float v1 = bottomOrigin ? atlasH - low : high;
            glyph = new Glyph(left, top, number(plane, "right", 0f) - left, top - number(plane, "bottom", 0f),
                    advance, number(box, "left", 0f) / atlasW, v0 / atlasH, number(box, "right", 0f) / atlasW,
                    v1 / atlasH);
        } else {
            glyph = new Glyph(0f, 0f, 0f, 0f, advance, 0f, 0f, 0f, 0f);
        }
        if (code >= 0 && code < FAST) fast[code] = glyph;
        else rest.put(code, glyph);
    }

    private void kerning(JsonArray pairs) {
        int capacity = Integer.highestOneBit(Math.max(4, pairs.size() * 2 - 1)) << 1;
        kernKeys = new int[capacity];
        kernValues = new float[capacity];
        int mask = capacity - 1;
        for (JsonElement element : pairs) {
            JsonArray pair = element.getAsJsonArray();
            int key = pair.get(0).getAsInt() << 16 | pair.get(1).getAsInt();
            int slot = spread(key) & mask;
            while (kernKeys[slot] != 0) slot = slot + 1 & mask;
            kernKeys[slot] = key;
            kernValues[slot] = pair.get(2).getAsFloat();
        }
    }

    private static int spread(int key) {
        int hash = key * 0x9E3779B9;
        return hash ^ hash >>> 16;
    }

    private static float number(JsonObject json, String key, float fallback) {
        return json.has(key) ? json.get(key).getAsFloat() : fallback;
    }

    Glyph glyph(int code) {
        Glyph glyph = code >= 0 && code < FAST ? fast[code] : rest.get(code);
        return glyph != null ? glyph : fallback;
    }

    float kern(int left, int right) {
        if (kernKeys == null || left < 0 || left > 0xFFFF || right > 0xFFFF) return 0f;
        int key = left << 16 | right;
        int mask = kernKeys.length - 1;
        for (int slot = spread(key) & mask; kernKeys[slot] != 0; slot = slot + 1 & mask) {
            if (kernKeys[slot] == key) return kernValues[slot];
        }
        return 0f;
    }

    float advance(int previous, int code) {
        Glyph glyph = glyph(code);
        return kern(previous, code) + (glyph != null ? glyph.advance : 0.5f);
    }

    float hint(float pixels) {
        if (xHeight <= 0f || pixels > 48f) return 1f;
        float raw = xHeight * pixels;
        return Math.max(1f, Math.round(raw)) / raw;
    }

    String icon(String name) {
        Integer code = icons.get(name);
        return code == null ? "" : Character.toString(code);
    }

    float width(String text) {
        if (text == null || text.isEmpty()) return 0f;
        Float hit = widths.get(text);
        if (hit != null) return hit;
        float value = measure(text);
        if (widths.size() >= CACHE) widths.pollFirstEntry();
        widths.put(text, value);
        return value;
    }

    private float measure(String text) {
        int len = text.length();
        if (!formatted && len < 32) {
            boolean simple = true;
            for (int j = 0; j < len; j++) {
                char c = text.charAt(j);
                if (c == '\n' || c >= FAST) {
                    simple = false;
                    break;
                }
            }
            if (simple) {
                float sum = 0f;
                int prev = -1;
                for (int j = 0; j < len; j++) {
                    int c = text.charAt(j);
                    sum += advance(prev, c);
                    prev = c;
                }
                return sum;
            }
        }
        float line = 0f;
        float widest = 0f;
        int previous = -1;
        for (int i = 0; i < len; ) {
            int skip = formatted ? Format.length(text, i) : 0;
            if (skip > 0) {
                i += skip;
                continue;
            }
            int code = text.codePointAt(i);
            i += Character.charCount(code);
            if (code == '\n') {
                widest = Math.max(widest, line);
                line = 0f;
                previous = -1;
                continue;
            }
            line += advance(previous, code);
            previous = code;
        }
        return Math.max(widest, line);
    }

    float width(OrderedText text) {
        measure.reset();
        text.accept(measure);
        return Math.max(measure.widest, measure.line);
    }

    String clip(String text, float maxWidth, float size, String ellipsis) {
        if (text == null || size <= 0f) return "";
        if (width(text) * size <= maxWidth) return text;
        float budget = maxWidth / size - width(ellipsis);
        if (budget <= 0f) return ellipsis;
        float used = 0f;
        int cut = 0;
        int previous = -1;
        for (int i = 0; i < text.length(); ) {
            int skip = formatted ? Format.length(text, i) : 0;
            if (skip > 0) {
                i += skip;
                cut = i;
                continue;
            }
            int code = text.codePointAt(i);
            if (code == '\n') break;
            used += advance(previous, code);
            if (used > budget) break;
            previous = code;
            i += Character.charCount(code);
            cut = i;
        }
        return cut == 0 ? ellipsis : text.substring(0, cut) + ellipsis;
    }

    private final class Measure implements CharacterVisitor {
        private float line, widest;
        private int previous;
        private Face last;

        void reset() {
            line = 0f;
            widest = 0f;
            previous = -1;
            last = null;
        }

        @Override
        public boolean accept(int index, Style style, int code) {
            if (code == '\n') {
                widest = Math.max(widest, line);
                line = 0f;
                previous = -1;
                return true;
            }
            Face face = style.isBold() ? bold : Face.this;
            line += face.advance(face == last ? previous : -1, code);
            previous = code;
            last = face;
            return true;
        }
    }
}
