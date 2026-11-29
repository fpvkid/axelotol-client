#version 410 core

layout(std140) uniform Uniforms {
    mat4 uProjection;
    mat4 uModelView;
};

layout(location = 0) in vec3 inPosition;
layout(location = 1) in vec4 inColor;
layout(location = 2) in vec2 inUV;

out vec2 vUV;
out vec3 vPos;
out vec2 vSize;

void main() {
    vUV = inUV;
    vPos = inPosition;
    vSize = max(inColor.xy * 16.0, vec2(0.0625));
    gl_Position = uProjection * uModelView * vec4(inPosition, 1.0);
}