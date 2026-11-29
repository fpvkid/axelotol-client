#version 410 core

layout(std140) uniform Uniforms {
    mat4 uProjection;
    mat4 uModelView;
};

layout(location = 0) in vec3 inPosition;
layout(location = 1) in vec4 inColor;
layout(location = 2) in vec2 inUV;

out vec2 vUV;
out float vAge;
out float vSeed;
out float vMode;

void main() {
    vUV = inUV;
    vAge = inColor.x;
    vSeed = inColor.y;
    vMode = inColor.z;
    gl_Position = uProjection * uModelView * vec4(inPosition, 1.0);
}
