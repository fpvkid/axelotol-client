#version 150

in vec2 texCoord;
out vec4 fragColor;

uniform sampler2D PrevColor;
uniform sampler2D CurrColor;
uniform sampler2D PrevDepth;
uniform sampler2D CurrDepth;
uniform sampler2D FlowTex;

layout(std140) uniform FrameGenInterpData {
    mat4 currToPrev;
    mat4 prevToCurr;
    vec4 params; // x = alpha (t in 0..1), y = useFlow (0/1), z = sharpness (0..1), w = maxFlowUv
    vec4 texel;  // xy = 1/fullRes, zw = 1/flowRes
};

vec2 reproject(mat4 mat, vec2 uv, float d) {
    vec3 ndc = vec3(uv.x * 2.0 - 1.0, 1.0 - uv.y * 2.0, d);
    vec4 clip = mat * vec4(ndc, 1.0);
    if (abs(clip.w) < 1e-5) return uv;
    vec3 pNdc = clip.xyz / clip.w;
    return vec2(pNdc.x * 0.5 + 0.5, 0.5 - pNdc.y * 0.5);
}

bool inBounds(vec2 uv) {
    return uv.x >= 0.001 && uv.x <= 0.999 && uv.y >= 0.001 && uv.y <= 0.999;
}

float minDepth3x3(sampler2D depthTex, vec2 uv, vec2 px) {
    float d = texture(depthTex, uv).r;
    d = min(d, texture(depthTex, uv + vec2(px.x, 0.0)).r);
    d = min(d, texture(depthTex, uv - vec2(px.x, 0.0)).r);
    d = min(d, texture(depthTex, uv + vec2(0.0, px.y)).r);
    d = min(d, texture(depthTex, uv - vec2(0.0, px.y)).r);
    return d;
}

vec3 sampleSharp(sampler2D tex, vec2 uv, vec2 px, float sharp) {
    vec3 c = texture(tex, uv).rgb;
    if (sharp <= 0.001) return c;
    vec3 n = texture(tex, uv + vec2(0.0, -px.y)).rgb;
    vec3 s = texture(tex, uv + vec2(0.0,  px.y)).rgb;
    vec3 e = texture(tex, uv + vec2( px.x, 0.0)).rgb;
    vec3 w = texture(tex, uv + vec2(-px.x, 0.0)).rgb;
    vec3 avg = (n + s + e + w) * 0.25;
    vec3 mn = min(c, min(min(n, s), min(e, w)));
    vec3 mx = max(c, max(max(n, s), max(e, w)));
    vec3 sharpened = c + (c - avg) * (sharp * 0.85);
    return clamp(sharpened, mn, mx);
}

void main() {
    float t = clamp(params.x, 0.0, 1.0);
    float useFlow = params.y;
    float sharp = params.z;
    float maxUv = max(params.w, 0.01);
    vec2 px = texel.xy;

    // Fast path for real frame presentation (t == 1.0)
    if (t >= 0.999) {
        fragColor = vec4(texture(CurrColor, texCoord).rgb, 1.0);
        return;
    }

    // Use nearest foreground depth around pixel to avoid background bleeding on edges
    float dCurr = minDepth3x3(CurrDepth, texCoord, px);
    float dPrev = minDepth3x3(PrevDepth, texCoord, px);

    vec2 camBack = reproject(currToPrev, texCoord, dCurr) - texCoord;
    vec2 camFwd  = reproject(prevToCurr, texCoord, dPrev) - texCoord;

    // Combine bidirectional camera vectors when consistent, else favor closer surface
    float camConsistency = length(camBack + camFwd);
    vec2 camMotion = (camConsistency < 0.015)
            ? 0.5 * (camBack - camFwd)
            : (dCurr <= dPrev ? camBack : -camFwd);

    // Clamp extreme camera jumps gracefully
    float motionLen = length(camMotion);
    if (motionLen > 0.35) {
        camMotion *= (0.35 / motionLen);
    }

    vec2 resFlow = vec2(0.0);
    if (useFlow > 0.5) {
        vec2 fpx = texel.zw;
        vec3 f0 = texture(FlowTex, texCoord).rgb;
        vec3 f1 = texture(FlowTex, texCoord + vec2(fpx.x, 0.0)).rgb;
        vec3 f2 = texture(FlowTex, texCoord - vec2(fpx.x, 0.0)).rgb;
        vec3 f3 = texture(FlowTex, texCoord + vec2(0.0, fpx.y)).rgb;
        vec3 f4 = texture(FlowTex, texCoord - vec2(0.0, fpx.y)).rgb;
        vec2 avgEnc = (f0.rg * 2.0 + f1.rg + f2.rg + f3.rg + f4.rg) / 6.0;
        float conf = f0.b;
        resFlow = (avgEnc * 2.0 - 1.0) * maxUv * conf;
    }

    // Total backward vector: from t=1 (Curr) back to t=0 (Prev)
    vec2 vBack = camMotion + resFlow;

    // Position at t=0 and t=1 corresponding to pixel at time t
    vec2 uvPrev = texCoord + vBack * t;
    vec2 uvCurr = texCoord - vBack * (1.0 - t);

    bool okPrev = inBounds(uvPrev);
    bool okCurr = inBounds(uvCurr);

    vec3 outColor;
    if (!okPrev && !okCurr) {
        outColor = texture(CurrColor, texCoord).rgb;
    } else if (!okPrev) {
        outColor = sampleSharp(CurrColor, clamp(uvCurr, vec2(0.001), vec2(0.999)), px, sharp);
    } else if (!okCurr) {
        outColor = sampleSharp(PrevColor, clamp(uvPrev, vec2(0.001), vec2(0.999)), px, sharp);
    } else {
        vec3 cPrev = sampleSharp(PrevColor, uvPrev, px, sharp);
        vec3 cCurr = sampleSharp(CurrColor, uvCurr, px, sharp);

        // Occlusion / disocclusion check: never average mismatched surfaces (prevents ghosting/blur!)
        float diff = length(cPrev - cCurr);
        float dP = texture(PrevDepth, uvPrev).r;
        float dC = texture(CurrDepth, uvCurr).r;
        float depthMismatch = abs(dP - dC);

        float disocc = smoothstep(0.18, 0.42, diff) + smoothstep(0.015, 0.06, depthMismatch);
        disocc = clamp(disocc, 0.0, 1.0);

        vec3 blended = mix(cPrev, cCurr, t);
        // On disocclusion, snap to the foreground/closer-in-time frame so edges stay razor sharp
        vec3 snapped = (dC < dP - 0.005) ? cCurr : ((dP < dC - 0.005) ? cPrev : (t < 0.5 ? cPrev : cCurr));
        outColor = mix(blended, snapped, disocc);
    }

    fragColor = vec4(outColor, 1.0);
}
