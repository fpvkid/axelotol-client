#version 150

#moj_import <axelotol:armor_fx.glsl>

out vec4 fragColor;

void main() {
    Fx p = fx_load();
    vec4 tex = fx_albedo();

    vec2 drift = fx_drift(p, 1.0, 0.9);
    vec2 uv = fx_uv(p) * 0.09;

    float q = fx_fbm(uv + drift, 4);
    float field = fx_fbm(uv + vec2(q * 1.6, -q * 1.3) - drift * 0.6, 4);

    float hot = smoothstep(0.40, 0.78, field);
    float vein = smoothstep(0.50, 0.57, field) - smoothstep(0.57, 0.67, field);

    vec3 cold = p.color * 0.3;
    vec3 warm = mix(p.color, vec3(1.0), 0.55);

    vec3 effect = mix(cold, p.color * 1.35, hot) + warm * vein * 1.5;
    float mask = 0.3 + hot * 0.8 + vein;

    fragColor = fx_finish(p, tex, effect, mask, 1.0);
}
