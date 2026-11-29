#version 410 core

in vec2 vUV;
in vec3 vPos;
in vec2 vSize;
out vec4 fragColor;

layout(std140) uniform WaterData {
    vec4 iColor;
    vec4 iPatternColor;
    vec4 iParams;
    vec4 iCamera;
};

#define TIME iParams.x

float plasmaField(vec3 p, float t) {
    float v = sin(p.x * 3.10 + t * 1.70);
    v += sin(p.z * 2.70 - t * 1.30);
    v += sin((p.x + p.z) * 2.10 + t * 0.90);
    v += sin(p.y * 2.40 - t * 1.10);
    v += sin(length(p.xz - vec2(0.5)) * 4.20 - t * 2.05);
    return v * 0.2;
}

vec3 plasmaRamp(vec3 cold, vec3 warm, float t) {
    float k = clamp(t * 0.5 + 0.5, 0.0, 1.0);
    vec3 body = mix(cold, warm, k * k);
    return mix(body, vec3(1.0), pow(k, 6.0) * 0.55);
}

void main() {
    vec3 baseColor = iColor.rgb;
    vec3 accentColor = iPatternColor.rgb;
    float freq = max(iPatternColor.w, 0.15);

    vec2 metric = vUV * vSize;
    vec2 toEdge = min(metric, vSize - metric);
    float edge = min(toEdge.x, toEdge.y);
    float aa = fwidth(edge) + 0.0008;

    vec3 world = vPos + iCamera.xyz;
    vec3 n = normalize(cross(dFdx(vPos), dFdy(vPos)));
    vec3 view = normalize(-vPos);
    float fres = pow(1.0 - abs(dot(n, view)), 2.4);

    vec3 field = world * freq;
    float core = plasmaField(field, TIME);
    float shell = plasmaField(field * 2.35 + vec3(11.3, 5.1, 7.7), TIME * 1.45);
    float mixField = core * 0.72 + shell * 0.28;

    float ridgeWidth = 0.055 + fwidth(mixField) * 1.4;
    float filament = 1.0 - smoothstep(0.0, ridgeWidth, abs(mixField));
    float filamentCore = 1.0 - smoothstep(0.0, ridgeWidth * 0.34, abs(mixField));
    float bloom = exp(-abs(mixField) * 7.5);
    float body = smoothstep(-0.55, 0.85, mixField);

    float lineW = max(0.007, aa * 1.15);
    float outline = 1.0 - smoothstep(lineW, lineW + aa, edge);

    float rim = exp(-edge * 13.0);
    float depthMask = smoothstep(0.012, 0.18, edge);

    float pulse = 0.84 + 0.16 * sin(TIME * 2.1);
    float jitter = 0.94 + 0.06 * sin(TIME * 11.0 + world.x * 5.0 - world.z * 4.0);

    vec3 cold = mix(baseColor, accentColor, 0.18);
    vec3 warm = mix(accentColor, baseColor, 0.22);
    vec3 plasma = plasmaRamp(cold, warm, mixField);
    vec3 hot = mix(accentColor, vec3(1.0), 0.62);
    vec3 edgeColor = mix(baseColor, accentColor, 0.44);

    vec3 rgb = vec3(0.0);
    rgb += baseColor * fres * 0.88;
    rgb += plasma * body * 0.44 * depthMask;
    rgb += plasma * bloom * 0.58 * depthMask;
    rgb += hot * filament * 1.90 * pulse * depthMask;
    rgb += vec3(1.0) * filamentCore * 1.40 * jitter * depthMask;
    rgb += mix(baseColor, vec3(1.0), 0.25) * rim * 0.58;
    rgb += edgeColor * outline * 2.40 * pulse;

    rgb = min(rgb, vec3(5.0));

    float a = iColor.w * (0.022
            + fres * 0.34
            + body * 0.21 * depthMask
            + bloom * 0.21 * depthMask
            + filament * 0.74 * depthMask
            + filamentCore * 0.35 * depthMask
            + rim * 0.25
            + outline * 0.95);

    fragColor = vec4(rgb, clamp(a, 0.0, 1.0));
}
