#version 150

const int MAX_INSTANCES = 78;

struct OutlineInstance {
    vec4 rect;
    vec4 radii;
    vec4 params;
    vec4 thickA;
    vec4 thickB;
    vec4 colors[8];
};

layout(std140) uniform OutlineData {
    vec4 screen;
    OutlineInstance instances[MAX_INSTANCES];
};

flat in int instanceId;
in vec2 pixelCoord;
in vec2 rectSize;
in vec4 cornerRadii;
in float fragSmoothness;
in float guiScale;

out vec4 fragColor;

const float PI = 3.14159265359;

float roundedBoxSDF(vec2 p, vec2 b, vec4 r) {
    r.xy = (p.x > 0.0) ? r.yz : r.xw;
    r.x = (p.y > 0.0) ? r.y : r.x;

    vec2 q = abs(p) - b + r.x;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r.x;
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

    return mix(instances[instanceId].colors[idx1],
               instances[instanceId].colors[idx2],
               smoothstep(0.0, 1.0, frac));
}

float thicknessAt(int idx) {
    vec4 thickA = instances[instanceId].thickA;
    vec4 thickB = instances[instanceId].thickB;
    if (idx == 0) return thickA.x;
    if (idx == 1) return thickA.y;
    if (idx == 2) return thickA.z;
    if (idx == 3) return thickA.w;
    if (idx == 4) return thickB.x;
    if (idx == 5) return thickB.y;
    if (idx == 6) return thickB.z;
    return thickB.w;
}

float getPerimeterThickness(float t) {
    float segment = t * 8.0;
    int idx = int(floor(segment));
    float frac = fract(segment);

    int idx1 = idx % 8;
    int idx2 = (idx + 1) % 8;

    return mix(thicknessAt(idx1), thicknessAt(idx2), smoothstep(0.0, 1.0, frac));
}

void main() {
    vec2 halfSize = rectSize * 0.5;
    vec2 center = pixelCoord - halfSize;

    float maxRadius = min(halfSize.x, halfSize.y);
    vec4 radii = min(cornerRadii, vec4(maxRadius));

    float dist = roundedBoxSDF(center, halfSize, radii);

    float perimeterPos = getPerimeterPosition(center, halfSize);
    vec4 outlineColor = getPerimeterColor(perimeterPos);
    float thickness = getPerimeterThickness(perimeterPos);

    float pixelWidth = length(vec2(dFdx(dist), dFdy(dist)));
    float smoothing = max(pixelWidth * fragSmoothness * 0.5, 0.5 / guiScale);

    float outerEdge = smoothstep(-smoothing, smoothing, dist);
    float innerEdge = smoothstep(-smoothing, smoothing, dist + thickness);
    float outlineMask = max(0.0, innerEdge - outerEdge);

    if (outlineMask < 0.01) {
        discard;
    }

    fragColor = vec4(outlineColor.rgb, outlineColor.a * outlineMask);
}
