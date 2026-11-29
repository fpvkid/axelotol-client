#version 150

const int MAX_INSTANCES = 128;
struct BoxInstance {
    vec4 rect;
    vec4 shape;
    vec4 color;
};
layout(std140) uniform EspBoxData {
    vec4 screen;
    BoxInstance instances[MAX_INSTANCES];
};
flat in int instanceId;
in vec2 pixel;
in vec2 boxSize;
in float guiScale;
out vec4 fragColor;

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

void main() {
    BoxInstance inst = instances[instanceId];
    float thickness = inst.shape.x;
    float style = inst.shape.y;
    vec2 halfSize = boxSize * 0.5;
    vec2 p = pixel - halfSize;
    float outer = boxSDF(p, halfSize);
    float inner = boxSDF(p, max(halfSize - thickness, 0.0));
    float stroke = max(outer, -inner);
    if (style < 0.5) {
        vec2 corner = halfSize - abs(p);
        vec2 horizontal = vec2(inst.shape.z, thickness) * 0.5;
        vec2 vertical = vec2(thickness, inst.shape.w) * 0.5;
        stroke = min(boxSDF(corner - horizontal, horizontal), boxSDF(corner - vertical, vertical));
    } else if (style > 1.5) {
        vec2 offset = vec2(boxSize.x * 0.3, min(boxSize.x * 0.16, boxSize.y * 0.2));
        vec2 front = vec2(0.0, offset.y);
        vec2 back = vec2(offset.x, 0.0);
        vec2 size = boxSize - offset;
        float frontEdge = boxSDF(pixel - front - size * 0.5, size * 0.5);
        float backEdge = boxSDF(pixel - back - size * 0.5, size * 0.5);
        float links = min(segmentSDF(pixel, front, back), segmentSDF(pixel, front + size, back + size));
        links = min(links, segmentSDF(pixel, front + vec2(size.x, 0.0), back + vec2(size.x, 0.0)));
        links = min(links, segmentSDF(pixel, front + vec2(0.0, size.y), back + vec2(0.0, size.y)));
        stroke = min(min(abs(frontEdge), abs(backEdge)), links) - thickness * 0.5;
    }
    float aa = max(fwidth(stroke) * 0.5, 0.45 / guiScale);
    float fade = mix(1.0, 0.88, clamp(pixel.y / boxSize.y, 0.0, 1.0));
    float shadow = (1.0 - smoothstep(-aa, aa, stroke - 0.55)) * 0.82 * inst.color.a * fade;
    vec4 accum = vec4(0.0, 0.0, 0.0, shadow);
    float line = (1.0 - smoothstep(-aa, aa, stroke)) * inst.color.a * fade;
    accum = over(vec4(inst.color.rgb, line), accum);
    if (accum.a < 0.004) discard;
    fragColor = accum;
}
