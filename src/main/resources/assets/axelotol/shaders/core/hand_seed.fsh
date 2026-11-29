#version 150

in vec2 texCoord;
out vec4 fragColor;

uniform sampler2D SceneSampler;
uniform sampler2D MaskSampler;

layout(std140) uniform HandSeedData {
    vec4 stepSize;
};

void main() {
    vec2 h = stepSize.xy * 0.5;
    vec2 lo = stepSize.xy;
    vec2 hi = vec2(1.0) - lo;

    vec2 uv0 = clamp(texCoord + vec2(-h.x, -h.y), lo, hi);
    vec2 uv1 = clamp(texCoord + vec2( h.x, -h.y), lo, hi);
    vec2 uv2 = clamp(texCoord + vec2(-h.x,  h.y), lo, hi);
    vec2 uv3 = clamp(texCoord + vec2( h.x,  h.y), lo, hi);

    vec3 rgb = (texture(SceneSampler, uv0).rgb
              + texture(SceneSampler, uv1).rgb
              + texture(SceneSampler, uv2).rgb
              + texture(SceneSampler, uv3).rgb) * 0.25;

    float m = (texture(MaskSampler, uv0).r
             + texture(MaskSampler, uv1).r
             + texture(MaskSampler, uv2).r
             + texture(MaskSampler, uv3).r) * 0.25;

    fragColor = vec4(rgb, clamp(m, 0.0, 1.0));
}
