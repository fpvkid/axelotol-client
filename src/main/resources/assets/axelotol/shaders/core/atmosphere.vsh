#version 150

layout(std140) uniform AtmosphereData {
    vec4 resolution;
    vec4 tint;
    vec4 params;
    vec4 uForward;
    vec4 uRight;
    vec4 uUp;
    vec4 wetData;
    vec4 wetTint;
    vec4 uCamPos;
};

out vec2 texCoord;
out vec2 texelSize;
out vec2 viewCoord;

void main() {
    vec2 positions[6] = vec2[](
        vec2(-1.0, -1.0),
        vec2(1.0, -1.0),
        vec2(1.0, 1.0),
        vec2(-1.0, -1.0),
        vec2(1.0, 1.0),
        vec2(-1.0, 1.0)
    );
    vec2 uvs[6] = vec2[](
        vec2(0.0, 0.0),
        vec2(1.0, 0.0),
        vec2(1.0, 1.0),
        vec2(0.0, 0.0),
        vec2(1.0, 1.0),
        vec2(0.0, 1.0)
    );
    gl_Position = vec4(positions[gl_VertexID], 0.0, 1.0);
    vec2 uv = uvs[gl_VertexID];
    texCoord = vec2(uv.x, params.y > 0.5 ? 1.0 - uv.y : uv.y);
    viewCoord = uv * 2.0 - 1.0;
    texelSize = 1.0 / resolution.xy;
}
