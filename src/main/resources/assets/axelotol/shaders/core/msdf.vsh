#version 150

layout(std140) uniform FontData {
    vec4 screen;
    vec4 atlas;
    vec4 chars[1024];
};

out vec2 texCoord;
out vec4 tint;
out float pixels;

const vec2 QUAD[6] = vec2[6](
    vec2(0.0, 0.0), vec2(1.0, 0.0), vec2(1.0, 1.0),
    vec2(0.0, 0.0), vec2(1.0, 1.0), vec2(0.0, 1.0)
);

void main() {
    int index = gl_VertexID / 6;
    vec2 corner = QUAD[gl_VertexID - index * 6];
    vec4 box = chars[index * 4];
    vec4 uv = chars[index * 4 + 1];
    vec4 spin = chars[index * 4 + 3];

    vec2 position = box.xy + corner * box.zw;
    if (spin.x != 0.0) {
        float s = sin(spin.x);
        float c = cos(spin.x);
        vec2 p = position - spin.yz;
        position = vec2(p.x * c - p.y * s, p.x * s + p.y * c) + spin.yz;
    }
    vec2 ndc = position / screen.xy * 2.0 - 1.0;
    gl_Position = vec4(ndc.x, -ndc.y, 0.0, 1.0);

    texCoord = mix(uv.xy, uv.zw, corner);
    tint = chars[index * 4 + 2];
    pixels = spin.w;
}
