#version 150

in vec2 texCoord;
in float blurRadius;
in vec2 texelSize;

out vec4 fragColor;

uniform sampler2D Sampler0;

void main() {
    float sigma = max(blurRadius * 0.5, 0.1);
    float twoSigma2 = 2.0 * sigma * sigma;
    float stepSize = 1.0;
    if (blurRadius > 7.0) {
        stepSize = 3.0;
    } else if (blurRadius > 3.0) {
        stepSize = 2.0;
    }
    int samples = clamp(int(ceil(blurRadius / stepSize)), 1, 6);
    vec4 col = vec4(0.0);
    float total = 0.0;
    for (int x = -samples; x <= samples; x++) {
        float fx = float(x) * stepSize;
        float weight = exp(-(fx * fx) / twoSigma2);
        vec2 sampleUV = clamp(texCoord + fx * texelSize, vec2(0.001), vec2(0.999));
        col += texture(Sampler0, sampleUV) * weight;
        total += weight;
    }
    fragColor = col / total;
}
