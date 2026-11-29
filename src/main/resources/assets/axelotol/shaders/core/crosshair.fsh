#version 150

layout(std140) uniform CrosshairData {
    vec4 screen;
    vec4 center;
    vec4 shape;
    vec4 state;
    vec4 color;
};
in vec2 point;
out vec4 fragColor;
const float PI = 3.14159265359;

float boxSDF(vec2 p, vec2 halfSize) {
    vec2 d = abs(p) - halfSize;
    return length(max(d, 0.0)) + min(max(d.x, d.y), 0.0);
}

float segmentSDF(vec2 p, vec2 a, vec2 b) {
    vec2 ab = b - a;
    return length(p - a - ab * clamp(dot(p - a, ab) / dot(ab, ab), 0.0, 1.0));
}

vec4 over(vec4 src, vec4 dst) {
    float a = src.a + dst.a * (1.0 - src.a);
    if (a < 0.00001) return vec4(0.0);
    return vec4((src.rgb * src.a + dst.rgb * dst.a * (1.0 - src.a)) / a, a);
}

vec4 ink(float distance, vec3 rgb, float opacity) {
    float aa = max(fwidth(distance) * 0.5, 0.25);
    float line = 1.0 - smoothstep(-aa, aa, distance);
    float shadow = center.w > 0.0 ? (1.0 - smoothstep(-aa, aa, distance - center.w)) * 0.88 : 0.0;
    return over(vec4(rgb, line * opacity), vec4(0.015, 0.02, 0.03, shadow * opacity));
}

void main() {
    int style = int(center.z + 0.5);
    float len = shape.x;
    float thick = shape.y;
    float gap = shape.z;
    float radius = shape.w;
    float scale = screen.w;
    vec2 p = point;
    vec2 q = abs(p);
    float distance;
    float reach = gap + len;
    if (style == 1) {
        distance = length(p) - state.x * 0.5;
        reach = state.x * 0.5;
    } else if (style == 2 || style == 3) {
        distance = abs(length(p) - radius) - thick * 0.5;
        if (style == 3) {
            float angle = abs(mod(atan(p.y, p.x) + PI * 0.25, PI * 0.5) - PI * 0.25);
            distance = max(distance, (angle - PI * 0.15) * radius);
        }
        reach = radius + thick * 0.5;
    } else if (style == 4) {
        vec2 bar = vec2(len, thick) * 0.5;
        distance = min(boxSDF(q - vec2(gap + len * 0.5, gap + len), bar),
                boxSDF(q - vec2(gap + len, gap + len * 0.5), bar.yx));
        reach = (gap + len) * 1.414214;
    } else {
        float horizontal = boxSDF(vec2(q.x, p.y) - vec2(gap + len * 0.5, 0.0), vec2(len, thick) * 0.5);
        float vertical = boxSDF(vec2(p.x, style == 5 ? p.y : q.y) - vec2(0.0, gap + len * 0.5), vec2(thick, len) * 0.5);
        distance = min(horizontal, vertical);
    }
    if (style != 1 && state.x > 0.0) distance = min(distance, length(p) - state.x * 0.5);
    vec4 result = vec4(0.0);
    float meter = reach + 4.0 * scale;
    float meterWidth = 0.85 * scale;
    if (state.y > 0.5 && state.z < 0.999) {
        float track;
        float progress;
        if (state.y < 1.5) {
            vec2 halfSize = vec2(clamp(reach * 0.65, 3.0 * scale, 6.0 * scale), meterWidth * 0.5);
            track = boxSDF(p - vec2(0.0, meter), halfSize);
            float filled = max(0.0, state.z) * halfSize.x * 2.0;
            progress = boxSDF(p - vec2(-halfSize.x + filled * 0.5, meter), vec2(filled * 0.5, halfSize.y));
        } else {
            track = abs(length(p) - meter) - meterWidth * 0.5;
            float angle = mod(atan(p.y, p.x) + PI * 2.5, PI * 2.0);
            progress = max(track, (angle - state.z * PI * 2.0) * meter);
        }
        result = ink(track, color.rgb * 0.4, color.a * 0.7);
        if (state.z > 0.001) result = over(ink(progress, color.rgb, color.a), result);
    }
    if (state.w > 0.001) {
        float start = max(reach + 5.0 * scale, 7.0 * scale) * 0.707107;
        float end = start + 2.5 * scale;
        float marker = segmentSDF(q, vec2(start), vec2(end)) - 0.45 * scale;
        result = over(ink(marker, vec3(1.0), state.w * color.a), result);
    }
    result = over(ink(distance, color.rgb, color.a), result);
    if (result.a < 0.004) discard;
    fragColor = result;
}
