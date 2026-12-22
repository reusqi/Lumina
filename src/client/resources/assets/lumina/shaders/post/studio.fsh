#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D DepthSampler;
layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;
layout(std140) uniform LuminaStudio {
    mat4 inverseProjection;
    vec4 focus;
    vec4 balance;
    vec4 tones;
    vec4 finish;
    vec4 offsets[10];
    vec4 colors[10];
    vec4 cones[3];
    vec4 lens;
    vec4 effects;
};

vec3 positionAt(vec2 uv) {
    float depth = texture(DepthSampler, uv).r;
    #ifndef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    depth = depth * 2.0 - 1.0;
    #endif
    vec4 p = inverseProjection * vec4(uv * 2.0 - 1.0, depth, 1.0);
    return p.xyz / max(p.w, 0.000001);
}

vec3 illuminate(vec3 p, vec3 normal) {
    vec3 result = vec3(0.0);
    for (int i = 0; i < int(lens.w); ++i) {
        if (colors[i].w <= 0.0) continue;
        vec3 delta = focus.xyz + offsets[i].xyz - p;
        float distanceToLight = max(length(delta), 0.0001);
        float falloff = max(0.0, 1.0 - distanceToLight / offsets[i].w);
        vec3 direction = delta / distanceToLight;
        float diffuse = max(dot(normal, direction), 0.0);
        float cone = 1.0;
        if (cones[i / 4][i % 4] > 0.0) {
            float angle = radians(cones[i / 4][i % 4] * 0.5);
            vec3 axis = offsets[i].xyz / max(length(offsets[i].xyz), 0.0001);
            cone = smoothstep(cos(angle), cos(angle * 0.65), dot(direction, axis));
        }
        result += colors[i].rgb * colors[i].w * falloff * falloff * diffuse * cone;
    }
    return result;
}

vec3 grade(vec3 c) {
    c *= exp2(balance.x * 0.5);
    c *= vec3(1.0 + balance.y * 0.24 + balance.z * 0.09,
              1.0 - balance.z * 0.18, 1.0 - balance.y * 0.30 + balance.z * 0.09);
    const vec3 weights = vec3(0.2126, 0.7152, 0.0722);
    float luma = clamp(dot(c, weights), 0.0, 1.0);
    float shadows = 1.0 - smoothstep(0.08, 0.56, luma);
    float highlights = smoothstep(0.46, 1.0, luma);
    c += 0.42 * (shadows * tones.y + highlights * tones.z);
    c += finish.z * (vec3(-0.08, 0.035, 0.09) * shadows + vec3(0.16, 0.032, -0.14) * highlights);
    c = (c - 0.42) * balance.w + 0.42;
    c = mix(vec3(dot(c, weights)), c, tones.x);
    c = mix(max(c, vec3(0.0)), vec3(0.58), tones.w);
    vec2 uv = texCoord * 2.0 - 1.0;
    c *= 1.0 - finish.y * smoothstep(0.12, 1.9, dot(uv, uv));
    vec3 shoulder = max(c - 0.88, vec3(0.0));
    return min(c, vec3(0.88)) + 0.12 * (1.0 - exp(-shoulder / 0.12));
}

vec3 glow(vec2 uv) {
    vec2 pixel = 1.0 / vec2(textureSize(InSampler, 0));
    vec3 light = vec3(0.0);
    for (int i = 0; i < 16; ++i) {
        float angle = float(i) * 2.399963;
        vec2 delta = vec2(cos(angle), sin(angle)) * (1.5 + float(i)) * pixel;
        vec3 sampleColor = texture(InSampler, clamp(uv + delta, 0.0, 1.0)).rgb;
        light += sampleColor * smoothstep(0.6, 0.98, max(sampleColor.r, max(sampleColor.g, sampleColor.b)));
    }
    return light * (0.65 / 16.0);
}

void main() {
    vec3 p = positionAt(texCoord);
    vec4 source = texture(InSampler, texCoord);
    vec3 base = source.rgb;
    vec3 n = cross(dFdx(p), dFdy(p));
    n /= max(length(n), 0.00000001);
    if (dot(n, p) > 0.0) n = -n;
    float error = max(abs(p.z - focus.z) - 0.85, 0.0);
    float radius = focus.w * smoothstep(0.0, 1.0, error / max(-p.z, 0.01));
    bool photo = lens.x >= 0.0;
    float depth = max(-p.z, 0.001);
    float defocus = abs(depth - lens.y) / depth;
    float pixels = float(textureSize(InSampler, 0).x);
    if (photo) radius = min(18.0, pixels * lens.x * defocus);
    float edge = length(fwidth(source.rgb));
    if (radius > 0.5 && (photo || focus.z < 0.0)) {
        vec2 stepSize = radius / vec2(textureSize(InSampler, 0));
        float weight = 1.0;
        int taps = photo ? (radius > 6.0 ? 64 : 32) : 20;
        for (int i = 0; i < taps; ++i) {
            float angle = float(i) * 2.399963;
            vec2 uv = clamp(texCoord + vec2(cos(angle), sin(angle)) * sqrt((float(i)+0.5)/float(taps)) * stepSize, 0.0, 1.0);
            float sampleWeight = smoothstep(0.85, 1.0, positionAt(uv).z / min(-0.001, p.z));
            vec3 sampleColor = texture(InSampler, uv).rgb;
            if (photo) {
                float brightness = max(sampleColor.r, max(sampleColor.g, sampleColor.b));
                sampleWeight *= 1.0 + 1.8 * smoothstep(0.75, 1.0, brightness);
            }
            base += sampleColor * sampleWeight;
            weight += sampleWeight;
        }
        base /= weight;
    }
    base += (base + 0.19) * illuminate(p, n);
    if (effects.x > 0.0) base += glow(texCoord) * effects.x;
    if (effects.z > 0.0) {
        vec2 axis = texCoord - vec2(0.5);
        vec2 offset = axis * dot(axis, axis) * 0.012 * effects.z;
        base.r += texture(InSampler, clamp(texCoord + offset, 0.0, 1.0)).r - source.r;
        base.b += texture(InSampler, clamp(texCoord - offset, 0.0, 1.0)).b - source.b;
    }
    vec3 edited = grade(base);
    if (effects.y > 0.0) {
        float noise = fract(52.982 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
        edited += (noise - 0.5) * 0.12 * effects.y;
    }
    vec3 finalColor = mix(source.rgb, edited, finish.x);
    if (lens.z > 0.5 && defocus < 0.1 && radius < 1.2) {
        finalColor = mix(finalColor, vec3(0.1, 1.0, 0.55), smoothstep(0.06, 0.25, edge));
    }
    if (texCoord.x < effects.w) finalColor = source.rgb;
    fragColor = vec4(finalColor, source.a);
}
