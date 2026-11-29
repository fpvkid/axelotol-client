#version 150

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;
layout(std140) uniform CrystalFx {
    vec4 CrystalColor;
    vec4 CrystalStyle;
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
out vec4 fragColor;

void main() {
    vec4 tex = texture(Sampler0, texCoord0);
    vec3 normal = normalize(viewNormal);
    vec3 eye = normalize(-viewPos);
    float facing = abs(dot(normal, eye));
    float rim = pow(1.0 - facing, 3.0);
    float light = gl_FrontFacing ? faceLight.x : faceLight.y;
    vec3 color = CrystalColor.rgb;
    float strength = CrystalColor.a;
    float time = CrystalStyle.x;
    vec2 uv = fract(texCoord0 * vec2(8.0, 4.0));
    vec2 margin = min(uv, 1.0 - uv);
    float width = max(fwidth(uv.x), fwidth(uv.y));
    float edge = 1.0 - smoothstep(0.012, 0.012 + width, min(margin.x, margin.y));
    float drift = (0.5 + 0.5 * sin(time + uv.x * 2.5 - uv.y * 1.8)) * CrystalStyle.y;
    vec3 tint = mix(color, min(color * 1.3 + 0.08, vec3(1.0)), drift * 0.55);
    vec3 surface = tint * (0.85 + edge * 0.3 * strength);
    float alpha = 0.018 + rim * 0.055 + edge * (0.34 + strength * 0.28);
    if (texCoord0.x >= 0.5) {
        float core = 1.0 - smoothstep(0.0, 0.65, length(uv - 0.5));
        surface = tint * (0.56 + core * 0.45 + facing * 0.12 + edge * 0.2 * strength);
        alpha = 0.94;
    }
    if (texCoord0.y >= 0.5 || CrystalStyle.z > 0.5) {
        if (tex.a < 0.1) discard;
        surface = tex.rgb * light * lightMapColor.rgb;
        alpha = tex.a;
    }
    vec4 result = vec4(surface, alpha) * vertexTint * ColorModulator;
    fragColor = apply_fog(result, sphericalVertexDistance, cylindricalVertexDistance,
            FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
