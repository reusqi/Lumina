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
    vec4 cinema;
    vec4 art;
    vec4 sun;
    mat4 toWorld;
    vec4 eye;
    vec4 mist[3];
    vec4 medium;
    vec4 bounds[32];
    uvec4 voxels[864];
    uvec4 detail[63];
};

vec3 positionAt(vec2 uv) {
    float depth = texture(DepthSampler, uv).r;
    #ifndef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    depth = depth * 2.0 - 1.0;
    #endif
    vec4 p = inverseProjection * vec4(uv * 2.0 - 1.0, depth, 1.0);
    return p.xyz / max(p.w, 0.000001);
}

vec3 safeInverse(vec3 v) {
    return mix(vec3(-1.0), vec3(1.0), greaterThanEqual(v, vec3(0.0))) / max(abs(v), vec3(0.000001));
}

vec2 interval(vec3 origin, vec3 inv, vec3 halfSize) {
    vec3 a = -origin * inv;
    vec3 b = abs(inv) * halfSize;
    vec3 lo = a - b;
    vec3 hi = a + b;
    return vec2(max(max(lo.x,lo.y),lo.z),min(min(hi.x,hi.y),hi.z));
}

bool blocked(ivec3 cell, vec3 start, vec3 inv, float limit) {
    ivec3 local = cell - ivec3(19);
    if (any(lessThan(local,ivec3(0))) || any(greaterThanEqual(local,ivec3(10)))) return true;
    int index = local.x+10*(local.y+10*local.z);
    uint mask = (detail[index>>4][(index>>2)&3] >> uint((index&3)*8)) & 255u;
    if (mask == 0u) return true;
    for (int i=0; i<8; i++) {
        if ((mask & (1u<<uint(i))) == 0u) continue;
        vec3 center = vec3(cell)+vec3(0.25)+0.5*vec3(i&1,(i>>1)&1,i>>2);
        vec2 hit = interval(start-center,inv,vec3(0.25));
        if (max(0.0,hit.x) < min(limit,hit.y)) return true;
    }
    return false;
}

float visibility(vec3 start, vec3 direction, float limit) {
    vec3 inv = safeInverse(direction);
    for (int k=0; k<int(medium.x); ++k) {
        vec2 hit = interval(start-bounds[k*2].xyz,inv,bounds[k*2+1].xyz);
        if (hit.x > 0.015 && hit.x < min(limit,hit.y)) return 0.0;
    }
    vec2 span = interval(start-vec3(24.0),inv,vec3(24.0));
    limit = min(limit,span.y);
    float t = max(0.0,span.x)+0.001;
    if (limit <= t) return 1.0;
    ivec3 cell = ivec3(floor(start+direction*t));
    ivec3 stride = ivec3(sign(direction));
    vec3 crossing = (vec3(cell)+step(vec3(0.0),direction)-start)*inv;
    for (int k=0; k<84; ++k) {
        if (any(lessThan(cell,ivec3(0))) || any(greaterThanEqual(cell,ivec3(48)))) break;
        int index = cell.x+48*(cell.y+48*cell.z);
        uint word = voxels[index>>7][(index>>5)&3];
        if ((word & (1u << uint(index&31))) != 0u && blocked(cell,start,inv,limit)) return 0.0;
        t = min(min(crossing.x,crossing.y),crossing.z);
        if (t >= limit) break;
        vec3 axis = step(crossing,vec3(t));
        cell += ivec3(axis)*stride;
        crossing += axis*abs(inv);
    }
    return 1.0;
}

float beamAt(int i, vec3 direction) {
    float angle = radians(cones[i/4][i%4]*0.5);
    if (angle <= 0.0) return 1.0;
    vec3 axis = offsets[i].xyz / max(length(offsets[i].xyz),0.0001);
    return smoothstep(cos(angle),cos(angle*(0.65-0.4*cinema.y)),dot(direction,axis));
}

float shadowAt(int i, vec3 p, vec3 direction, float distanceToLight) {
    if ((int(eye.w) & (1<<i)) == 0) return 1.0;
    return visibility(eye.xyz+mat3(toWorld)*p,mat3(toWorld)*direction,distanceToLight);
}

vec3 atmosphere(vec3 p, vec3 base) {
    if (medium.w == 0.0) return base;
    float depth = max(length(p),0.001);
    vec3 ray = p / depth;
    float jitter = fract(52.982 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    vec3 scatterLight = vec3(0.0);
    float optical = 0.0;
    int steps = int(medium.y);
    for (int i=0; i<int(lens.w); ++i) {
        float density = mist[i/4][i%4];
        if (density <= 0.0 || colors[i].w <= 0.0) continue;
        vec3 center = focus.xyz+offsets[i].xyz;
        float radius = offsets[i].w;
        float along = dot(ray,center);
        float chord = radius*radius-dot(center,center)+along*along;
        if (chord <= 0.0) continue;
        float nearT = max(0.0,along-sqrt(chord));
        float farT = min(depth,along+sqrt(chord));
        if (farT <= nearT) continue;
        float ds = (farT-nearT)/float(steps);
        float energy = 0.0;
        for (int j=0; j<steps; ++j) {
            float t = nearT+(float(j)+jitter)*ds;
            vec3 q = ray*t;
            vec3 delta = center-q;
            float d = max(length(delta),0.0001);
            vec3 dir = delta/d;
            float falloff = max(0.0,1.0-d/radius);
            float extinction = density*0.085*falloff*ds;
            optical += extinction;
            float cone = beamAt(i,dir);
            if (cone <= 0.0) continue;
            float phase = 0.91/pow(max(1.09-0.6*dot(ray,dir),0.49),1.5);
            energy += exp(-density*0.085*(t-nearT))*extinction*phase*falloff*cone*shadowAt(i,q,dir,d);
        }
        scatterLight += energy*colors[i].rgb*colors[i].w;
    }
    vec3 solar = vec3(mist[2].zw,0.0);
    if (medium.z > 0.0 && solar.y > 0.0) {
        vec3 worldRay = mat3(toWorld)*ray;
        vec2 span = interval(eye.xyz-vec3(24),safeInverse(worldRay),vec3(24));
        float a = max(span.x,0.0);
        float ds = max(min(depth,span.y)-a,0.0)/float(steps);
        float tau = 0.052*medium.z*ds;
        float light = 0.0;
        for (int j=0; j<steps && ds>0.0; ++j) {
            float u = float(j)+jitter;
            vec3 q = eye.xyz+worldRay*(a+u*ds);
            light += tau*exp(-tau*u)*visibility(q,solar,48.0);
        }
        optical += tau*float(steps);
        float phase = 0.75/pow(max(1.25-dot(worldRay,solar),0.25),1.5);
        scatterLight += light*min(phase,3.0)*mix(vec3(1,.5,.19),vec3(1,.96,.87),smoothstep(0.0,.6,solar.y));
    }
    return base*exp(-optical)+scatterLight;
}

vec3 illuminate(vec3 p, vec3 normal) {
    vec3 result = vec3(0.0);
    for (int i = 0; i < int(lens.w); ++i) {
        if (colors[i].w <= 0.0) continue;
        vec3 delta = focus.xyz + offsets[i].xyz - p;
        float distanceToLight = max(length(delta), 0.0001);
        float falloff = max(0.0, 1.0 - distanceToLight / offsets[i].w);
        vec3 direction = delta / distanceToLight;
        float cosine = dot(normal, direction);
        float wrap = cinema.y * 0.65;
        float diffuse = max(cosine+wrap, 0.0)/(1.0+wrap);
        diffuse *= 1.0 - 0.25*cinema.y;
        if (falloff <= 0.0 || diffuse <= 0.0) continue;
        float cone = beamAt(i,direction);
        if (cone <= 0.0) continue;
        cone *= shadowAt(i,p+normal*0.008,direction,distanceToLight);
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

vec3 surfaceNormal(vec3 center, vec2 pixel) {
    vec3 a = positionAt(texCoord + vec2(pixel.x, 0)) - center;
    vec3 b = center - positionAt(texCoord - vec2(pixel.x, 0));
    vec3 c = positionAt(texCoord + vec2(0, pixel.y)) - center;
    vec3 d = center - positionAt(texCoord - vec2(0, pixel.y));
    vec3 n = cross(abs(a.z) < abs(b.z) ? a : b, abs(c.z) < abs(d.z) ? c : d);
    return n / max(length(n), 0.00000001);
}

float luminance(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

vec3 scatter(vec3 base, float depth, vec2 size) {
    if (sun.z <= 0.0 || cinema.z <= 0.0) return base;
    vec2 delta = sun.xy - texCoord;
    float dist = length(delta * vec2(size.x/size.y, 1.0));
    float visible = smoothstep(0.0, 0.14, min(min(sun.x, sun.y), min(1.0-sun.x, 1.0-sun.y)));
    if (visible == 0.0 || dist > 1.25) return base;
    float noise = fract(52.982 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float beam = 0.0;
    for (int i = 0; i < 36; ++i) {
        float travel = (float(i)+noise)/36.0;
        vec2 uv = texCoord + travel*delta;
        float z = -positionAt(uv).z;
        beam += smoothstep(105.0, 210.0, z) * (1.0-travel*0.65);
    }
    float density = 1.0-exp(-depth*0.075);
    float intensity = cinema.z * visible * sun.z * density * beam/24.0 * exp(-dist*2.35);
    vec3 tint = mix(vec3(1.0,0.54,0.22), vec3(1.0,0.95,0.82), smoothstep(0.05,0.55,sun.w));
    return base + tint * intensity * (1.0-min(base,vec3(1.0))) * 1.45;
}

vec3 paint(vec3 color, vec2 pixel) {
    vec3 filtered = vec3(0.0);
    float total = 0.0;
    for (int i=0; i<4; ++i) {
        vec2 direction = vec2(i % 2 == 0 ? -1.0 : 1.0, i < 2 ? -1.0 : 1.0);
        vec3 mean = vec3(0.0);
        vec3 squares = vec3(0.0);
        for (int y=0; y<3; ++y) {
            for (int x=0; x<3; ++x) {
                vec2 uv = clamp(texCoord + vec2(x,y)*direction*pixel, 0.0, 1.0);
                vec3 sampleColor = texture(InSampler, uv).rgb;
                mean += sampleColor/9.0;
                squares += sampleColor*sampleColor/9.0;
            }
        }
        float variance = dot(abs(squares-mean*mean), vec3(1.0));
        float weight = 1.0/(0.0002 + variance*variance);
        filtered += mean * weight;
        total += weight;
    }
    vec3 pigment = max(vec3(0.0), grade(filtered/total));
    vec3 stroke = mix(color, pigment, 0.58);
    return mix(stroke, floor(stroke*10.0+0.5)/10.0, 0.65);
}

vec3 stylize(vec3 color, vec2 size) {
    int mode = int(art.x);
    if (mode == 0 || art.y == 0.0) return color;
    vec2 pixel = vec2(mix(0.8,3.5,art.z)/size.y);
    pixel.x *= size.y/size.x;
    vec3 result;
    float luma = clamp(luminance(color), 0.0, 1.0);
    if (mode == 1) {
        result = paint(color, pixel);
    } else if (mode == 2) {
        vec2 dx = vec2(pixel.x,0.0);
        vec2 dy = vec2(0.0,pixel.y);
        vec3 gx = texture(InSampler, texCoord+dx).rgb - texture(InSampler, texCoord-dx).rgb;
        vec3 gy = texture(InSampler, texCoord+dy).rgb - texture(InSampler, texCoord-dy).rgb;
        float ink = smoothstep(0.03,0.52,length(gx)+length(gy));
        float hatch = smoothstep(0.32,0.49,abs(fract((gl_FragCoord.x+gl_FragCoord.y)/(3.0+art.z*5.0))-0.5));
        float shade = (1.0-luma)*(0.32+0.42*hatch);
        result = mix(vec3(0.99,0.94,0.82),vec3(0.09,0.08,0.10),clamp(ink+shade,0.0,1.0));
    } else if (mode == 3) {
        vec2 grid = mat2(0.866,-0.5,0.5,0.866)*gl_FragCoord.xy/(3.0+art.z*9.0);
        float dotRadius = length(fract(grid)-0.5);
        float mask = smoothstep(0.46*(1.0-luma),0.46*(1.0-luma)+0.1,dotRadius);
        result = mix(vec3(0.06,0.045,0.11),floor(color*5.0+.5)/5.0,mask);
    } else {
        float value = smoothstep(0.03+art.z*0.22,0.98-art.z*0.22,luma);
        result = mix(vec3(0.025,0.028,0.048),vec3(1.0,0.98,0.91),value);
    }
    return mix(color, result, art.y);
}

void main() {
    vec3 p = positionAt(texCoord);
    vec4 source = texture(InSampler, texCoord);
    vec3 base = source.rgb;
    vec3 n = cross(dFdx(p), dFdy(p));
    n /= max(length(n), 0.00000001);
    vec2 size = vec2(textureSize(InSampler, 0));
    if (cinema.y > 0.0) n = surfaceNormal(p, 1.0/size);
    if (dot(n, p) > 0.0) n = -n;
    float error = max(abs(p.z - focus.z) - 0.85, 0.0);
    float radius = focus.w * smoothstep(0.0, 1.0, error / max(-p.z, 0.01));
    bool photo = lens.x >= 0.0;
    float depth = max(-p.z, 0.001);
    float defocus = abs(depth - lens.y) / depth;
    float pixels = size.x;
    if (photo) radius = min(mix(18.0, 28.0, cinema.x), pixels * lens.x * defocus * (1.0+1.4*cinema.x));
    float edge = length(fwidth(source.rgb));
    if (radius > 0.5 && (photo || focus.z < 0.0)) {
        vec2 stepSize = radius / vec2(textureSize(InSampler, 0));
        float weight = 1.0;
        bool bokeh = cinema.x > 0.0;
        if (bokeh) base *= base;
        int taps = photo ? (radius > 6.0 ? 64 : 32) : 20;
        if (bokeh) taps = radius > 9.0 ? 96 : (radius > 4.0 ? 64 : 32);
        for (int i = 0; i < taps; ++i) {
            float angle = float(i) * 2.399963;
            float r = sqrt((float(i)+0.5)/float(taps));
            vec2 uv = clamp(texCoord + vec2(cos(angle), sin(angle)) * r * stepSize, 0.0, 1.0);
            float sampleDepth = -positionAt(uv).z;
            float sampleWeight = smoothstep(0.85, 1.0, sampleDepth / depth);
            if (bokeh && depth > lens.y) {
                float farBlur = 1.0 - lens.y / max(sampleDepth, 0.001);
                sampleWeight = max(sampleWeight, smoothstep(0.5, 0.9, farBlur / max(defocus, 0.001)));
            }
            vec3 sampleColor = texture(InSampler, uv).rgb;
            if (bokeh) {
                float highlight = smoothstep(.68,.99,luminance(sampleColor));
                sampleWeight *= (1.0+cinema.x*(5.0*highlight+0.6*smoothstep(0.76,1.0,r)));
                sampleColor *= sampleColor;
            } else if (photo) {
                float brightness = max(sampleColor.r, max(sampleColor.g, sampleColor.b));
                sampleWeight *= 1.0 + 1.8 * smoothstep(0.75, 1.0, brightness);
            }
            base += sampleColor * sampleWeight;
            weight += sampleWeight;
        }
        base /= weight;
        if (bokeh) base = sqrt(max(base,vec3(0.0)));
    }
    base += (base + 0.19) * illuminate(p, n);
    if (effects.x > 0.0 || cinema.w > 0.0) {
        vec3 halo = glow(texCoord);
        base += halo * effects.x;
        base += cinema.w * halo * (1.0-min(base, vec3(1.0))) * vec3(1.2,1.0,0.94);
    }
    base = atmosphere(p,base);
    base = scatter(base, depth, size);
    if (effects.z > 0.0) {
        vec2 axis = texCoord - vec2(0.5);
        vec2 offset = axis * dot(axis, axis) * 0.012 * effects.z;
        base.r += texture(InSampler, clamp(texCoord + offset, 0.0, 1.0)).r - source.r;
        base.b += texture(InSampler, clamp(texCoord - offset, 0.0, 1.0)).b - source.b;
    }
    vec3 edited = stylize(grade(base), size);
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
