#version 410 core

in vec2 vUV;
in float vAge;
in float vSeed;
in float vMode;
out vec4 fragColor;

layout(std140) uniform ShockData {
    vec4 iColor;
};

const float TAU = 6.28318530718;

void main() {
    vec2 p = vUV * 2.0 - 1.0;
    float r = length(p);
    if (r > 1.0) discard;

    float edgeMask = smoothstep(1.0, 0.82, r);
    float angle = atan(p.y, p.x);
    vec3 base = iColor.rgb;
    vec3 hot = mix(base, vec3(1.0), 0.85);

    int mode = vMode < 0.5 ? 0 : 1;

    vec3 rgb = vec3(0.0);
    float alpha = 0.0;

    if (mode == 0) {
        float progress = 1.0 - pow(1.0 - vAge, 3.0);
        float ringR = progress * 0.74 + 0.04;
        float d = abs(r - ringR);

        float thickness = mix(0.072, 0.030, progress);
        float core = exp(-pow(d / (thickness * 0.44), 2.0));
        float innerGlow = exp(-d / (thickness * 1.7));
        float bloomClose = exp(-d / 0.092) * 0.95;
        float bloomWide = exp(-d / 0.22) * 0.55;
        float outerGlow = bloomClose + bloomWide;

        float subR = ringR * 0.70;
        float subD = abs(r - subR);
        float subGlow = exp(-subD / 0.042) * (1.0 - progress) * 0.60;

        float floorWash = smoothstep(ringR, 0.0, r) * exp(-r * 2.0) * pow(1.0 - vAge, 1.25) * 0.38;
        float sheen = 0.88 + 0.12 * sin(angle * 3.0 + vAge * 7.5 + vSeed * TAU);

        rgb += hot * core * 2.6;
        rgb += base * innerGlow * 1.9 * sheen;
        rgb += base * 1.7 * outerGlow * 1.45;
        rgb += base * subGlow * 1.1;
        rgb += base * floorWash;

        float lifeFade = smoothstep(0.0, 0.04, vAge) * pow(1.0 - vAge, 1.25);
        alpha = (core * 1.0 + innerGlow * 0.82 + outerGlow * 0.58 + subGlow * 0.45 + floorWash * 0.32)
                * lifeFade * iColor.a * edgeMask;
    } else {
        float progress = 1.0 - pow(1.0 - vAge, 3.4);
        float ringR = progress * 0.76 + 0.03;
        float d = abs(r - ringR);

        float thickness = mix(0.026, 0.010, progress);
        float core = exp(-pow(d / (thickness * 0.40), 2.0));
        float innerGlow = exp(-d / (thickness * 1.6));
        float bloom = exp(-d / 0.055) * 0.75 + exp(-d / 0.13) * 0.35;

        float subR = ringR * 0.85;
        float subD = abs(r - subR);
        float subGlow = exp(-subD / 0.018) * (1.0 - progress) * 0.55;

        float sheen = 0.92 + 0.08 * sin(angle * 4.0 - vAge * 9.0 + vSeed * TAU);

        rgb += hot * core * 2.8;
        rgb += base * innerGlow * 1.8 * sheen;
        rgb += base * 1.5 * bloom * 1.1;
        rgb += hot * subGlow * 1.2;

        float lifeFade = smoothstep(0.0, 0.03, vAge) * pow(1.0 - vAge, 1.4);
        alpha = (core * 1.0 + innerGlow * 0.75 + bloom * 0.45 + subGlow * 0.4)
                * lifeFade * iColor.a * edgeMask;
    }

    if (alpha < 0.003) discard;
    fragColor = vec4(rgb, clamp(alpha, 0.0, 1.0));
}
