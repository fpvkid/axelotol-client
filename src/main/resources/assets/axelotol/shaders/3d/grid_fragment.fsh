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

float gyroid(vec3 p) {
    return dot(sin(p), cos(p.yzx));
}

void main() {
    vec3 primary = iColor.rgb;
    vec3 accent = iPatternColor.rgb;
    float density = iColor.w;
    float scale = max(iPatternColor.w, 0.25);

    vec2 metric = vUV * vSize;
    vec2 toEdge = min(metric, vSize - metric);
    float distEdge = min(toEdge.x, toEdge.y);
    float cornerSpan = max(toEdge.x, toEdge.y);
    float distCorner = length(toEdge);
    float aa = max(fwidth(distEdge), 0.0007);

    vec3 world = vPos + iCamera.xyz;
    vec3 n = normalize(cross(dFdx(vPos), dFdy(vPos)));
    vec3 viewDir = normalize(vPos);
    float ndotv = abs(dot(n, -viewDir));
    float fresnel = pow(1.0 - ndotv, 2.8);

    float minDim = min(vSize.x, vSize.y);
    float bracketLen = clamp(minDim * 0.28, 0.045, 0.24);
    float inCorner = 1.0 - smoothstep(bracketLen * 0.60, bracketLen, cornerSpan);

    float lineW = mix(0.0065, 0.017, inCorner);
    float frameLine = 1.0 - smoothstep(lineW - aa, lineW + aa, distEdge);
    float cornerBracket = frameLine * inCorner;

    float edgeHalo = exp(-distEdge * 20.0) * 0.65 + exp(-distEdge * 5.5) * 0.20;
    float cornerBloom = exp(-distCorner * 9.5) * 0.55;

    vec3 pSurface = world * (3.0 * scale);
    vec3 pDeep = (world + viewDir * 0.16) * (3.0 * scale);
    vec3 drift = vec3(TIME * 0.42, -TIME * 0.68, TIME * 0.36);

    float w1 = gyroid(pSurface + drift);
    vec3 warped1 = pSurface + drift + vec3(w1 * 0.65, w1 * 0.45, -w1 * 0.55);
    float gSurface = gyroid(warped1 * 1.35 - vec3(0.0, TIME * 0.55, TIME * 0.35));
    float ribbonOuter = exp(-abs(gSurface) * 4.2);
    float ribbonSharp = smoothstep(0.72, 0.98, ribbonOuter);

    float w2 = gyroid(pDeep - drift * 0.8);
    vec3 warped2 = pDeep - drift * 0.8 + vec3(-w2 * 0.5, w2 * 0.6, w2 * 0.45);
    float gDeep = gyroid(warped2 * 1.85 + vec3(TIME * 0.48, 0.0, -TIME * 0.52));
    float ribbonInner = exp(-abs(gDeep - 0.25) * 5.0);

    float shimmer = pow(ribbonOuter * ribbonInner, 1.6) * 2.2;

    float edgePhase = dot(world, vec3(0.85, 1.15, 0.95)) * 2.6 - TIME * 2.1;
    float edgeWave = 0.5 + 0.5 * sin(edgePhase + w1 * 0.8);
    float edgePulse = pow(max(0.0, sin(edgePhase * 1.4)), 4.0);

    float centerFade = mix(0.28, 1.0, clamp(edgeHalo * 1.4 + fresnel * 0.75, 0.0, 1.0));
    float auroraMask = (ribbonOuter * 0.70 + ribbonInner * 0.45) * centerFade;

    vec3 auroraCol = mix(primary, accent, clamp(ribbonInner * 0.75 + edgeWave * 0.35, 0.0, 1.0));
    vec3 edgeCol = mix(primary, accent, edgeWave * 0.65 + inCorner * 0.35);
    vec3 coreWhite = mix(accent, vec3(1.0), 0.55);

    vec3 rgb = vec3(0.0);
    rgb += primary * (0.06 + fresnel * 0.48);
    rgb += auroraCol * auroraMask * 1.35;
    rgb += coreWhite * (ribbonSharp * centerFade * 0.85 + shimmer * 1.15);
    rgb += edgeCol * (edgeHalo * 0.90 + cornerBloom * 0.80);
    rgb += mix(edgeCol, coreWhite, 0.35 + edgePulse * 0.55) * frameLine * 1.95;
    rgb += coreWhite * cornerBracket * (0.95 + edgePulse * 0.80);
    rgb = min(rgb, vec3(4.0));

    float alpha = density * (0.035
            + fresnel * 0.24
            + auroraMask * 0.52
            + ribbonSharp * centerFade * 0.28
            + shimmer * 0.40
            + edgeHalo * 0.42
            + cornerBloom * 0.38
            + frameLine * 0.95
            + cornerBracket * 0.45);

    fragColor = vec4(rgb, clamp(alpha, 0.0, 1.0));
}