#version 150

in vec2 fragCoord;
in vec2 pixelCoord;
in vec2 rectSize;
in vec4 cornerCuts;
in vec4 fragColors[8];
in float fragThicknesses[8];
in float fragSmoothness;
in float guiScale;

out vec4 fragColor;

const float PI = 3.14159265359;
const float INV_SQRT2 = 0.7071068;

float chamferBoxSDF(vec2 p, vec2 b, vec4 c) {
    c.xy = (p.x > 0.0) ? c.yz : c.xw;
    c.x = (p.y > 0.0) ? c.y : c.x;

    vec2 q = abs(p) - b;
    float box = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0);
    float diag = (abs(p.x) + abs(p.y) - (b.x + b.y - c.x)) * INV_SQRT2;
    return max(box, diag);
}

float getPerimeterPosition(vec2 center, vec2 halfSize) {
    vec2 normCenter = center / max(halfSize, vec2(0.001));
    float angle = atan(normCenter.y, normCenter.x);
    float t = (angle + PI) / (2.0 * PI);
    return fract(t + 0.125);
}

vec4 getPerimeterColor(float t) {
    float segment = t * 8.0;
    int idx = int(floor(segment));
    float frac = fract(segment);

    int idx1 = idx % 8;
    int idx2 = (idx + 1) % 8;

    return mix(fragColors[idx1], fragColors[idx2], smoothstep(0.0, 1.0, frac));
}

float getPerimeterThickness(float t) {
    float segment = t * 8.0;
    int idx = int(floor(segment));
    float frac = fract(segment);

    int idx1 = idx % 8;
    int idx2 = (idx + 1) % 8;

    return mix(fragThicknesses[idx1], fragThicknesses[idx2], smoothstep(0.0, 1.0, frac));
}

void main() {
    vec2 halfSize = rectSize * 0.5;
    vec2 center = pixelCoord - halfSize;

    float maxCut = min(halfSize.x, halfSize.y);
    vec4 cuts = min(cornerCuts, vec4(maxCut));

    float dist = chamferBoxSDF(center, halfSize, cuts);

    float perimeterPos = getPerimeterPosition(center, halfSize);
    vec4 outlineColor = getPerimeterColor(perimeterPos);
    float thickness = getPerimeterThickness(perimeterPos);

    float pixelWidth = fwidth(dist);
    float smoothing = max(pixelWidth * fragSmoothness, 0.5 / guiScale);

    float outerEdge = smoothstep(-smoothing, smoothing, dist);
    float innerEdge = smoothstep(-smoothing, smoothing, dist + thickness);
    float outlineMask = innerEdge * (1.0 - outerEdge);

    if (outlineMask < 0.01) {
        discard;
    }

    fragColor = vec4(outlineColor.rgb, outlineColor.a * outlineMask);
}
