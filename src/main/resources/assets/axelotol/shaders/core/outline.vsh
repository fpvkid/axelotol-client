#version 150

const int MAX_INSTANCES = 78;

struct OutlineInstance {
    vec4 rect;
    vec4 radii;
    vec4 params;
    vec4 thickA;
    vec4 thickB;
    vec4 colors[8];
};

layout(std140) uniform OutlineData {
    vec4 screen;
    OutlineInstance instances[MAX_INSTANCES];
};

flat out int instanceId;
out vec2 pixelCoord;
out vec2 rectSize;
out vec4 cornerRadii;
out float fragSmoothness;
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
    vec4 thickA = instances[id].thickA;
    vec4 thickB = instances[id].thickB;

    float maxT = max(
        max(max(thickA.x, thickA.y), max(thickA.z, thickA.w)),
        max(max(thickB.x, thickB.y), max(thickB.z, thickB.w))
    );

    float padding = maxT + 2.0;

    vec2 expandedPos = rect.xy - padding + pos * (rect.zw + padding * 2.0);
    vec2 ndcPos = (expandedPos / screen.xy) * 2.0 - 1.0;
    ndcPos.y = -ndcPos.y;

    gl_Position = vec4(ndcPos, 0.0, 1.0);

    instanceId = id;
    pixelCoord = pos * (rect.zw + padding * 2.0) - padding;
    rectSize = rect.zw;
    cornerRadii = instances[id].radii;
    fragSmoothness = instances[id].params.x;
    guiScale = screen.w;
}
