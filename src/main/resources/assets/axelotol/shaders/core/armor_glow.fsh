#version 150

#moj_import <axelotol:armor_fx.glsl>

out vec4 fragColor;

void main() {
    Fx p = fx_load();
    vec4 tex = fx_albedo();

    vec2 uv = fx_uv(p) * 0.1;
    float flow = 0.5 + 0.5 * sin(uv.x * 0.8 + uv.y * 0.6 + fx_turn(p, 2.0));
    float band = fx_band(p, 0.55, 2.0, 26.0);
    float rim = fx_rim(1.7);

    vec3 core = mix(p.color, vec3(1.0), 0.18);
    vec3 hot = mix(p.color, vec3(1.0), 0.6);

    vec3 effect = core * (0.72 + 0.38 * flow) + hot * band * 0.9 + core * rim * 0.7;
    float mask = 0.72 + 0.18 * flow + 0.5 * band;

    fragColor = fx_finish(p, tex, effect, mask, 1.0);
}
