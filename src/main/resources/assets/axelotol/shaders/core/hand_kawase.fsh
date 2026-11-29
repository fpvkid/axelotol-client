#version 150

in vec2 texCoord;
out vec4 fragColor;

uniform sampler2D SourceSampler;

layout(std140) uniform HandKawaseData {
    vec4 stepData;
};

void main() {
    vec2 px = stepData.xy;
    vec2 lo = px * 0.5;
    vec2 hi = vec2(1.0) - lo;

    if (stepData.z < 0.5) {
        vec2 hp = px * (0.5 * stepData.w);
        vec4 sum = texture(SourceSampler, clamp(texCoord, lo, hi)) * 4.0;
        sum += texture(SourceSampler, clamp(texCoord + vec2(-hp.x, -hp.y), lo, hi));
        sum += texture(SourceSampler, clamp(texCoord + vec2( hp.x, -hp.y), lo, hi));
        sum += texture(SourceSampler, clamp(texCoord + vec2(-hp.x,  hp.y), lo, hi));
        sum += texture(SourceSampler, clamp(texCoord + vec2( hp.x,  hp.y), lo, hi));
        fragColor = sum * 0.125;
    } else {
        vec2 hp = px * (0.5 * stepData.w);
        vec4 sum = vec4(0.0);
        sum += texture(SourceSampler, clamp(texCoord + vec2(-hp.x * 2.0, 0.0), lo, hi));
        sum += texture(SourceSampler, clamp(texCoord + vec2( hp.x * 2.0, 0.0), lo, hi));
        sum += texture(SourceSampler, clamp(texCoord + vec2(0.0, -hp.y * 2.0), lo, hi));
        sum += texture(SourceSampler, clamp(texCoord + vec2(0.0,  hp.y * 2.0), lo, hi));
        sum += texture(SourceSampler, clamp(texCoord + vec2(-hp.x, -hp.y), lo, hi)) * 2.0;
        sum += texture(SourceSampler, clamp(texCoord + vec2( hp.x, -hp.y), lo, hi)) * 2.0;
        sum += texture(SourceSampler, clamp(texCoord + vec2(-hp.x,  hp.y), lo, hi)) * 2.0;
        sum += texture(SourceSampler, clamp(texCoord + vec2( hp.x,  hp.y), lo, hi)) * 2.0;
        fragColor = sum / 12.0;
    }
}
