#version 150

#moj_import <axelotol:armor_fx.glsl>

out vec4 fragColor;

void main() {
    Fx p = fx_load();
    vec4 tex = fx_albedo();

    vec2 uv = fx_uv(p);
    float scan = 0.5 + 0.5 * sin(uv.y * 1.7 - fx_turn(p, 9.0));
    float fine = 0.5 + 0.5 * sin(uv.y * 9.0);
    float sweep = fx_band(p, 0.5, 1.0, 14.0);
    float glitch = step(0.985, fx_noise(vec2(floor(uv.y * 0.4), floor(p.phase * 90.0))));
    float rim = fx_rim(1.4);

    vec3 tone = mix(p.color, vec3(1.0), 0.25);
    float lines = 0.45 + 0.45 * scan + 0.2 * fine;

    vec3 effect = tone * lines + tone * sweep * 0.8 + tone * rim * 1.6 + vec3(1.0) * glitch * 0.6;
    float mask = 0.4 + 0.5 * scan + 0.4 * sweep + glitch;
    float alpha = mix(1.0, 0.34 + 0.34 * scan + 0.3 * sweep, p.cover);

    fragColor = fx_finish(p, tex, effect, mask, alpha);
}
