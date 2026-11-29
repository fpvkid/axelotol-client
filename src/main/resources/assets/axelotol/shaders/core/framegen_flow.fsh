#version 150

in vec2 texCoord;
out vec4 fragColor;

uniform sampler2D PrevColor;
uniform sampler2D CurrColor;
uniform sampler2D CurrDepth;

layout(std140) uniform FrameGenFlowData {
    mat4 currToPrev;
    vec4 texelParams; // xy = 1/flowRes, zw = 1/fullRes
    vec4 flowParams;  // x = maxFlowUv (e.g. 0.12), y = searchStepUvX, z = searchStepUvY, w = unused
};

float luma(vec3 c) {
    return dot(c, vec3(0.299, 0.587, 0.114));
}

vec2 reprojectCurrToPrev(vec2 uv, float d) {
    vec3 ndc = vec3(uv.x * 2.0 - 1.0, 1.0 - uv.y * 2.0, d);
    vec4 clip = currToPrev * vec4(ndc, 1.0);
    if (abs(clip.w) < 1e-5) return uv;
    vec3 pNdc = clip.xyz / clip.w;
    return vec2(pNdc.x * 0.5 + 0.5, 0.5 - pNdc.y * 0.5);
}

float patchError(vec2 currUv, vec2 prevUv, vec2 stepPx) {
    float err = 0.0;
    vec3 c0 = texture(CurrColor, currUv).rgb;
    vec3 p0 = texture(PrevColor, prevUv).rgb;
    err += dot(abs(c0 - p0), vec3(0.35, 0.45, 0.20)) * 2.0;

    vec2 o1 = vec2(stepPx.x, 0.0);
    vec2 o2 = vec2(0.0, stepPx.y);
    err += abs(luma(texture(CurrColor, currUv + o1).rgb) - luma(texture(PrevColor, prevUv + o1).rgb));
    err += abs(luma(texture(CurrColor, currUv - o1).rgb) - luma(texture(PrevColor, prevUv - o1).rgb));
    err += abs(luma(texture(CurrColor, currUv + o2).rgb) - luma(texture(PrevColor, prevUv + o2).rgb));
    err += abs(luma(texture(CurrColor, currUv - o2).rgb) - luma(texture(PrevColor, prevUv - o2).rgb));
    return err;
}

void main() {
    float d = texture(CurrDepth, texCoord).r;
    vec2 basePrev = reprojectCurrToPrev(texCoord, d);

    if (basePrev.x < 0.01 || basePrev.x > 0.99 || basePrev.y < 0.01 || basePrev.y > 0.99) {
        fragColor = vec4(0.5, 0.5, 0.0, 1.0);
        return;
    }

    vec2 stepPx = texelParams.xy;
    float zeroErr = patchError(texCoord, basePrev, stepPx);

    // Static world already aligns closely after camera+depth reprojection
    if (zeroErr < 0.06) {
        fragColor = vec4(0.5, 0.5, 1.0, 1.0);
        return;
    }

    vec2 bestOffset = vec2(0.0);
    float bestErr = zeroErr;

    // Coarse 2-ring diamond search for moving entities/hand
    vec2 coarseStep = stepPx * 3.0;
    vec2 dirs[8] = vec2[](
        vec2( 1.0,  0.0), vec2(-1.0,  0.0), vec2( 0.0,  1.0), vec2( 0.0, -1.0),
        vec2( 0.7,  0.7), vec2(-0.7,  0.7), vec2( 0.7, -0.7), vec2(-0.7, -0.7)
    );

    for (int r = 1; r <= 2; r++) {
        float scale = float(r);
        for (int i = 0; i < 8; i++) {
            vec2 off = dirs[i] * coarseStep * scale;
            vec2 cand = clamp(basePrev + off, vec2(0.002), vec2(0.998));
            float e = patchError(texCoord, cand, stepPx) + 0.012 * scale;
            if (e < bestErr) {
                bestErr = e;
                bestOffset = cand - basePrev;
            }
        }
    }

    // Fine refinement around best coarse match
    vec2 fineStep = stepPx * 1.25;
    vec2 centerOff = bestOffset;
    for (int i = 0; i < 4; i++) {
        vec2 off = centerOff + dirs[i] * fineStep;
        vec2 cand = clamp(basePrev + off, vec2(0.002), vec2(0.998));
        float e = patchError(texCoord, cand, stepPx) + 0.008;
        if (e < bestErr) {
            bestErr = e;
            bestOffset = cand - basePrev;
        }
    }

    // Reject noisy false matches
    float improvement = (zeroErr - bestErr) / max(zeroErr, 1e-4);
    if (improvement < 0.24) {
        bestOffset = vec2(0.0);
    }

    float maxUv = max(flowParams.x, 0.01);
    vec2 encoded = clamp(bestOffset / maxUv, vec2(-1.0), vec2(1.0)) * 0.5 + 0.5;
    float confidence = clamp(1.0 - bestErr * 0.75, 0.0, 1.0);
    fragColor = vec4(encoded.x, encoded.y, confidence, 1.0);
}
