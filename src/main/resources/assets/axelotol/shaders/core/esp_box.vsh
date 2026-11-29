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

flat out int instanceId;
out vec2 pixel;
out vec2 boxSize;
out float guiScale;

void main() {
    vec2 positions[6] = vec2[](
    vec2(0.0, 0.0),
    vec2(1.0, 0.0),
    vec2(1.0, 1.0),
    vec2(0.0, 0.0),
    vec2(1.0, 1.0),
    vec2(0.0, 1.0)
    );

    int id = gl_VertexID / 6;
    vec2 pos = positions[gl_VertexID % 6];

    vec4 rect = instances[id].rect;
    float padding = instances[id].shape.x + 1.5;

    vec2 expandedPos = rect.xy - padding + pos * (rect.zw + padding * 2.0);
    vec2 ndcPos = (expandedPos / screen.xy) * 2.0 - 1.0;
    ndcPos.y = -ndcPos.y;

    gl_Position = vec4(ndcPos, 0.0, 1.0);

    instanceId = id;
    pixel = pos * (rect.zw + padding * 2.0) - padding;
    boxSize = rect.zw;
    guiScale = screen.z;
}
