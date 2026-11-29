#version 150

layout(std140) uniform FontData {
    vec4 screen;
    vec4 atlas;
    vec4 chars[1024];
};

uniform sampler2D Sampler0;

in vec2 texCoord;
in vec4 tint;
in float pixels;

out vec4 fragColor;

float median(vec3 v) {
    return max(min(v.r, v.g), min(max(v.r, v.g), v.b));
}

void main() {
    vec2 unit = vec2(atlas.z) / atlas.xy;
    float range = max(0.5 * dot(unit, 1.0 / fwidth(texCoord)), 1.0);
    // Линейное покрытие съедает контраст тонких штрихов на мелком кегле, доля пикселя дилатации его возвращает
    float weight = clamp((22.0 - pixels) / 60.0, 0.0, 0.18);
    float coverage = clamp(range * (median(texture(Sampler0, texCoord).rgb) - 0.5) + weight + 0.5, 0.0, 1.0);
    float alpha = tint.a * coverage;
    if (alpha < 0.004) discard;
    fragColor = vec4(tint.rgb, alpha);
}
