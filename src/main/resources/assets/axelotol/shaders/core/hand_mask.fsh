#version 150

in vec2 texCoord;
out vec4 fragColor;

uniform sampler2D BeforeSampler;
uniform sampler2D AfterSampler;
uniform sampler2D DepthBeforeSampler;
uniform sampler2D DepthAfterSampler;

void main() {
    float dBefore = texture(DepthBeforeSampler, texCoord).r;
    float dAfter = texture(DepthAfterSampler, texCoord).r;
    float dDiff = abs(dBefore - dAfter);

    vec3 cBefore = texture(BeforeSampler, texCoord).rgb;
    vec3 cAfter = texture(AfterSampler, texCoord).rgb;
    vec3 cDelta = abs(cAfter - cBefore);
    float cMax = max(cDelta.r, max(cDelta.g, cDelta.b));

    float depthHit = smoothstep(0.00001, 0.00012, dDiff) * step(dAfter, 0.99998);
    float colorHit = smoothstep(0.018, 0.075, cMax) * smoothstep(0.000002, 0.00003, dDiff + 0.000008 * step(0.055, cMax));
    float coverage = clamp(max(depthHit, colorHit), 0.0, 1.0);

    fragColor = vec4(coverage, coverage, coverage, 1.0);
}
