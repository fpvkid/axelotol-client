#version 150

#moj_import <axelotol:armor_fx.glsl>

out vec4 fragColor;

vec3 palette(float t) {
    return 0.5 + 0.5 * cos(6.2831853 * (t + vec3(0.0, 0.33, 0.67)));
}

void main() {
    Fx p = fx_load();
    vec4 tex = fx_albedo();

    vec2 uv = fx_uv(p) * 0.06;
    float flow = fx_fbm(uv + fx_drift(p, 1.0, 0.5), 3);
    float h = fract(worldY * 0.35 + uv.x * 0.4 + flow * 0.4 - p.phase * 2.0);

    vec3 tone = palette(h);
    float sheen = fx_band(p, 0.45, 3.0, 18.0);
    float rim = fx_rim(1.9);

    vec3 effect = tone * 0.95 + mix(tone, vec3(1.0), 0.8) * sheen * 0.7 + palette(h + 0.1) * rim * 1.1;
    float mask = 0.88 + 0.12 * sheen;

    fragColor = fx_finish(p, tex, effect, mask, 1.0);
}
