#version 150

struct RectInstance {
    vec4 rect;
    vec4 radii;
    vec4 params;
    vec4 colors[9];
};

layout(std140) uniform RectData {
    vec4 screen;
    RectInstance instances[84];
};

flat in int instanceIndex;
in vec2 fragCoord;
in vec2 pixelCoord;
in vec2 rectSize;

out vec4 fragColor;

float roundedBoxSDF(vec2 p, vec2 b, vec4 r) {
    r.xy = (p.x > 0.0) ? r.yz : r.xw;
    r.x = (p.y > 0.0) ? r.y : r.x;

    vec2 q = abs(p) - b + r.x;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r.x;
}

float smoothInterpolate(float t) {
    return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
}

vec4 sampleGradientAt(vec2 uv) {
    float x = smoothInterpolate(clamp(uv.x, 0.0, 1.0));
    float y = smoothInterpolate(clamp(uv.y, 0.0, 1.0));

    vec4 c0 = instances[instanceIndex].colors[0];
    vec4 c1 = instances[instanceIndex].colors[1];
    vec4 c2 = instances[instanceIndex].colors[2];
    vec4 c3 = instances[instanceIndex].colors[3];
    vec4 c4 = instances[instanceIndex].colors[4];
    vec4 c5 = instances[instanceIndex].colors[5];
    vec4 c6 = instances[instanceIndex].colors[6];
    vec4 c7 = instances[instanceIndex].colors[7];
    vec4 c8 = instances[instanceIndex].colors[8];

    vec4 top = mix(mix(c0, c1, x), mix(c1, c2, x), x);
    vec4 middle = mix(mix(c3, c4, x), mix(c4, c5, x), x);
    vec4 bottom = mix(mix(c6, c7, x), mix(c7, c8, x), x);

    return mix(mix(top, middle, y), mix(middle, bottom, y), y);
}

vec3 toSRGB(vec3 linear) {
    return pow(linear, vec3(1.0 / 2.2));
}

vec4 sampleGradient(vec2 uv, float innerBlur) {
    if (innerBlur <= 0.0) {
        vec4 c = sampleGradientAt(uv);
        return vec4(toSRGB(c.rgb), c.a);
    }

    float blur = innerBlur * 0.01;
    float blur2 = blur * 2.0;

    vec4 sum = sampleGradientAt(uv) * 4.0;

    sum += sampleGradientAt(uv + vec2(-blur, 0.0)) * 2.0;
    sum += sampleGradientAt(uv + vec2(blur, 0.0)) * 2.0;
    sum += sampleGradientAt(uv + vec2(0.0, -blur)) * 2.0;
    sum += sampleGradientAt(uv + vec2(0.0, blur)) * 2.0;

    sum += sampleGradientAt(uv + vec2(-blur, -blur));
    sum += sampleGradientAt(uv + vec2(blur, -blur));
    sum += sampleGradientAt(uv + vec2(-blur, blur));
    sum += sampleGradientAt(uv + vec2(blur, blur));

    sum += sampleGradientAt(uv + vec2(-blur2, 0.0)) * 0.5;
    sum += sampleGradientAt(uv + vec2(blur2, 0.0)) * 0.5;
    sum += sampleGradientAt(uv + vec2(0.0, -blur2)) * 0.5;
    sum += sampleGradientAt(uv + vec2(0.0, blur2)) * 0.5;

    vec4 c = sum / 18.0;
    return vec4(toSRGB(c.rgb), c.a);
}

void main() {
    vec2 halfSize = rectSize * 0.5;
    vec2 center = pixelCoord - halfSize;

    float maxRadius = min(halfSize.x, halfSize.y);
    vec4 radii = min(instances[instanceIndex].radii, vec4(maxRadius));

    float dist = roundedBoxSDF(center, halfSize, radii);

    float feather = instances[instanceIndex].params.z;
    float smoothing = max(max(length(vec2(dFdx(dist), dFdy(dist))) * 0.5, 0.5 / instances[instanceIndex].params.y), feather);
    float alpha = 1.0 - smoothstep(-smoothing, smoothing, dist);

    if (alpha < 0.004) {
        discard;
    }

    vec4 color = sampleGradient(fragCoord, instances[instanceIndex].params.x);
    fragColor = vec4(color.rgb, color.a * alpha);
}
