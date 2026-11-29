#version 150

in vec2 pixelCoord;
in vec2 rectSize;
in vec4 cornerRadii;
in vec4 auraColorA;
in vec4 auraColorB;
in float spread;
in float intensity;
in float phase;
in float rimWidth;
in float guiScale;

out vec4 outColor;

const float TAU = 6.28318530718;

float roundedBoxSDF(vec2 p, vec2 b, vec4 r) {
    r.xy = (p.x > 0.0) ? r.yz : r.xw;
    r.x = (p.y > 0.0) ? r.y : r.x;
    vec2 q = abs(p) - b + r.x;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r.x;
}

void main() {
    vec2 halfSize = rectSize * 0.5;
    vec2 center = pixelCoord - halfSize;

    float maxRadius = min(halfSize.x, halfSize.y);
    vec4 radii = min(cornerRadii, vec4(maxRadius));

    float dist = roundedBoxSDF(center, halfSize, radii);
    float aa = max(fwidth(dist), 0.5 / max(guiScale, 0.5));

    float outside = smoothstep(-aa, aa, dist);
    float inside = 1.0 - outside;

    float falloff = max(spread * 0.45, 0.35);
    float halo = exp(-max(dist, 0.0) / falloff) * outside;

    float rim = 1.0 - smoothstep(0.0, max(rimWidth, aa), abs(dist));

    float angle = atan(center.y, center.x) / TAU + 0.5;
    float sweep = 0.5 + 0.5 * sin((angle - phase) * TAU);

    vec3 col = mix(auraColorA.rgb, auraColorB.rgb, clamp(sweep, 0.0, 1.0));

    float alpha = (halo * 0.85 + rim) * intensity;
    alpha += inside * 0.05 * intensity;

    alpha = clamp(alpha, 0.0, 1.0) * auraColorA.a;
    if (alpha < 0.004) {
        discard;
    }

    col = min(col * (1.0 + rim * 0.45 + halo * 0.15), vec3(1.0));
    outColor = vec4(col, alpha);
}
