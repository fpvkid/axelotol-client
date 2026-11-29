#version 150

in vec2 texCoord;
out vec4 fragColor;

uniform sampler2D CurrColor;
uniform sampler2D CurrDepth;

layout(std140) uniform FrameGenReprojData {
    mat4 liveToCurr;
    vec4 params; // x = sharpness (0..1), y = unused, z = 1/width, w = 1/height
};

vec2 reproject(vec2 uv, float d) {
    vec3 ndc = vec3(uv.x * 2.0 - 1.0, 1.0 - uv.y * 2.0, d);
    vec4 clip = liveToCurr * vec4(ndc, 1.0);
    if (abs(clip.w) < 1e-5) return uv;
    vec3 pNdc = clip.xyz / clip.w;
    return vec2(pNdc.x * 0.5 + 0.5, 0.5 - pNdc.y * 0.5);
}

vec3 sampleSharp(vec2 uv, vec2 px, float sharp) {
    vec3 c = texture(CurrColor, uv).rgb;
    if (sharp <= 0.001) return c;
    vec3 n = texture(CurrColor, uv + vec2(0.0, -px.y)).rgb;
    vec3 s = texture(CurrColor, uv + vec2(0.0,  px.y)).rgb;
    vec3 e = texture(CurrColor, uv + vec2( px.x, 0.0)).rgb;
    vec3 w = texture(CurrColor, uv + vec2(-px.x, 0.0)).rgb;
    vec3 avg = (n + s + e + w) * 0.25;
    vec3 mn = min(c, min(min(n, s), min(e, w)));
    vec3 mx = max(c, max(max(n, s), max(e, w)));
    vec3 sharpened = c + (c - avg) * (sharp * 0.85);
    return clamp(sharpened, mn, mx);
}

void main() {
    vec2 px = params.zw;
    float sharp = params.x;

    // 2-step iterative depth reprojection for crisp foreground parallax
    float d0 = texture(CurrDepth, texCoord).r;
    vec2 uv1 = clamp(reproject(texCoord, d0), vec2(0.001), vec2(0.999));
    float d1 = texture(CurrDepth, uv1).r;
    float dUse = min(d0, d1);
    vec2 uv2 = clamp(reproject(texCoord, dUse), vec2(0.001), vec2(0.999));

    vec3 col = sampleSharp(uv2, px, sharp);
    fragColor = vec4(col, 1.0);
}
