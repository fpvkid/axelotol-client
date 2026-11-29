#version 150

in vec2 texCoord;
out vec4 fragColor;

uniform sampler2D BlurSampler;
uniform sampler2D GlowSampler;
uniform sampler2D HistorySampler;

layout(std140) uniform HandTrailData {
    vec4 trailData;
};

void main() {
    float inner = smoothstep(0.02, 0.9, texture(BlurSampler, texCoord).a) * 0.55;
    float outer = pow(clamp(texture(GlowSampler, texCoord).a, 0.0, 1.0), 1.15) * 0.95;
    float current = (inner + outer) / 1.5;
    float history = 0.0;
    if (trailData.y > 0.5) {
        history = dot(texture(HistorySampler, texCoord).rg, vec2(1.0, 1.0 / 255.0)) * trailData.x;
    }
    float strength = clamp(max(current, history), 0.0, 1.0);
    if (strength < 0.001) strength = 0.0;
    // Two channels retain enough precision for smooth decay even at high frame rates.
    float encodedStrength = strength * 255.0;
    fragColor = vec4(floor(encodedStrength) / 255.0, fract(encodedStrength), 0.0, 1.0);
}
