#version 150

in vec2 texCoord;
out vec4 fragColor;

uniform sampler2D SceneSampler;
uniform sampler2D HandSampler;
uniform sampler2D MaskSampler;
uniform sampler2D DepthSampler;
uniform sampler2D BlurSampler;
uniform sampler2D GlowSampler;
uniform sampler2D TrailSampler;

layout(std140) uniform HandGlassData {
    vec4 resTime;
    vec4 tintColor;
    vec4 params;
    vec4 fxParams;
};

float hash21(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

vec2 hash22(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xx + p3.yz) * p3.zy);
}

float snoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float fbm(vec2 p) {
    float v = 0.0;
    float a = 0.50;
    mat2 rot = mat2(0.80, 0.60, -0.60, 0.80);
    for (int i = 0; i < 4; i++) {
        v += a * snoise(p);
        p = rot * p * 2.02 + vec2(19.1, 7.3);
        a *= 0.50;
    }
    return v;
}

float linearDepth(vec2 uv) {
    float d = texture(DepthSampler, uv).r;
    return 0.05 / max(1.0 - d * 0.9998, 0.0002);
}

vec3 iridescent(float phase) {
    return 0.5 + 0.5 * cos(6.283185 * (phase + vec3(0.0, 0.33, 0.67)));
}

vec3 blendScreen(vec3 a, vec3 b) {
    return 1.0 - (1.0 - clamp(a, 0.0, 1.0)) * (1.0 - clamp(b, 0.0, 1.0));
}

vec3 softTone(vec3 c) {
    vec3 hi = max(c - vec3(0.82), vec3(0.0));
    return min(c, vec3(0.82)) + hi / (vec3(1.0) + hi * 2.6) * 0.18;
}

vec2 depthSlope(vec2 uv, vec2 px, float zC, float rad) {
    vec2 lo = px * 2.0;
    vec2 hi = vec2(1.0) - lo;
    vec2 s = px * rad;
    float maxJump = max(zC * 0.075, 0.006);

    vec2 pR = clamp(uv + vec2(s.x, 0.0), lo, hi);
    vec2 pL = clamp(uv - vec2(s.x, 0.0), lo, hi);
    vec2 pU = clamp(uv + vec2(0.0, s.y), lo, hi);
    vec2 pD = clamp(uv - vec2(0.0, s.y), lo, hi);

    float mR = texture(MaskSampler, pR).r;
    float mL = texture(MaskSampler, pL).r;
    float mU = texture(MaskSampler, pU).r;
    float mD = texture(MaskSampler, pD).r;

    float dR = linearDepth(pR) - zC;
    float dL = linearDepth(pL) - zC;
    float dU = linearDepth(pU) - zC;
    float dD = linearDepth(pD) - zC;

    float wR = smoothstep(0.65, 0.95, mR) * smoothstep(maxJump, maxJump * 0.25, abs(dR));
    float wL = smoothstep(0.65, 0.95, mL) * smoothstep(maxJump, maxJump * 0.25, abs(dL));
    float wU = smoothstep(0.65, 0.95, mU) * smoothstep(maxJump, maxJump * 0.25, abs(dU));
    float wD = smoothstep(0.65, 0.95, mD) * smoothstep(maxJump, maxJump * 0.25, abs(dD));

    float gx = (dR * wR - dL * wL) / max(wR + wL, 0.5);
    float gy = (dU * wU - dD * wD) / max(wU + wD, 0.5);
    float scale = 1.0 / max(zC * 0.018 * rad, 0.001);
    return vec2(gx, gy) * scale;
}

vec3 calcSmoothNormal(vec2 uv, vec2 px) {
    float zC = linearDepth(uv);
    vec2 g1 = depthSlope(uv, px, zC, 2.0);
    vec2 g2 = depthSlope(uv, px, zC, 4.0);
    vec2 dg = (g1 * 0.45 + g2 * 0.55);
    dg = dg / (vec2(1.0) + abs(dg) * 1.15);

    vec2 lo = px * 2.0;
    vec2 hi = vec2(1.0) - lo;
    vec2 bs = px * 4.5;
    float bR = texture(BlurSampler, clamp(uv + vec2(bs.x, 0.0), lo, hi)).a;
    float bL = texture(BlurSampler, clamp(uv - vec2(bs.x, 0.0), lo, hi)).a;
    float bU = texture(BlurSampler, clamp(uv + vec2(0.0, bs.y), lo, hi)).a;
    float bD = texture(BlurSampler, clamp(uv - vec2(0.0, bs.y), lo, hi)).a;
    vec2 bev = vec2(bR - bL, bU - bD) * 2.4;

    return normalize(vec3(-dg.x - bev.x, -dg.y - bev.y, 1.05));
}

vec3 smoothRefract(vec2 uv, vec2 nxy, vec2 px, float spread, float frost) {
    vec2 lo = px * 2.0;
    vec2 hi = vec2(1.0) - lo;
    vec2 oR = nxy * px * spread * 1.32;
    vec2 oG = nxy * px * spread;
    vec2 oB = nxy * px * spread * 0.68;
    vec3 midBlur = vec3(
        texture(BlurSampler, clamp(uv + oR, lo, hi)).r,
        texture(BlurSampler, clamp(uv + oG, lo, hi)).g,
        texture(BlurSampler, clamp(uv + oB, lo, hi)).b
    );
    vec3 deepBlur = vec3(
        texture(GlowSampler, clamp(uv + oR * 0.65, lo, hi)).r,
        texture(GlowSampler, clamp(uv + oG * 0.65, lo, hi)).g,
        texture(GlowSampler, clamp(uv + oB * 0.65, lo, hi)).b
    );
    return mix(midBlur, deepBlur, frost);
}

vec3 styleCrystal(vec3 hand, vec2 uv, vec2 px, vec3 n, float fresnel, float innerEdge, vec3 tint) {
    vec3 refr = smoothRefract(uv, n.xy, px, 13.0, 0.42);
    vec3 glassTint = mix(vec3(0.95, 0.98, 1.0), tint * 1.12 + vec3(0.14), 0.30 + innerEdge * 0.44);
    vec3 body = refr * glassTint;
    body = mix(body, hand * mix(vec3(1.0), tint * 1.15 + vec3(0.15), 0.40), 0.16);

    vec3 keyL = normalize(vec3(0.45, 0.80, 0.95));
    vec3 rimL = normalize(vec3(-0.68, -0.30, 0.72));
    float spec1 = pow(max(dot(reflect(-keyL, n), vec3(0.0, 0.0, 1.0)), 0.0), 26.0);
    float spec2 = pow(max(dot(reflect(-rimL, n), vec3(0.0, 0.0, 1.0)), 0.0), 12.0);

    vec3 col = body + tint * (fresnel * 0.56 + innerEdge * 0.30);
    col = blendScreen(col, mix(vec3(1.0), tint, 0.20) * (spec1 * 0.78 + spec2 * 0.26));
    col = blendScreen(col, vec3(0.94, 0.98, 1.0) * pow(fresnel, 2.1) * 0.42);
    return softTone(col);
}

vec3 styleOpal(vec3 hand, vec2 uv, vec2 px, vec3 n, float fresnel, float innerEdge, vec3 tint, float t) {
    float aspect = resTime.x / max(resTime.y, 1.0);
    vec2 p = vec2(uv.x * aspect, uv.y) * 2.6 + n.xy * 0.65;
    float flow = fbm(p + vec2(t * 0.14, -t * 0.11));
    float swirl = fbm(p * 1.65 + vec2(flow * 1.4, t * 0.16));
    vec3 refr = smoothRefract(uv, n.xy + (vec2(flow, swirl) - 0.5) * 0.35, px, 15.0, 0.55);

    float film = (1.0 - n.z) * 1.15 + swirl * 0.85 + t * 0.08;
    vec3 pearl = mix(iridescent(film), tint * 1.18 + vec3(0.12), 0.42);
    vec3 sheen = mix(vec3(0.96, 0.97, 1.0), pearl, 0.65);

    vec3 keyL = normalize(vec3(0.42, 0.82, 0.90));
    float spec = pow(max(dot(reflect(-keyL, n), vec3(0.0, 0.0, 1.0)), 0.0), 22.0);

    vec3 col = mix(refr * mix(vec3(1.0), pearl, 0.48), pearl * 0.85 + refr * 0.35, 0.38) + hand * 0.12;
    col = blendScreen(col, pearl * (fresnel * 0.74 + innerEdge * 0.36));
    col = blendScreen(col, sheen * (spec * 0.72 + pow(fresnel, 2.2) * 0.38));
    return softTone(col);
}

vec3 styleChrome(vec3 hand, vec2 uv, vec2 px, vec3 n, float fresnel, float innerEdge, vec3 tint, float t) {
    float aspect = resTime.x / max(resTime.y, 1.0);
    vec2 p = vec2(uv.x * aspect, uv.y) * 2.4;
    float w1 = fbm(p + vec2(t * 0.18, -t * 0.14)) - 0.5;
    float w2 = fbm(p + vec2(4.1 - t * 0.14, 2.3 + t * 0.16)) - 0.5;
    vec3 mn = normalize(vec3(n.x + w1 * 0.24, n.y + w2 * 0.24, max(n.z, 0.45)));

    vec2 reflUv = clamp(uv - mn.xy * 0.13, px * 2.0, vec2(1.0) - px * 2.0);
    vec3 envWorld = mix(texture(BlurSampler, reflUv).rgb, texture(GlowSampler, reflUv).rgb, 0.28);

    float skyBand = smoothstep(-0.35, 0.55, mn.y + 0.12 * sin(mn.x * 2.6 + t * 0.5));
    float horizon = exp(-pow((mn.y - 0.06) * 4.5, 2.0));
    vec3 studio = mix(vec3(0.08, 0.10, 0.15), vec3(0.92, 0.95, 1.0), skyBand) + vec3(0.70, 0.82, 1.0) * horizon * 0.50;

    vec3 env = mix(envWorld * 1.08, studio, 0.58);
    float luma = dot(env, vec3(0.299, 0.587, 0.114));
    vec3 metal = mix(vec3(0.07, 0.08, 0.11), vec3(0.98, 0.99, 1.0), smoothstep(0.12, 0.86, luma));
    metal *= mix(vec3(1.0), tint * 1.18 + vec3(0.24), 0.34);

    vec3 keyL = normalize(vec3(0.42, 0.84, 0.92));
    vec3 fillL = normalize(vec3(-0.70, 0.22, 0.68));
    float spec1 = pow(max(dot(reflect(-keyL, mn), vec3(0.0, 0.0, 1.0)), 0.0), 34.0);
    float spec2 = pow(max(dot(reflect(-fillL, mn), vec3(0.0, 0.0, 1.0)), 0.0), 16.0);

    vec3 col = mix(hand * 0.18, metal, 0.85);
    col = blendScreen(col, tint * (fresnel * 0.58 + innerEdge * 0.34));
    col = blendScreen(col, vec3(1.0) * (spec1 * 0.86 + spec2 * 0.38));
    return softTone(col);
}

vec3 styleNeon(vec3 hand, vec2 uv, vec2 px, vec3 n, float fresnel, float innerEdge, vec3 tint, float t) {
    vec3 refr = smoothRefract(uv, n.xy, px, 9.0, 0.65);
    float aspect = resTime.x / max(resTime.y, 1.0);
    vec2 p = vec2(uv.x * aspect, uv.y) * 2.8 + n.xy * 0.7;
    vec2 q = vec2(fbm(p + vec2(t * 0.28, -t * 0.18)), fbm(p + vec2(5.1, 2.7) + vec2(-t * 0.20, t * 0.24)));
    float f = fbm(p + q * 1.9 + vec2(0.0, -t * 0.30));

    float vein = smoothstep(0.38, 0.78, 1.0 - abs(f * 2.0 - 1.0));
    vein = vein * vein;
    vec3 smoke = refr * 0.34 + vec3(0.03, 0.04, 0.07) + hand * 0.12;
    vec3 coreCol = mix(tint * 1.35, vec3(0.98, 0.99, 1.0), 0.58);
    float breath = 0.90 + 0.10 * sin(t * 2.4 - uv.y * 3.5);

    vec3 col = blendScreen(smoke, tint * (0.28 + vein * 0.72) * 0.82);
    col = blendScreen(col, coreCol * vein * vein * 0.62);
    col = blendScreen(col, tint * (fresnel * 0.95 + innerEdge * 0.62) * breath);
    col = blendScreen(col, coreCol * pow(fresnel, 2.8) * 0.56);
    return softTone(col);
}

vec3 styleAurora(vec3 hand, vec2 uv, vec2 px, vec3 n, float fresnel, float innerEdge, vec3 tint, float t) {
    vec3 refr = smoothRefract(uv, n.xy, px, 10.0, 0.68);
    float aspect = resTime.x / max(resTime.y, 1.0);
    vec2 p = vec2(uv.x * aspect, uv.y) * 2.2 + n.xy * 0.55;

    float drift = fbm(p + vec2(t * 0.16, -t * 0.12));
    float wave1 = 0.5 + 0.5 * sin(p.x * 2.4 + p.y * 1.1 + drift * 4.2 + t * 0.75);
    float wave2 = 0.5 + 0.5 * cos(p.y * 2.1 - p.x * 1.4 + drift * 3.6 - t * 0.60);
    float curtain = smoothstep(0.18, 0.92, wave1 * 0.62 + wave2 * 0.38);

    vec3 cEmerald = vec3(0.14, 0.96, 0.66);
    vec3 cViolet = mix(vec3(0.56, 0.24, 0.98), tint.gbr, 0.40);
    vec3 aurora = mix(cEmerald, tint * 1.18, smoothstep(0.15, 0.55, curtain));
    aurora = mix(aurora, cViolet, smoothstep(0.55, 0.95, curtain));

    vec3 base = refr * 0.42 + vec3(0.03, 0.06, 0.09) + hand * 0.12;
    vec3 col = blendScreen(base, aurora * (0.38 + curtain * 0.58));
    col = blendScreen(col, mix(aurora, tint, 0.45) * (fresnel * 0.85 + innerEdge * 0.46));
    col = blendScreen(col, vec3(0.90, 0.98, 1.0) * pow(fresnel, 2.6) * 0.42);
    return softTone(col);
}

vec3 starFieldLayer(vec2 coord, float scale, float thresh, float t, float seedOff, float flareWeight, vec3 accent) {
    vec2 g = coord * scale;
    vec2 cell = floor(g);
    vec2 f = fract(g) - 0.5;
    float s = hash21(cell + seedOff);
    if (s < thresh) return vec3(0.0);

    vec2 rnd = hash22(cell + seedOff * 1.7 + 13.3);
    vec2 jitter = (rnd - 0.5) * 0.62;
    vec2 diff = f - jitter;
    float d = length(diff);

    float mag = (s - thresh) / max(1.0 - thresh, 0.001);
    float coreRad = mix(0.055, 0.135, mag);
    float core = smoothstep(coreRad, 0.0, d);
    float glow = exp(-d * d * mix(95.0, 26.0, mag)) * (0.45 + 0.55 * mag);

    float crossFlare = 0.0;
    if (flareWeight > 0.01 && mag > 0.55) {
        float spikeH = exp(-abs(diff.x) * 6.5) * exp(-abs(diff.y) * 58.0);
        float spikeV = exp(-abs(diff.y) * 6.5) * exp(-abs(diff.x) * 58.0);
        crossFlare = (spikeH + spikeV) * flareWeight * smoothstep(0.55, 1.0, mag);
    }

    float twinkle = 0.62 + 0.38 * sin(t * (1.7 + rnd.x * 2.8) + rnd.y * 43.0);
    vec3 warmStar = vec3(1.0, 0.86, 0.66);
    vec3 coolStar = vec3(0.66, 0.82, 1.0);
    vec3 starCol = mix(coolStar, warmStar, hash21(cell + seedOff + 7.9));
    starCol = mix(starCol, mix(vec3(1.0), accent * 1.35, 0.35), 0.42 + 0.38 * mag);

    return starCol * (core * 1.35 + glow * 0.65 + crossFlare) * twinkle;
}

vec3 styleCosmos(vec3 hand, vec2 uv, vec2 px, vec3 n, float fresnel, float innerEdge, vec3 tint, float t) {
    float aspect = resTime.x / max(resTime.y, 1.0);
    vec2 sp = vec2((uv.x - 0.5) * aspect, uv.y - 0.5);
    vec2 camPan = vec2(params.z * 0.42, params.w * 0.42);
    vec2 lens = n.xy * 0.11;

    vec2 skyDeep = sp * 1.85 + camPan * 0.55 + lens * 0.7;
    vec2 skyMid = sp * 2.35 + camPan * 0.85 + lens * 1.0;

    vec2 drift = vec2(t * 0.025, -t * 0.018);
    vec2 q = vec2(fbm(skyDeep + drift), fbm(skyDeep + vec2(5.2, 1.3) - drift));
    vec2 r = vec2(fbm(skyDeep + 2.3 * q + vec2(1.7, 9.2) + drift.yx * 0.6),
                  fbm(skyDeep + 2.3 * q + vec2(8.3, 2.8) - drift * 0.6));
    float field = fbm(skyDeep + 2.1 * r);

    float bandCoord = skyDeep.x * 0.62 + skyDeep.y * 0.78 + (q.x - 0.5) * 0.55;
    float galaxyBand = exp(-pow(sin(bandCoord * 1.15), 2.0) * 4.5);
    float dustLane = smoothstep(0.36, 0.68, fbm(skyMid * 1.55 + r * 1.2));

    vec3 abyss = vec3(0.004, 0.003, 0.014);
    vec3 indigo = mix(vec3(0.04, 0.07, 0.28), tint * 0.38, 0.30);
    vec3 nebulaMid = mix(vec3(0.36, 0.09, 0.68), tint * 0.92, 0.45);
    vec3 nebulaHot = mix(vec3(0.95, 0.48, 0.88), tint * 1.45 + vec3(0.28), 0.55);

    vec3 space = mix(abyss, indigo, smoothstep(0.18, 0.54, field) * (0.45 + 0.55 * galaxyBand));
    space = mix(space, nebulaMid, smoothstep(0.42, 0.74, field) * (0.35 + 0.65 * galaxyBand));
    space += nebulaHot * pow(smoothstep(0.58, 0.94, field), 1.65) * (0.40 + 0.70 * galaxyBand);
    space += mix(indigo, tint, 0.5) * smoothstep(0.62, 1.05, length(r)) * 0.32;
    space *= mix(0.42, 1.0, dustLane);

    vec3 stars = vec3(0.0);
    stars += starFieldLayer(sp + camPan * 0.38 + lens * 0.55 + vec2(t * 0.004, 0.0), 46.0, 0.86, t, 11.0, 0.0, tint) * 0.65;
    stars += starFieldLayer(sp + camPan * 0.62 + lens * 0.85 + vec2(-t * 0.006, t * 0.003), 30.0, 0.88, t, 47.0, 0.45, tint) * 0.95;
    stars += starFieldLayer(sp + camPan * 0.96 + lens * 1.25 + vec2(t * 0.009, -t * 0.005), 16.0, 0.91, t, 89.0, 1.35, tint) * 1.35;
    stars += starFieldLayer(sp + camPan * 1.32 + lens * 1.65 + vec2(-t * 0.011, -t * 0.007), 9.5, 0.94, t, 131.0, 1.85, tint) * 1.60;

    vec3 col = space + stars;
    vec3 rimCol = mix(tint * 1.25, vec3(0.68, 0.46, 1.0), 0.35);
    col = blendScreen(col, rimCol * (fresnel * 0.85 + innerEdge * 0.45));
    col = blendScreen(col, vec3(0.92, 0.96, 1.0) * pow(fresnel, 3.2) * 0.55);
    col += hand * 0.04;
    return softTone(col);
}

vec3 styleLava(vec3 hand, vec2 uv, vec2 px, vec3 n, float fresnel, float innerEdge, vec3 tint, float t) {
    vec3 refr = smoothRefract(uv, n.xy, px, 10.0, 0.72);
    float aspect = resTime.x / max(resTime.y, 1.0);
    vec2 p = vec2(uv.x * aspect, uv.y) * 3.1 + n.xy * 0.60;
    vec2 q = vec2(fbm(p + vec2(t * 0.14, -t * 0.10)), fbm(p + vec2(3.7, 6.2) + vec2(-t * 0.12, t * 0.16)));
    float heat = fbm(p + q * 2.1 + vec2(0.0, -t * 0.20));

    float crack = smoothstep(0.32, 0.78, 1.0 - abs(heat * 2.0 - 1.0));
    float molten = crack * crack;
    vec3 cDeep = vec3(0.12, 0.03, 0.02);
    vec3 cEmber = mix(vec3(1.0, 0.28, 0.04), tint * 1.15, 0.35);
    vec3 cHot = mix(vec3(1.0, 0.88, 0.42), vec3(1.0, 0.96, 0.90), 0.35);

    vec3 magma = mix(cDeep, cEmber, smoothstep(0.18, 0.75, heat));
    magma += cEmber * molten * 0.85 + cHot * molten * molten * 0.95;

    vec3 obsidian = refr * 0.28 + vec3(0.04, 0.02, 0.02) + hand * 0.10;
    vec3 col = blendScreen(obsidian, magma * 0.92);
    col = blendScreen(col, cEmber * (fresnel * 0.90 + innerEdge * 0.56));
    col = blendScreen(col, cHot * pow(fresnel, 3.0) * 0.46);
    return softTone(col);
}

void main() {
    vec2 px = 1.0 / max(resTime.xy, vec2(1.0));
    vec2 lo = px;
    vec2 hi = vec2(1.0) - px;

    vec4 scene = texture(SceneSampler, texCoord);
    float mC = texture(MaskSampler, texCoord).r;
    float mAvg = (mC * 2.0
                + texture(MaskSampler, clamp(texCoord + vec2(px.x, 0.0), lo, hi)).r
                + texture(MaskSampler, clamp(texCoord - vec2(px.x, 0.0), lo, hi)).r
                + texture(MaskSampler, clamp(texCoord + vec2(0.0, px.y), lo, hi)).r
                + texture(MaskSampler, clamp(texCoord - vec2(0.0, px.y), lo, hi)).r) / 6.0;
    float handMask = smoothstep(0.12, 0.72, mix(mC, mAvg, 0.45));

    vec4 blurMid = texture(BlurSampler, texCoord);
    vec4 blurWide = texture(GlowSampler, texCoord);
    float style = resTime.w;
    float time = resTime.z;
    float opacity = clamp(params.x, 0.1, 1.0);
    float glowAmt = clamp(params.y, 0.0, style > 6.5 ? 3.0 : 1.5);
    vec3 tint = tintColor.rgb;

    float outside = 1.0 - handMask;
    float tightHalo = smoothstep(0.06, 0.78, blurMid.a) * 0.46;
    float wideHalo = pow(clamp(blurWide.a, 0.0, 1.0), 1.55) * 0.58;
    float aura = (tightHalo + wideHalo) * outside * glowAmt * (0.45 + 0.55 * opacity);
    if (style > 7.5) {
        // HandSmoke (EvoVis contour FBM flame/smoke along hand & knife edges)
        float aspect = resTime.x / max(resTime.y, 1.0);
        vec2 p = vec2(texCoord.x * aspect, texCoord.y) * 3.2;
        vec2 drift = vec2(time * 0.42, -time * 1.15);
        vec2 warp = vec2(
            fbm(p * 0.9 + drift * 0.8 + vec2(1.7, 4.3)),
            fbm(p * 0.9 + drift * 1.1 + vec2(6.2, 2.1))
        );
        float smokeNoise = fbm(p * 1.35 + warp * 1.65 + vec2(0.0, -time * 1.35));
        float ridge = 1.0 - abs(fbm(p * 2.1 + warp * 1.2 - vec2(time * 0.3, time * 1.6)) * 2.0 - 1.0);
        float flameField = clamp(smokeNoise * 0.65 + ridge * ridge * 0.55, 0.0, 1.35);

        float edge = clamp(abs(mC - handMask) * 3.2 + smoothstep(0.02, 0.85, blurMid.a) * 0.55, 0.0, 1.0);
        float outer = pow(clamp(blurWide.a, 0.0, 1.0), 1.05) * 1.05;
        float glowMask = edge * 0.6 + outer;
        if (fxParams.x > 0.5) {
            float trailMask = dot(texture(TrailSampler, texCoord).rg, vec2(1.0, 1.0 / 255.0)) * 1.8;
            glowMask = max(glowMask, trailMask * 0.45);
        }
        float smokeAura = glowMask * outside * (0.35 + flameField * 0.95) * glowAmt;
        vec3 coreTint = mix(tint, vec3(1.0, 0.96, 0.98), clamp(flameField * 0.45, 0.0, 0.65));
        vec3 original = texture(HandSampler, texCoord).rgb;
        fragColor = vec4(clamp(blendScreen(original, coreTint * smokeAura), 0.0, 1.0), 1.0);
        return;
    }
    if (style > 6.5) {
        float inner = smoothstep(0.02, 0.9, blurMid.a) * 0.55;
        float outer = pow(clamp(blurWide.a, 0.0, 1.0), 1.15) * 0.95;
        float glowMask = inner + outer;
        if (fxParams.x > 0.5) {
            float trailMask = dot(texture(TrailSampler, texCoord).rg, vec2(1.0, 1.0 / 255.0)) * 1.5;
            glowMask = max(glowMask, trailMask * 0.30);
        }
        aura = glowMask * outside * glowAmt * (0.55 + 0.45 * opacity);
        // Overlay the light on the original frame, preserving item textures and edge pixels.
        vec3 original = texture(HandSampler, texCoord).rgb;
        fragColor = vec4(blendScreen(original, tint * aura), 1.0);
        return;
    }

    vec3 haloColor = tint;
    if (style > 0.5 && style < 1.5) {
        haloColor = mix(iridescent(texCoord.x * 0.55 + texCoord.y * 0.45 + time * 0.09), tint, 0.45);
    } else if (style > 1.5 && style < 2.5) {
        haloColor = mix(vec3(0.84, 0.90, 0.98), tint, 0.36);
    } else if (style > 3.5 && style < 4.5) {
        haloColor = mix(vec3(0.18, 0.95, 0.70), tint, 0.52);
    } else if (style > 4.5 && style < 5.5) {
        haloColor = mix(tint, vec3(0.52, 0.24, 0.98), 0.38);
    } else if (style > 5.5) {
        haloColor = mix(vec3(1.0, 0.32, 0.05), tint, 0.32);
    }

    vec3 baseOut = aura > 0.0005 ? blendScreen(scene.rgb, haloColor * aura) : scene.rgb;
    if (handMask <= 0.001) {
        fragColor = vec4(clamp(baseOut, 0.0, 1.0), 1.0);
        return;
    }

    vec3 hand = texture(HandSampler, texCoord).rgb;
    vec3 normal = calcSmoothNormal(texCoord, px);
    float ndotv = clamp(normal.z, 0.0, 1.0);
    float fresnel = 0.05 + 0.95 * pow(1.0 - ndotv, 2.8);
    float innerEdge = clamp((1.0 - blurMid.a) * 1.9, 0.0, 1.0);

    vec3 styled;
    if (style < 0.5) {
        styled = styleCrystal(hand, texCoord, px, normal, fresnel, innerEdge, tint);
    } else if (style < 1.5) {
        styled = styleOpal(hand, texCoord, px, normal, fresnel, innerEdge, tint, time);
    } else if (style < 2.5) {
        styled = styleChrome(hand, texCoord, px, normal, fresnel, innerEdge, tint, time);
    } else if (style < 3.5) {
        styled = styleNeon(hand, texCoord, px, normal, fresnel, innerEdge, tint, time);
    } else if (style < 4.5) {
        styled = styleAurora(hand, texCoord, px, normal, fresnel, innerEdge, tint, time);
    } else if (style < 5.5) {
        styled = styleCosmos(hand, texCoord, px, normal, fresnel, innerEdge, tint, time);
    } else {
        styled = styleLava(hand, texCoord, px, normal, fresnel, innerEdge, tint, time);
    }

    float minMix = style > 4.5 && style < 5.5 ? 0.42 : 0.26;
    float maxMix = style > 4.5 && style < 5.5 ? 1.00 : 0.96;
    float blendAlpha = clamp(mix(minMix, maxMix, opacity) + fresnel * 0.30 + innerEdge * 0.14, 0.0, 1.0);
    vec3 glassMix = mix(blurMid.rgb, styled, blendAlpha);
    vec3 finalRgb = mix(baseOut, glassMix, handMask);
    fragColor = vec4(clamp(finalRgb, 0.0, 1.0), 1.0);
}
