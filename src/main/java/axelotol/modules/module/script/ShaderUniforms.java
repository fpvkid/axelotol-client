package axelotol.modules.module.script;

import java.nio.ByteBuffer;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

final class ShaderUniforms {
    private static final Pattern COMMENTS = Pattern.compile("/\\*.*?\\*/|//[^\\r\\n]*", Pattern.DOTALL);
    private static final Pattern UNIFORM = Pattern.compile("\\buniform\\s+(\\w+)\\s+([^;{}]+);");
    private static final Pattern FIELD = Pattern.compile("(\\w+)\\s*(?:\\[\\s*(\\d+)\\s*])?");
    private final Map<String, Slot> slots = new LinkedHashMap<>();
    private int size;
    private boolean noise;

    ShaderUniforms() {
        add("vec2", "uResolution", 1, false);
        add("vec4", "uRect", 1, false);
        add("float", "uTime", 1, false);
        add("vec2", "uMouse", 1, false);
        add("float", "uRadius", 1, false);
    }

    String collect(String source) {
        source = COMMENTS.matcher(source).replaceAll("");
        var matcher = UNIFORM.matcher(source);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            String type = matcher.group(1);
            if (type.startsWith("sampler")) {
                if (!type.equals("sampler2D") || !matcher.group(2).trim().equals("uNoise")) {
                    throw new IllegalArgumentException("Unsupported script sampler: " + matcher.group());
                }
                noise = true;
                continue;
            }
            for (String declaration : matcher.group(2).split(",")) {
                var field = FIELD.matcher(declaration.trim());
                if (!field.matches()) throw new IllegalArgumentException("Unsupported uniform: " + declaration);
                boolean array = field.group(2) != null;
                add(type, field.group(1), array ? Integer.parseInt(field.group(2)) : 1, array);
            }
            matcher.appendReplacement(result, "");
        }
        matcher.appendTail(result);
        return result.toString();
    }

    String source(String body) {
        StringBuilder block = new StringBuilder("layout(std140) uniform ScriptData {\n");
        slots.forEach((name, slot) -> block.append(slot.type).append(' ').append(name)
                .append(slot.array ? "[" + slot.count + "]" : "").append(";\n"));
        block.append("};\n");
        body = body.replaceAll("(?m)^\\s*#version[^\\r\\n]*", "");
        return "#version 450\n" + block + body;
    }

    int size() {
        return align(size, 16);
    }

    boolean noise() {
        return noise;
    }

    void scalar(ByteBuffer data, String name, float value) {
        data.putFloat(slots.get(name).offset, value);
    }

    void vector(ByteBuffer data, String name, float first, float second) {
        int offset = slots.get(name).offset;
        data.putFloat(offset, first).putFloat(offset + 4, second);
    }

    void rect(ByteBuffer data, float x, float y, float width, float height) {
        int offset = slots.get("uRect").offset;
        data.putFloat(offset, x).putFloat(offset + 4, y).putFloat(offset + 8, width).putFloat(offset + 12, height);
    }

    void write(ByteBuffer data, String name, Object value) {
        Slot slot = slots.get(name);
        if (slot == null) return;
        int length = value instanceof float[] floats ? floats.length : value instanceof double[] doubles ? doubles.length : 1;
        for (int index = 0; index < Math.min(length, slot.count * slot.columns * slot.rows); index++) {
            double number = value instanceof Number numeric ? numeric.doubleValue()
                    : value instanceof float[] floats ? floats[index]
                    : value instanceof double[] doubles ? doubles[index] : 0;
            int member = index % (slot.columns * slot.rows);
            int offset = slot.offset + index / (slot.columns * slot.rows) * slot.stride
                    + (slot.columns > 1 ? member / slot.rows * 16 + member % slot.rows * 4 : member * 4);
            if (slot.integer) data.putInt(offset, (int) number);
            else data.putFloat(offset, (float) number);
        }
    }

    private void add(String type, String name, int count, boolean array) {
        Slot existing = slots.get(name);
        if (existing != null) {
            if (!existing.type.equals(type) || existing.count != count || existing.array != array) {
                throw new IllegalArgumentException("Conflicting uniform: " + name);
            }
            return;
        }
        int columns = 1;
        int rows;
        if (type.matches("mat[234]")) {
            columns = type.charAt(3) - '0';
            rows = columns;
        } else if (type.matches("[iub]?vec[234]")) {
            rows = type.charAt(type.length() - 1) - '0';
        } else if (type.matches("float|int|uint|bool")) {
            rows = 1;
        } else throw new IllegalArgumentException("Unsupported uniform type: " + type);
        if (count < 1 || count > 1024) throw new IllegalArgumentException("Invalid uniform array size: " + count);
        int alignment = array || columns > 1 || rows > 2 ? 16 : rows * 4;
        int stride = columns > 1 ? columns * 16 : array ? 16 : rows * 4;
        int offset = align(size, alignment);
        slots.put(name, new Slot(type, offset, count, array, columns, rows, stride,
                type.startsWith("i") || type.startsWith("u") || type.startsWith("b")));
        size = offset + stride * count;
    }

    private static int align(int size, int alignment) {
        return (size + alignment - 1) / alignment * alignment;
    }

    private record Slot(String type, int offset, int count, boolean array, int columns, int rows, int stride, boolean integer) {}
}
