#version 150

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;
layout(std140) uniform ArmorFx {
    vec4 FxColor;
    vec4 FxStyle;
    vec4 FxTime;
};

in float sphericalVertexDistance;
in float cylindricalVertexDistance;
in vec4 vertexTint;
in vec2 faceLight;
in vec4 lightMapColor;
in vec2 texCoord0;
in float worldY;
in vec3 viewPos;
in vec3 viewNormal;

struct Fx {
    vec3 color;
    float cover;
    float glow;
    float edge;
    float breath;
    float scale;
    float phase;
};

Fx fx_load() {
    Fx p;
    p.color = FxColor.rgb;
    p.cover = FxColor.a;
    p.glow = FxStyle.x * 1.5;
    p.edge = FxStyle.y * 1.8;
    p.breath = FxStyle.z;
    p.scale = 0.3 + FxStyle.w * 2.7;
    p.phase = FxTime.x;
    return p;
}

vec2 fx_uv(Fx p) {
    return texCoord0 * (64.0 * p.scale);
}

float fx_turn(Fx p, float turns) {
    return p.phase * turns * 6.2831853;
}

float fx_rim(float power) {
    vec3 n = normalize(viewNormal);
#ifdef ARMOR_PREVIEW
    vec3 v = vec3(0.0, 0.0, 1.0);
#else
    vec3 v = normalize(-viewPos);
#endif
    return pow(1.0 - clamp(abs(dot(n, v)), 0.0, 1.0), power);
}

float fx_band(Fx p, float density, float turns, float sharpness) {
    float s = fract(worldY * density - p.phase * turns);
    float d = min(s, 1.0 - s);
    return exp(-d * d * sharpness);
}

float fx_hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float fx_noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(fx_hash(i), fx_hash(i + vec2(1.0, 0.0)), u.x),
               mix(fx_hash(i + vec2(0.0, 1.0)), fx_hash(i + vec2(1.0, 1.0)), u.x), u.y);
}

float fx_fbm(vec2 p, int octaves) {
    float sum = 0.0;
    float amp = 0.5;
    mat2 rot = mat2(0.87, 0.48, -0.48, 0.87);
    for (int i = 0; i < octaves; i++) {
        sum += amp * fx_noise(p);
        p = rot * p * 2.02 + vec2(37.0, 91.0);
        amp *= 0.55;
    }
    return sum;
}

vec2 fx_drift(Fx p, float turns, float radius) {
    float a = fx_turn(p, turns);
    return vec2(cos(a), sin(a)) * radius;
}

vec4 fx_albedo() {
    vec4 tex = texture(Sampler0, texCoord0);
#ifdef ALPHA_CUTOUT
    if (tex.a < ALPHA_CUTOUT) discard;
#endif
    return tex;
}

vec4 fx_finish(Fx p, vec4 tex, vec3 effect, float mask, float alpha) {
    float light = gl_FrontFacing ? faceLight.x : faceLight.y;
    vec3 base = tex.rgb * vertexTint.rgb * ColorModulator.rgb * light * lightMapColor.rgb;

    float m = clamp(mask, 0.0, 1.0);
    vec3 lit = effect * p.breath;
    vec3 col = mix(base, lit, clamp(p.cover * m, 0.0, 1.0));
    col += lit * (p.glow * m + p.edge * fx_rim(2.2));

    vec4 result = vec4(clamp(col, 0.0, 1.0), tex.a * vertexTint.a * ColorModulator.a * alpha);
#ifdef ARMOR_PREVIEW
    return result;
#else
    return apply_fog(result, sphericalVertexDistance, cylindricalVertexDistance,
                     FogEnvironmentalStart, FogEnvironmentalEnd,
                     FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
#endif
}
