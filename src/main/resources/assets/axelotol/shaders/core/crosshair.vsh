#version 150

layout(std140) uniform CrosshairData {
    vec4 screen;
    vec4 center;
    vec4 shape;
    vec4 state;
    vec4 color;
};
out vec2 point;

void main() {
    vec2 corners[6] = vec2[](
        vec2(-1.0, -1.0), vec2(1.0, -1.0), vec2(1.0, 1.0),
        vec2(-1.0, -1.0), vec2(1.0, 1.0), vec2(-1.0, 1.0)
    );
    point = corners[gl_VertexID] * screen.z;
    vec2 position = (center.xy + point) / screen.xy * 2.0 - 1.0;
    gl_Position = vec4(position.x, -position.y, 0.0, 1.0);
}
