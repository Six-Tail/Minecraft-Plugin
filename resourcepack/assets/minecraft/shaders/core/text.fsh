#version 330
#extension GL_ARB_separate_shader_objects : require

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
#include <minecraft:fog.glsl>
#endif

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:oit.glsl>

uniform sampler2D Sampler0;

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
#endif

layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord0;

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

vec4 calculateFinalColor(vec4 color) {
    #ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
    #endif

    #if !defined(IS_SEE_THROUGH) && !defined(IS_GUI)

    #ifdef OIT_ACCUMULATE
    vec4 fogColor = vec4(FogColor.rgb * color.a, FogColor.a);
    #else
    vec4 fogColor = FogColor;
    #endif

    color = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, fogColor);
    #endif

    return color;
}

// KKORI: 게임은 글자 그림을 가장 가까운 점 하나로만 그려 가장자리가 계단처럼 보인다.
// 화면 픽셀 하나가 덮는 영역을 4x4로 나누어 평균을 내 부드럽게 만든다.
const int SMOOTH_SAMPLES = 4;
// 글자 그림 사이의 여백이 1점뿐이라 더 넓게 읽으면 옆 글자가 섞인다
const float SMOOTH_MAX_TEXELS = 2.5;

#ifdef IS_GRAYSCALE
float coverageAt(ivec2 texel, ivec2 size) {
    return texelFetch(Sampler0, clamp(texel, ivec2(0), size - 1), 0).r;
}
#endif

// rgb에 투명도를 곱한 색
vec4 sampleGlyph(vec2 texel, ivec2 size) {
    #ifdef IS_GRAYSCALE
    vec2 corner = texel - 0.5;
    ivec2 base = ivec2(floor(corner));
    vec2 blend = corner - vec2(base);
    float top = mix(coverageAt(base, size), coverageAt(base + ivec2(1, 0), size), blend.x);
    float bottom = mix(coverageAt(base + ivec2(0, 1), size), coverageAt(base + ivec2(1, 1), size), blend.x);
    return vec4(mix(top, bottom, blend.y));
    #else
    vec4 color = texelFetch(Sampler0, clamp(ivec2(floor(texel)), ivec2(0), size - 1), 0);
    return vec4(color.rgb * color.a, color.a);
    #endif
}

vec4 smoothGlyph(vec2 uv) {
    ivec2 size = textureSize(Sampler0, 0);
    vec2 across = dFdx(uv) * vec2(size);
    vec2 down = dFdy(uv) * vec2(size);
    across *= min(1.0, SMOOTH_MAX_TEXELS / max(length(across), 0.0001));
    down *= min(1.0, SMOOTH_MAX_TEXELS / max(length(down), 0.0001));
    vec2 center = uv * vec2(size);
    vec4 sum = vec4(0.0);
    for (int x = 0; x < SMOOTH_SAMPLES; x++) {
        for (int y = 0; y < SMOOTH_SAMPLES; y++) {
            vec2 offset = (vec2(x, y) + 0.5) / float(SMOOTH_SAMPLES) - 0.5;
            sum += sampleGlyph(center + across * offset.x + down * offset.y, size);
        }
    }
    sum /= float(SMOOTH_SAMPLES * SMOOTH_SAMPLES);
    return sum.a > 0.0 ? vec4(sum.rgb / sum.a, sum.a) : vec4(0.0);
}

void main() {
    vec4 texColor = smoothGlyph(texCoord0);

    vec4 color = texColor * vertexColor * ColorModulator;

    if (color.a < 0.1) {
        discard;
    }

    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #else
    fragColor = calculateFinalColor(color);
    #endif
}
