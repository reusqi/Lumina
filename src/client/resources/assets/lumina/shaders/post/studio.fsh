#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D DepthSampler;
layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;
layout(std140) uniform LuminaStudio {
    mat4 inverseViewProjection;
    vec4 light;
    vec4 tint;
    vec4 lens;
};

vec4 positionAt(vec2 uv) {
    float depth = texture(DepthSampler, uv).r;
    #ifndef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    depth = depth * 2.0 - 1.0;
    #endif
    vec4 p = inverseViewProjection * vec4(uv * 2.0 - 1.0, depth, 1.0);
    return vec4(p.xyz, 1.0) / max(p.w, 0.000001);
}

void main() {
    vec4 position = positionAt(texCoord);
    vec4 base = texture(InSampler, texCoord);
    vec3 normal = normalize(cross(dFdx(position.xyz), dFdy(position.xyz)));
    // Keep a player-sized band around the focal plane sharp.
    float error = max(abs(position.w - lens.x) - 0.75, 0.0);
    float radius = lens.y * smoothstep(0.0, 1.0, error / max(position.w, 0.01));
    if (radius > 0.5) {
        vec2 stepSize = radius / vec2(textureSize(InSampler, 0));
        float weight = 1.0;
        for (int i = 0; i < 20; ++i) {
            float angle = float(i) * 2.399963;
            vec2 uv = texCoord + vec2(cos(angle), sin(angle)) * sqrt((float(i)+0.5)/20.0) * stepSize;
            float sampleDepth = positionAt(uv).w;
            float sampleWeight = smoothstep(0.85, 1.0, sampleDepth / position.w);
            base += texture(InSampler, uv) * sampleWeight;
            weight += sampleWeight;
        }
        base /= weight;
    }
    vec3 delta = light.xyz - position.xyz;
    float falloff = max(0.0, 1.0 - length(delta) / light.w);
    if (falloff > 0.0 && tint.a > 0.0) {
        if (dot(normal, position.xyz) > 0.0) normal = -normal;
        float diffuse = max(dot(normal, normalize(delta)), 0.0);
        base.rgb += (base.rgb + 0.12) * tint.rgb * tint.a * falloff * falloff * diffuse;
    }
    fragColor = base;
}

