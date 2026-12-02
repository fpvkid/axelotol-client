#version 150

in vec2 texCoord;
in vec2 texelSize;
in vec2 viewCoord;

out vec4 fragColor;

uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;

layout(std140) uniform MotionBlurData {
    vec4 params;      // x = strength, y = maxRadius, z = samples (4..8), w = flags (bit0: keepHandSharp, bit1: radialMode)
    vec4 extra;       // x = handDepthCutoff, y = aspect, z = unused, w = unused
    mat4 currToPrev;  // transforms current clip space -> previous clip space
};

float igNoise(vec2 p) {
    return fract(52.9829189 * fract(dot(p, vec2(0.06711056, 0.00583715))));
}

void main() {
    vec3 base = texture(SceneSampler, texCoord).rgb;
    float depth = texture(DepthSampler, texCoord).r;

    float flags = params.w;
    bool keepHand = mod(flags, 2.0) >= 0.5;
    if (keepHand && depth < extra.x) {
        fragColor = vec4(base, 1.0);
        return;
    }

    vec4 clipPos = vec4(viewCoord, depth * 2.0 - 1.0, 1.0);
    vec4 prevClip = currToPrev * clipPos;
    if (abs(prevClip.w) < 1e-4) {
        fragColor = vec4(base, 1.0);
        return;
    }

    vec2 prevNdc = prevClip.xy / prevClip.w;
    vec2 prevUv = prevNdc * 0.5 + 0.5;
    if (extra.z > 0.5) {
        prevUv.y = 1.0 - prevUv.y;
    }
    vec2 vel = (prevUv - texCoord) * params.x;

    if (mod(floor(flags * 0.5), 2.0) >= 0.5) {
        vec2 c = texCoord - 0.5;
        float radial = smoothstep(0.02, 0.22, dot(c, c));
        vel *= mix(0.55, 1.0, radial);
    }

    float velLen = length(vel);
    if (velLen < 0.0004) {
        fragColor = vec4(base, 1.0);
        return;
    }

    float maxR = params.y;
    if (velLen > maxR) {
        vel *= maxR / velLen;
    }

    int count = clamp(int(params.z + 0.5), 4, 8);
    float jitter = igNoise(gl_FragCoord.xy);

    vec3 acc = base;
    float totalW = 1.0;
    for (int i = 1; i < 8; i++) {
        if (i >= count) break;
        float t = (float(i) + jitter) / float(count);
        vec2 sampleUv = clamp(texCoord + vel * t, vec2(0.001), vec2(0.999));
        if (keepHand) {
            float sd = texture(DepthSampler, sampleUv).r;
            if (sd < extra.x) continue;
        }
        float w = 1.0 - t * 0.35;
        acc += texture(SceneSampler, sampleUv).rgb * w;
        totalW += w;
    }

    fragColor = vec4(clamp(acc / totalW, 0.0, 1.0), 1.0);
}
