#version 150

#moj_import <axelotol:armor_fx.glsl>

out vec4 fragColor;

vec4 hex_cell(vec2 p) {
    vec2 s = vec2(1.0, 1.7320508);
    vec2 a = mod(p, s) - s * 0.5;
    vec2 b = mod(p - s * 0.5, s) - s * 0.5;
    vec2 g = dot(a, a) < dot(b, b) ? a : b;
    return vec4(g, p - g);
}

float hex_dist(vec2 p) {
    p = abs(p);
    return max(p.x * 0.8660254 + p.y * 0.5, p.y);
}

void main() {
    Fx p = fx_load();
    vec4 tex = fx_albedo();

    vec4 cell = hex_cell(fx_uv(p) * 0.16);
    float border = smoothstep(0.34, 0.5, hex_dist(cell.xy));
    float ripple = 0.5 + 0.5 * sin(length(cell.zw) * 1.4 - fx_turn(p, 3.0));
    float flicker = 0.55 + 0.45 * sin(fx_hash(cell.zw) * 37.0 + fx_turn(p, 2.0));
    float rim = fx_rim(2.4);

    vec3 line = mix(p.color, vec3(1.0), 0.45);
    float cellGlow = ripple * flicker;

    vec3 effect = p.color * (0.2 + 0.55 * cellGlow) + line * border * 1.5 + line * rim * 1.1;
    float mask = 0.16 + border * 1.2 + cellGlow * 0.35;

    fragColor = fx_finish(p, tex, effect, mask, 1.0);
}
