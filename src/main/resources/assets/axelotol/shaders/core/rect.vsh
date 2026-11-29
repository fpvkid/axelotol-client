#version 150

struct RectInstance {
    vec4 rect;
    vec4 radii;
    vec4 params;
    vec4 colors[9];
};

layout(std140) uniform RectData {
    vec4 screen;
    RectInstance instances[84];
};

flat out int instanceIndex;
out vec2 fragCoord;
out vec2 pixelCoord;
out vec2 rectSize;

const vec2 QUAD[6] = vec2[6](
    vec2(0.0, 0.0),
    vec2(1.0, 0.0),
    vec2(1.0, 1.0),
    vec2(0.0, 0.0),
    vec2(1.0, 1.0),
    vec2(0.0, 1.0)
);

void main() {
    int index = gl_VertexID / 6;
    vec2 pos = QUAD[gl_VertexID - index * 6];

    vec4 rect = instances[index].rect;
    float grow = max(instances[index].params.z, 1.0 / screen.z);
    vec2 size = rect.zw + 2.0 * grow;

    vec2 screenPos = rect.xy - grow + pos * size;
    vec2 ndcPos = (screenPos / screen.xy) * 2.0 - 1.0;
    ndcPos.y = -ndcPos.y;

    gl_Position = vec4(ndcPos, 0.0, 1.0);

    instanceIndex = index;
    pixelCoord = pos * size - grow;
    fragCoord = pixelCoord / rect.zw;
    rectSize = rect.zw;
}
