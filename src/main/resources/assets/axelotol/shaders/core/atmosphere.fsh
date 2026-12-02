#version 150

in vec2 texCoord;
in vec2 texelSize;
in vec2 viewCoord;

out vec4 fragColor;

#ifndef SKY_ONLY
uniform sampler2D SceneSampler;
#endif
uniform sampler2D DepthSampler;

layout(std140) uniform AtmosphereData {
    vec4 resolution;
    vec4 tint;
    vec4 params;
    vec4 uForward;
    vec4 uRight;
    vec4 uUp;
    vec4 wetData; // x = wetIntensity, y = wetPuddles, z = wetRipples, w = atmoGlow
    vec4 wetTint; // rgb = wet reflection tint, a = saturation
    vec4 uCamPos; // xyz = wrapped world camera pos
};

float hash31(vec3 p) {
    uvec3 cell = uvec3(ivec3(p));
    uint h = cell.x * 0x8da6b343u ^ cell.y * 0xd8163841u ^ cell.z * 0xcb1ab31fu;
    h = (h ^ (h >> 16u)) * 0x7feb352du;
    h = (h ^ (h >> 15u)) * 0x846ca68bu;
    return float((h ^ (h >> 16u)) >> 8u) / 16777216.0;
}

float hash21(vec2 p) {
    return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453123);
}

float noise3(vec3 p) {
    vec3 c = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = mix(mix(hash31(c), hash31(c + vec3(1.0, 0.0, 0.0)), f.x), mix(hash31(c + vec3(0.0, 1.0, 0.0)), hash31(c + vec3(1.0, 1.0, 0.0)), f.x), f.y);
    float b = mix(mix(hash31(c + vec3(0.0, 0.0, 1.0)), hash31(c + vec3(1.0, 0.0, 1.0)), f.x), mix(hash31(c + vec3(0.0, 1.0, 1.0)), hash31(c + vec3(1.0, 1.0, 1.0)), f.x), f.y);
    return mix(a, b, f.z);
}

float fbm3(vec3 p) {
    float v = 0.0;
    float w = 0.52;
    for (int i = 0; i < 5; i++) {
        v += noise3(p) * w;
        p = p * 2.03 + vec3(13.1, 7.7, 5.3);
        w *= 0.49;
    }
    return v;
}

vec3 worldRay() {
    float spread = tan(max(uForward.w * 0.5, 0.01));
    float aspect = resolution.x / max(resolution.y, 1.0);
    vec2 s = viewCoord;
    return normalize(uForward.xyz + uRight.xyz * s.x * spread * aspect + uUp.xyz * s.y * spread);
}

float stars(vec3 d, float amount, float t) {
    vec3 p = d * 120.0;
    vec3 id = floor(p);
    float h = hash31(id);
    float r = length(fract(p) - 0.5);
    float aa = max(length(fwidth(p)) * 0.5, 0.015);
    float radius = 0.12 + h * 0.1;
    float twinkle = 0.88 + 0.12 * sin(t * (0.4 + h) + h * 40.0);
    float point = 1.0 - smoothstep(radius - aa, radius + aa, r);
    return step(1.0 - amount, h) * point * min(1.0, radius / aa) * twinkle;
}

vec3 aurora(vec3 d, vec3 base, float t) {
    float az = atan(d.z, d.x);
    float h = clamp(d.y, 0.0, 1.0);
    vec3 col = mix(vec3(0.025, 0.045, 0.09), vec3(0.004, 0.009, 0.028), h);
    col += vec3(0.8, 0.88, 1.0) * stars(d, 0.022, t);
    float detail = noise3(vec3(d.xz * 85.0, t * 0.035));
    for (int i = 0; i < 3; i++) {
        float fi = float(i);
        float drift = t * 0.06 + fi * 2.1;
        float fold = sin(az * 3.0 + drift) * 0.075 + sin(az * 7.0 - drift * 0.6) * 0.025;
        float edge = 0.1 + fi * 0.14 + fold;
        float rise = max(h - edge, 0.0);
        float curtain = smoothstep(edge - 0.015, edge + 0.025, h) * exp(-rise * (8.0 + fi * 2.0));
        float rays = 0.35 + 0.65 * detail;
        vec3 low = mix(vec3(0.14, 0.85, 0.43), base, 0.25 + fi * 0.12);
        vec3 c = mix(low, vec3(0.38, 0.15, 0.62), smoothstep(0.02, 0.32, rise));
        col += c * curtain * rays * smoothstep(0.0, 0.08, h) * 0.85;
    }
    return col;
}

vec3 galaxy(vec3 d, vec3 base, float t) {
    vec3 axis = normalize(vec3(0.35, 0.8, 0.5));
    float band = exp(-pow(dot(d, axis) * 3.6, 2.0));
    float cloud = fbm3(d * 3.2 + vec3(t * 0.01, 0.0, t * 0.008));
    float dust = fbm3(d * 7.0 - vec3(0.0, t * 0.012, 0.0));
    vec3 deep = vec3(0.01, 0.012, 0.04);
    vec3 glow = mix(vec3(0.35, 0.2, 0.7), base, 0.5);
    vec3 col = deep + glow * band * cloud * 0.9;
    col *= 1.0 - 0.55 * smoothstep(0.5, 0.75, dust) * band;
    col += vec3(1.0, 0.85, 0.7) * pow(band, 5.0) * cloud * 0.25;
    col += vec3(0.85, 0.9, 1.0) * stars(d, 0.012 + band * 0.05, t) * (0.7 + band);
    return col;
}

vec3 synthwave(vec3 d, vec3 base, float t) {
    vec3 sunDir = normalize(vec3(0.0, 0.14, 1.0));
    float h = max(d.y, 0.0);
    vec3 top = vec3(0.04, 0.0, 0.14);
    vec3 mid = mix(vec3(0.55, 0.05, 0.55), base, 0.35);
    vec3 low = vec3(1.0, 0.35, 0.3);
    vec3 col = mix(low, mid, smoothstep(0.0, 0.18, h));
    col = mix(col, top, smoothstep(0.12, 0.7, h));
    float ang = acos(clamp(dot(d, sunDir), -1.0, 1.0));
    float rel = d.y - sunDir.y;
    float slits = rel < 0.0 ? smoothstep(0.35, 0.55, fract(rel * 70.0)) : 1.0;
    float disc = (1.0 - smoothstep(0.19, 0.2, ang)) * slits;
    vec3 sunColor = mix(vec3(1.0, 0.85, 0.25), vec3(1.0, 0.2, 0.55), clamp(0.5 - rel * 3.0, 0.0, 1.0));
    col = mix(col, sunColor, disc);
    col += vec3(1.0, 0.3, 0.6) * exp(-ang * 4.0) * 0.35;
    col += vec3(0.9) * stars(d, 0.006, t) * smoothstep(0.25, 0.6, h);
    return col;
}

vec3 eclipse(vec3 d, vec3 base, float t) {
    vec3 sunDir = normalize(vec3(0.25, 0.55, 0.8));
    float ang = acos(clamp(dot(d, sunDir), -1.0, 1.0));
    float rays = 0.6 + 0.8 * fbm3(d * 9.0 + vec3(0.0, t * 0.06, 0.0));
    float corona = exp(-max(ang - 0.11, 0.0) * 13.0) * rays;
    float ring = (1.0 - smoothstep(0.11, 0.125, ang)) * smoothstep(0.095, 0.11, ang);
    vec3 col = vec3(0.004, 0.005, 0.014);
    col += mix(vec3(1.0, 0.75, 0.45), base, 0.35) * corona * 0.85;
    col += vec3(1.0, 0.95, 0.85) * ring * 1.6;
    col += vec3(0.9, 0.95, 1.0) * stars(d, 0.01, t) * (1.0 - clamp(corona * 1.8, 0.0, 1.0));
    col *= smoothstep(0.1, 0.108, ang) * 0.97 + 0.03;
    return col;
}

vec3 clouds(vec3 d, vec3 base, float t) {
    float h = max(d.y, 0.0);
    vec3 horizon = vec3(0.7, 0.79, 0.88);
    vec3 zenith = mix(vec3(0.12, 0.3, 0.58), base, 0.3);
    vec3 col = mix(horizon, zenith, smoothstep(0.0, 0.55, h));
    vec2 p = d.xz / (h + 0.12) * 1.7 + vec2(t * 0.008, t * 0.004);
    float c = fbm3(vec3(p, 0.6));
    float density = smoothstep(0.43, 0.7, c);
    float shade = clamp((c - fbm3(vec3(p + vec2(0.12, 0.08), 0.6))) * 4.0 + 0.65, 0.0, 1.0);
    vec3 lit = mix(vec3(0.34, 0.43, 0.58), vec3(1.0, 0.96, 0.87), shade);
    float fade = smoothstep(0.0, 0.12, h);
    col = mix(col, lit, density * fade);
    float sun = max(dot(d, normalize(vec3(-0.4, 0.35, 0.7))), 0.0);
    col += vec3(1.0, 0.82, 0.58) * pow(sun, 40.0) * 0.18 * (1.0 - density);
    return col;
}

#ifndef SKY_ONLY
vec3 sampleBlur(vec2 uv, float radius) {
    vec2 s = texelSize * radius;
    vec3 c = texture(SceneSampler, uv).rgb * 0.2;
    c += texture(SceneSampler, clamp(uv + vec2(s.x, 0.0), vec2(0.0), vec2(1.0))).rgb * 0.15;
    c += texture(SceneSampler, clamp(uv - vec2(s.x, 0.0), vec2(0.0), vec2(1.0))).rgb * 0.15;
    c += texture(SceneSampler, clamp(uv + vec2(0.0, s.y), vec2(0.0), vec2(1.0))).rgb * 0.15;
    c += texture(SceneSampler, clamp(uv - vec2(0.0, s.y), vec2(0.0), vec2(1.0))).rgb * 0.15;
    vec2 g = s * 0.70710678;
    c += texture(SceneSampler, clamp(uv + g, vec2(0.0), vec2(1.0))).rgb * 0.05;
    c += texture(SceneSampler, clamp(uv - g, vec2(0.0), vec2(1.0))).rgb * 0.05;
    c += texture(SceneSampler, clamp(uv + vec2(g.x, -g.y), vec2(0.0), vec2(1.0))).rgb * 0.05;
    c += texture(SceneSampler, clamp(uv + vec2(-g.x, g.y), vec2(0.0), vec2(1.0))).rgb * 0.05;
    return c;
}
#endif

bool flagOn(float flags, float bit) {
    return mod(floor(flags / bit), 2.0) >= 0.5;
}

void main() {
#ifdef SKY_ONLY
    float depth = texture(DepthSampler, texCoord).r;
    if (depth < 0.9999999) discard;
    vec3 d = worldRay();
    float alpha = clamp(tint.a, 0.0, 1.0) * smoothstep(-0.06, 0.1, d.y);
    if (alpha <= 0.0) discard;
    float t = resolution.z * max(params.z, 0.05);
    vec3 color;
    if (params.x < 0.5) color = aurora(d, tint.rgb, t);
    else if (params.x < 1.5) color = galaxy(d, tint.rgb, t);
    else if (params.x < 2.5) color = synthwave(d, tint.rgb, t);
    else if (params.x < 3.5) color = eclipse(d, tint.rgb, t);
    else color = clouds(d, tint.rgb, t);
    color += (hash21(gl_FragCoord.xy) - 0.5) * (1.0 / 255.0);
    fragColor = vec4(clamp(color, 0.0, 1.0), alpha);
#else
    vec3 source = texture(SceneSampler, texCoord).rgb;
    float flags = uUp.w;
    float strength = clamp(tint.a, 0.0, 1.0);
    float style = params.x;
    float t = resolution.z * max(params.z, 0.05);
    vec3 color = source;
    bool skyEnabled = style >= 0.0 && strength > 0.0;
    float sky = skyEnabled ? step(0.9999999, texture(DepthSampler, texCoord).r) : 0.0;
    bool customSky = skyEnabled && sky > 0.0;

    if (customSky) {
        vec3 d = worldRay();
        vec3 result;
        if (style < 0.5) result = aurora(d, tint.rgb, t);
        else if (style < 1.5) result = galaxy(d, tint.rgb, t);
        else if (style < 2.5) result = synthwave(d, tint.rgb, t);
        else if (style < 3.5) result = eclipse(d, tint.rgb, t);
        else result = clouds(d, tint.rgb, t);
        color = mix(source, result, sky * strength * smoothstep(-0.06, 0.1, d.y));
    }

    if (flagOn(flags, 1.0) && !customSky) {
        float amount = smoothstep(0.17, 0.38, params.w);
        if (amount > 0.002) {
            float blurAmt = 0.03 * amount;
            vec3 acc = vec3(0.0);
            for (int i = 0; i < 8; i++) {
                float scale = 1.0 - blurAmt * (float(i) / 7.0);
                acc += texture(SceneSampler, (texCoord - 0.5) * scale + 0.5).rgb;
            }
            vec2 c = texCoord - 0.5;
            color = mix(color, acc / 8.0, smoothstep(0.05, 0.28, dot(c, c)) * amount);
        }
    }
    if (flagOn(flags, 2.0) && !customSky) {
        float hp = uRight.w;
        if (hp <= 6.5) {
            float pulse = sin(resolution.z * 6.5 * (6.5 / max(hp, 1.0))) * 0.5 + 0.5;
            vec2 dist = texCoord - 0.5;
            vec2 shift = (dist / max(length(dist), 1e-5)) * (0.008 * pulse * (1.0 - hp / 6.5));
            color.r = texture(SceneSampler, clamp(texCoord + shift, vec2(0.0), vec2(1.0))).r;
            color.b = texture(SceneSampler, clamp(texCoord - shift, vec2(0.0), vec2(1.0))).b;
        }
    }
    if (flagOn(flags, 4.0)) {
        vec3 b = sampleBlur(texCoord, 2.5);
        color += b * smoothstep(0.72, 0.95, dot(b, vec3(0.2126, 0.7152, 0.0722))) * 0.35;
    }

    if (flagOn(flags, 8.0) && wetData.x > 0.01 && sky < 0.5) {
        float depthVal = texture(DepthSampler, texCoord).r;
        float zNear = 0.05;
        float zFar = 384.0;
        float linearDist = (zNear * zFar) / max(zFar - depthVal * (zFar - zNear), 0.0001);
        if (linearDist < 90.0 && linearDist > 0.6) {
            vec3 ray = worldRay();
            vec3 relPos = ray * linearDist;
            vec3 nrm = normalize(cross(dFdx(relPos), dFdy(relPos)));
            float upMask = smoothstep(0.68, 0.92, abs(nrm.y));
            float distFade = 1.0 - smoothstep(38.0, 90.0, linearDist);
            if (upMask > 0.01 && distFade > 0.01) {
                vec2 worldXZ = relPos.xz + uCamPos.xz;
                float pNoise = fbm3(vec3(worldXZ * 0.24, 2.3));
                float puddle = smoothstep(0.62 - wetData.y * 0.34, 0.78 - wetData.y * 0.26, pNoise);
                float wet = clamp(wetData.x, 0.0, 1.0) * upMask * distFade;

                // Realistic wet-material darkening (richer contrast instead of flat grey)
                vec3 wetAlbedo = pow(max(color, vec3(0.0001)), vec3(1.0 + 0.26 * wet * (0.35 + 0.65 * puddle)));
                wetAlbedo *= 1.0 - wet * (0.08 + 0.14 * puddle);
                color = mix(color, wetAlbedo, wet);

                // Animated rain ripples inside puddles
                vec2 rippleGrad = vec2(0.0);
                float rippleRing = 0.0;
                if (wetData.z > 0.5 && puddle > 0.15) {
                    vec2 rUv = worldXZ * 1.35;
                    vec2 cell = floor(rUv);
                    vec2 fuv = fract(rUv) - 0.5;
                    float h = hash21(cell);
                    float phase = fract(resolution.z * (0.55 + h * 0.35) + h * 17.0);
                    float dCell = length(fuv);
                    float rad = dCell - phase * 0.46;
                    rippleRing = exp(-abs(rad) * 34.0) * (1.0 - phase) * step(0.42, h);
                    rippleGrad = (fuv / max(dCell, 0.001)) * rippleRing;
                }

                // Planar screen-space reflection of the real Minecraft sky & world above
                float vFlip = params.y > 0.5 ? 1.0 : -1.0;
                float camPitchLift = clamp(-ray.y * 0.55, 0.04, 0.42);
                vec2 reflUv = vec2(
                        texCoord.x + rippleGrad.x * 0.016,
                        texCoord.y - vFlip * (camPitchLift + rippleGrad.y * 0.016)
                );
                reflUv = clamp(reflUv, vec2(0.005), vec2(0.995));
                vec3 ssrColor = texture(SceneSampler, reflUv).rgb;

                // Subtle sky/tint sheen + Schlick Fresnel
                float ndotv = max(dot(-ray, vec3(0.0, 1.0, 0.0)), 0.0);
                float fresnel = 0.04 + 0.96 * pow(1.0 - ndotv, 3.5);
                vec3 reflColor = mix(ssrColor, ssrColor * mix(vec3(1.0), wetTint.rgb, 0.35), 0.5);

                float reflAmount = (0.08 + 0.68 * puddle) * fresnel * wet;
                color = mix(color, reflColor, clamp(reflAmount, 0.0, 0.72));
                color += mix(vec3(0.85, 0.92, 1.0), wetTint.rgb, 0.45) * rippleRing * 0.22 * wet * puddle;
            }
        }
    }

    if (wetData.w > 0.01) {
        vec3 d = worldRay();
        float horizon = exp(-abs(d.y) * 5.5);
        color += mix(tint.rgb, wetTint.rgb, 0.3) * horizon * wetData.w * 0.18;
    }

    float sat = wetTint.a;
    if (abs(sat - 1.0) > 0.01) {
        float luma = dot(color, vec3(0.2126, 0.7152, 0.0722));
        color = mix(vec3(luma), color, sat);
    }

    color += (hash21(gl_FragCoord.xy) - 0.5) * (1.0 / 255.0);
    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
#endif
}
