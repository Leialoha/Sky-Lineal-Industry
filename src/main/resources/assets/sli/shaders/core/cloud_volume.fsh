#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:globals.glsl>
#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:oit.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec3 worldPos;
layout(location = 1) flat in vec3 fieldOrigin;
layout(location = 2) flat in float brightness;
layout(location = 3) flat in float storm;
layout(location = 4) flat in float motion;
layout(location = 5) flat in float formation;
layout(location = 6) flat in vec3 eye;

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

const float STEP = 1.0 / 3.0;
const float PER_BLOCK = 3.0;
const float MAX_DENSITY = 2.0;
const int ORIGIN_BIAS = 32768;
const int MAX_STEPS = 64;
const float MIN_STEP = 0.06;
const float EXTINCTION = 2.4;
const float EDGE_LOW = 0.1;
const float EDGE_HIGH = 0.6;
const float DETAIL = 0.24;
const float DETAIL_SCALE = 0.85;
const float DRIFT_PER_TICK = 0.004;
const float TICKS_PER_DAY = 24000.0;
const float TONE_DEPTH = 3.0;
const float TONE_TOP = 0.6;
const float WISP_LIFT = 0.2;
const float CORE_SHADE = 0.12;
const float SATURATED = 0.01;
const float INVISIBLE = 0.004;
const vec3 LIT_COLOR = vec3(1.0, 1.0, 1.0);
const vec3 BELLY_COLOR = vec3(0.6, 0.66, 0.78);
const vec3 STORM_COLOR = vec3(0.44, 0.46, 0.5);
const vec3 STORM_BELLY = vec3(0.24, 0.25, 0.28);
const vec3 DRIFT_DIRECTION = vec3(1.0, 0.15, 0.6);

ivec3 gridSize;
ivec3 gridOrigin;
vec2 atlasSize;

ivec4 headerBytes(int index) {
    return ivec4(texelFetch(Sampler0, ivec2(index, 0), 0) * 255.0 + 0.5);
}

int lowWord(ivec4 bytes) {
    return bytes.r + bytes.g * 256;
}

int highWord(ivec4 bytes) {
    return bytes.b + bytes.a * 256;
}

vec3 gridCoord(vec3 local) {
    return local * PER_BLOCK - 0.5 - vec3(gridOrigin);
}

float density(vec3 local) {
    vec3 g = gridCoord(local);
    if (any(lessThan(g, vec3(0.0))) || any(greaterThan(g, vec3(gridSize - 1)))) {
        return 0.0;
    }
    int j0 = int(floor(g.y));
    int j1 = min(j0 + 1, gridSize.y - 1);
    float fy = g.y - float(j0);
    float u = (g.x + 0.5) / atlasSize.x;
    float lower = texture(Sampler0, vec2(u, (1.0 + float(j0 * gridSize.z) + g.z + 0.5) / atlasSize.y)).r;
    float upper = texture(Sampler0, vec2(u, (1.0 + float(j1 * gridSize.z) + g.z + 0.5) / atlasSize.y)).r;
    return mix(lower, upper, fy) * MAX_DENSITY;
}

bool blocked(vec3 local) {
    ivec3 sampleIndex = ivec3(floor(local)) * 3 + 1 - gridOrigin;
    if (any(lessThan(sampleIndex, ivec3(0))) || any(greaterThanEqual(sampleIndex, gridSize))) {
        return false;
    }
    return texelFetch(Sampler0, ivec2(sampleIndex.x, 1 + sampleIndex.y * gridSize.z + sampleIndex.z), 0).g > 0.5;
}

float hash(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

float noise(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = mix(hash(i), hash(i + vec3(1.0, 0.0, 0.0)), f.x);
    float b = mix(hash(i + vec3(0.0, 1.0, 0.0)), hash(i + vec3(1.0, 1.0, 0.0)), f.x);
    float c = mix(hash(i + vec3(0.0, 0.0, 1.0)), hash(i + vec3(1.0, 0.0, 1.0)), f.x);
    float d = mix(hash(i + vec3(0.0, 1.0, 1.0)), hash(i + vec3(1.0, 1.0, 1.0)), f.x);
    return mix(mix(a, b, f.y), mix(c, d, f.y), f.z);
}

float jitter(vec2 pixel) {
    return fract(52.9829189 * fract(dot(pixel, vec2(0.06711056, 0.00583715))));
}

vec3 sampleColor(float height, float value) {
    float tone = smoothstep(-TONE_DEPTH, TONE_TOP, height);
    float wisp = 1.0 - smoothstep(EDGE_LOW, 1.0, value);
    vec3 rgb = mix(BELLY_COLOR, LIT_COLOR, clamp(tone + wisp * WISP_LIFT, 0.0, 1.0));
    rgb *= 1.0 - CORE_SHADE * smoothstep(0.8, 1.6, value) * (1.0 - tone);
    vec3 stormRgb = mix(STORM_BELLY, STORM_COLOR, tone);
    return mix(rgb, stormRgb, storm) * mix(0.25, 1.0, brightness);
}

vec4 calculateFinalColor(vec4 color) {
    #ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
    #endif
    return color;
}

void main() {
    ivec4 h0 = headerBytes(0);
    ivec4 h1 = headerBytes(1);
    ivec4 h2 = headerBytes(2);
    ivec4 h3 = headerBytes(3);
    ivec4 h4 = headerBytes(4);
    ivec4 h5 = headerBytes(5);
    gridSize = ivec3(lowWord(h0), highWord(h0), lowWord(h1));
    gridOrigin = ivec3(highWord(h1), lowWord(h2), highWord(h2)) - ORIGIN_BIAS;
    atlasSize = vec2(textureSize(Sampler0, 0));
    vec3 boxMin = (vec3(lowWord(h3), highWord(h3), lowWord(h4)) + vec3(gridOrigin) + 0.5) * STEP;
    vec3 boxMax = (vec3(highWord(h4), lowWord(h5), highWord(h5)) + vec3(gridOrigin) + 0.5) * STEP;

    vec3 dir = normalize(worldPos - eye);
    vec3 safeDir = sign(dir) * max(abs(dir), vec3(1.0e-5)) + vec3(equal(dir, vec3(0.0))) * 1.0e-5;
    vec3 camera = eye - fieldOrigin;
    vec3 near = (boxMin - camera) / safeDir;
    vec3 far = (boxMax - camera) / safeDir;
    vec3 entry = min(near, far);
    vec3 exit = max(near, far);
    float tEnter = max(max(entry.x, entry.y), max(entry.z, 0.0));
    float tExit = min(min(exit.x, exit.y), exit.z);
    if (tExit <= tEnter) {
        discard;
    }

    float dt = max((tExit - tEnter) / float(MAX_STEPS), MIN_STEP);
    float t = tEnter + dt * jitter(gl_FragCoord.xy);
    vec3 drift = DRIFT_DIRECTION * GameTime * TICKS_PER_DAY * DRIFT_PER_TICK * motion;
    float transmittance = 1.0;
    vec3 light = vec3(0.0);
    float weightedDistance = 0.0;
    for (int i = 0; i < MAX_STEPS; i++) {
        if (t >= tExit) {
            break;
        }
        vec3 local = camera + dir * t;
        if (blocked(local)) {
            break;
        }
        float value = density(local) * (1.0 - formation);
        if (value > 0.02) {
            float edge = 1.0 - smoothstep(0.7, 1.3, value);
            value += (noise(local * DETAIL_SCALE + drift) - 0.5) * DETAIL * edge;
            float sigma = EXTINCTION * smoothstep(EDGE_LOW, EDGE_HIGH, value);
            float absorbed = 1.0 - exp(-sigma * dt);
            if (absorbed > 0.0) {
                float weight = transmittance * absorbed;
                light += weight * sampleColor(local.y, value);
                weightedDistance += weight * t;
                transmittance *= 1.0 - absorbed;
                if (transmittance < SATURATED) {
                    break;
                }
            }
        }
        t += dt;
    }

    float alpha = 1.0 - transmittance;
    if (alpha < INVISIBLE) {
        discard;
    }
    vec3 rgb = light / alpha;
    vec3 seen = dir * (weightedDistance / alpha);
    vec4 color = vec4(rgb, alpha) * ColorModulator;
    color = apply_fog(color, fog_spherical_distance(seen), fog_cylindrical_distance(seen),
            FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);

    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #else
    fragColor = calculateFinalColor(color);
    #endif
}
