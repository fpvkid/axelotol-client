#version 150

layout(std140) uniform AuraGlowData {
    vec4 rect;
    vec4 screen;
    vec4 radii;
    vec4 params;
    vec4 colorA;
    vec4 colorB;
};

out vec2 pixelCoord;
out vec2 rectSize;
out vec4 cornerRadii;
out vec4 auraColorA;
out vec4 auraColorB;
out float spread;
out float intensity;
out float phase;
out float rimWidth;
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

    vec2 pos = positions[gl_VertexID];

    float padding = screen.w + 3.0;

    vec2 expandedPos = rect.xy - padding + pos * (rect.zw + padding * 2.0);
    vec2 ndcPos = (expandedPos / screen.xy) * 2.0 - 1.0;
    ndcPos.y = -ndcPos.y;

    gl_Position = vec4(ndcPos, 0.0, 1.0);

    pixelCoord = pos * (rect.zw + padding * 2.0) - padding;
    rectSize = rect.zw;
    cornerRadii = radii;
    guiScale = screen.z;
    spread = screen.w;
    intensity = params.x;
    phase = params.y;
    rimWidth = params.z;
    auraColorA = colorA;
    auraColorB = colorB;
}
