#version 410 core

in vec2 vUV;
in vec3 vPos;
in vec2 vSize;
out vec4 fragColor;

layout(std140) uniform WaterData {
    vec4 iColor;
    vec4 iPatternColor;
    vec4 iParams;
    vec4 iCamera;
};

#define TIME iParams.x
#define PI 3.14159265359
#define TAU 6.28318530718

float hash11(float x) {
    return fract(sin(x * 127.1) * 43758.5453123);
}

float hash12(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float noise1(float x) {
    float i = floor(x);
    float f = fract(x);
    float a = hash11(i);
    float b = hash11(i + 1.0);
    float u = f * f * (3.0 - 2.0 * f);
    return mix(a, b, u);
}

float ridged(float x) {
    return 1.0 - abs(noise1(x) * 2.0 - 1.0);
}

float arcJitter(float x, float t) {
    float n = 0.0;
    float amp = 1.0;
    float freq = 1.0;
    for (int i = 0; i < 5; i++) {
        n += ridged(x * freq + t * (1.0 + float(i) * 0.6)) * amp;
        freq *= 2.4;
        amp *= 0.52;
    }
    return n;
}

float sdRoundBox(vec2 p, vec2 halfSize, float r) {
    vec2 q = abs(p) - halfSize + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

void main() {
    vec3 baseColor = iColor.rgb;
    vec3 accentColor = iPatternColor.rgb;

    vec2 metric = vUV * vSize;
    vec2 halfSize = vSize * 0.5;
    vec2 centered = metric - halfSize;

    float cornerRadius = clamp(min(halfSize.x, halfSize.y) * 0.5, 0.006, 0.05);
    float d = sdRoundBox(centered, halfSize, cornerRadius);
    float aa = fwidth(d) + 0.0006;
    float insideMask = 1.0 - smoothstep(-aa, aa, d);
    float edgeSigned = -d;

    float angle = atan(centered.y, centered.x);
    float along = (angle + PI) / TAU;
    float perim = along * 40.0;

    vec3 view = normalize(-vPos);
    vec3 dx = dFdx(vPos);
    vec3 dy = dFdy(vPos);
    vec3 faceNormal = normalize(cross(dx, dy));
    float ndv = abs(dot(faceNormal, view));
    float fresnel = pow(1.0 - ndv, 2.2);

    float flicker = 0.65 + 0.35 * sin(TIME * 41.0 + along * 13.0) * sin(TIME * 17.0 - along * 5.0);
    flicker = clamp(flicker, 0.15, 1.0);
    float bigStrike = pow(hash11(floor(TIME * 1.4)), 10.0) * 2.0;
    flicker = clamp(flicker + bigStrike, 0.0, 2.2);

    float coreRadius = cornerRadius * 0.3;
    float jitter = (arcJitter(perim, TIME * 0.55) - 1.0) * cornerRadius * 1.3;
    float arcPos = edgeSigned + jitter;

    float coreWidth = max(cornerRadius * 0.14, 0.003);
    float coreSD = abs(arcPos - coreRadius) - coreWidth;
    float core = 1.0 - smoothstep(0.0, aa * 1.8, coreSD);

    float glowWidth = coreWidth * 7.0;
    float glow = exp(-abs(arcPos - coreRadius) / glowWidth);

    float segCount = 22.0;
    float sPos = along * segCount;
    float segId = floor(sPos);
    float segF = fract(sPos) - 0.5;

    float branchTime = floor(TIME * 2.2 + hash11(segId * 1.7) * 10.0);
    float branchActive = step(0.80, hash11(segId * 5.91 + branchTime * 2.13));
    float branchDepth = mix(cornerRadius * 1.6, cornerRadius * 4.2, hash11(segId * 2.11));
    float depthT = clamp(arcPos / branchDepth, 0.0, 1.0);
    float branchWidth = mix(0.16, 0.03, depthT);
    float branch = branchActive
            * (1.0 - smoothstep(0.0, branchWidth, abs(segF)))
            * step(0.0, arcPos)
            * step(arcPos, branchDepth)
            * (1.0 - depthT);

    vec2 toCorner = halfSize - abs(centered);
    float cornerDist = length(toCorner);
    float cornerId = step(0.0, centered.x) + step(0.0, centered.y) * 2.0;
    float cornerFlicker = 0.35 + 0.65 * hash11(floor(TIME * 13.0) + cornerId * 4.13);
    float nodeCore = exp(-cornerDist * cornerDist * 380.0) * cornerFlicker;
    float nodeGlow = exp(-cornerDist * 16.0) * cornerFlicker * 0.5;

    vec3 glass = mix(baseColor, vec3(1.0), 0.12) * (0.16 + fresnel * 0.5);
    float sparkCell = hash12(floor(metric * 5.0) + floor(TIME * 2.3));
    float spark = step(0.988, sparkCell) * (0.5 + 0.5 * sin(TIME * 22.0 + sparkCell * 50.0));
    vec3 sparkColor = mix(accentColor, vec3(1.0), 0.6);

    vec3 coreColor = vec3(1.0);
    vec3 innerColor = mix(accentColor, vec3(1.0), 0.3);
    vec3 outerColor = accentColor;
    vec3 nodeColor = mix(accentColor, vec3(1.0), 0.55);

    vec3 rgb = vec3(0.0);
    rgb += glass * insideMask;
    rgb += sparkColor * spark * 1.3 * insideMask;

    rgb += coreColor * core * flicker * 2.3;
    rgb += innerColor * glow * flicker * 0.85;
    rgb += outerColor * branch * flicker * 1.5;
    rgb += nodeColor * nodeCore * 2.1;
    rgb += nodeColor * nodeGlow * 0.85;

    rgb = min(rgb, vec3(4.8));

    float alpha = iColor.w * (0.05 * insideMask
            + fresnel * 0.10 * insideMask
            + spark * 0.5 * insideMask
            + core * flicker * 0.95
            + glow * flicker * 0.30
            + branch * flicker * 0.75
            + nodeCore * 0.9
            + nodeGlow * 0.45);

    fragColor = vec4(rgb, clamp(alpha, 0.0, 1.0));
}