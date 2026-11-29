#version 150

#moj_import <axelotol:armor_fx.glsl>

out vec4 fragColor;

float star_layer(vec2 uv, float cells, float threshold, float phase, float turns, float size, out vec3 tint) {
    vec2 grid = uv * cells;
    vec2 cell = floor(grid);
    vec2 local = fract(grid) - 0.5;
    float seed = fx_hash(cell);
    vec2 point = vec2(fx_hash(cell + 3.7), fx_hash(cell + 17.13)) - 0.5;
    vec2 diff = local - point;

    float core = smoothstep(size, 0.0, length(diff));
    float flare = smoothstep(0.4, 0.0, abs(diff.x)) * smoothstep(0.025, 0.0, abs(diff.y))
                + smoothstep(0.4, 0.0, abs(diff.y)) * smoothstep(0.025, 0.0, abs(diff.x));
    float twinkle = 0.3 + 0.7 * (0.5 + 0.5 * sin(phase * turns * 6.2831853 + seed * 37.1));

    tint = mix(mix(vec3(0.55, 0.7, 1.0), vec3(1.0, 0.8, 0.55), fx_hash(cell + 9.4)), vec3(1.0), 0.55);
    return (core + flare * 0.7 * step(0.93, seed)) * step(threshold, seed) * twinkle;
}

void main() {
    Fx p = fx_load();
    vec4 tex = fx_albedo();

    vec2 uv = fx_uv(p) * 0.07;
    vec2 drift = fx_drift(p, 1.0, 0.6);

    vec2 q = vec2(fx_fbm(uv + drift, 4), fx_fbm(uv + vec2(5.2, 1.3) - drift, 4));
    vec2 r = vec2(fx_fbm(uv + 2.8 * q + vec2(1.7, 9.2) + drift.yx * 0.5, 4),
                  fx_fbm(uv + 2.8 * q + vec2(8.3, 2.8) - drift * 0.5, 4));
    float field = fx_fbm(uv + 2.6 * r, 5);

    float hue = 0.5 + 0.5 * sin(fx_turn(p, 1.0));
    vec3 deep = vec3(0.008, 0.004, 0.03);
    vec3 edge = mix(vec3(0.04, 0.1, 0.32), p.color * 0.4, 0.35);
    vec3 mid = mix(mix(vec3(0.3, 0.08, 0.6), vec3(0.1, 0.25, 0.65), hue), p.color, 0.4);
    vec3 core = mix(mix(vec3(1.0, 0.42, 0.85), vec3(0.55, 0.75, 1.0), hue), p.color * 1.6 + vec3(0.3), 0.5);

    vec3 space = mix(deep, edge, smoothstep(0.08, 0.45, field));
    space = mix(space, mid, smoothstep(0.4, 0.72, field));
    space = mix(space, core, pow(smoothstep(0.6, 0.95, field), 1.4));
    space += core * smoothstep(0.7, 1.0, length(r)) * 0.55;
    space += edge * smoothstep(0.75, 1.0, length(q)) * 0.3;

    vec3 tintA, tintB;
    float far = star_layer(uv * 2.6 + drift * 0.1, 26.0, 0.88, p.phase, 3.0, 0.06, tintA);
    float near = star_layer(uv * 1.1 - drift * 0.18, 9.0, 0.94, p.phase, 2.0, 0.09, tintB);
    space += tintA * far * 0.9 + tintB * near * 1.6;

    space = pow(max(space, 0.0), vec3(0.85));
    space += p.color * fx_rim(2.0) * 0.6;

    fragColor = fx_finish(p, tex, space, 0.8 + field * 0.8, 1.0);
}
