#version 330
#extension GL_ARB_separate_shader_objects : require

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
#include <minecraft:fog.glsl>
#include <minecraft:sample_lightmap.glsl>
#endif

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
layout(location = 3) in ivec2 UV2;
#endif

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
uniform sampler2D Sampler2;
layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
#endif

layout(location = 2) out vec4 vertexColor;
layout(location = 3) out vec2 texCoord0;

#ifdef IS_GUI
// KKORI HUD: 보스바 제목으로 보낸 HUD를 화면 왼쪽 위나 오른쪽 가운데로, 체력과 배고픔은 핫바 위로 옮긴다.
// 아래 색으로 그린 글자만 옮기며, 같은 색 값을 플러그인의 Hud.java에서 쓴다.
const vec2 HUD_SIZE = vec2(160.0, 46.0);
const float HUD_MARGIN = 4.0;
const float VITALS_BOTTOM = 39.0; // 화면 아래에서 바닐라 하트의 위쪽까지
const float BOSS_BAR_STEP = 19.0; // 보스바 하나의 높이

bool isHudColor(ivec3 color, ivec3 white, ivec3 gold, ivec3 face) {
    return color == white || color == gold || color == face;
}

vec3 moveHud(vec3 position) {
    ivec3 color = ivec3(round(Color.rgb * 255.0));
    bool left = isHudColor(color, ivec3(254, 255, 254), ivec3(255, 215, 105), ivec3(253, 255, 254));
    bool right = isHudColor(color, ivec3(254, 254, 255), ivec3(255, 215, 107), ivec3(253, 254, 255));
    bool bottom = isHudColor(color, ivec3(255, 254, 254), ivec3(255, 215, 109), ivec3(253, 254, 254));
    if (!left && !right && !bottom) {
        return position;
    }
    if (color.r == 253) {
        // 8x8로 그려지는 얼굴을 32x32로 키운다. 스킨 텍스처 좌표로 사각형의 어느 꼭짓점인지 구분한다.
        vec2 corner = 1.0 - mod(round(UV0 * 8.0), 2.0);
        position.xy += corner * 24.0 + vec2(0.0, 9.0);
    }
    vec2 screen = ceil(vec2(2.0 / ProjMat[0][0], 2.0 / abs(ProjMat[1][1])) - 0.01);
    if (bottom) {
        // 보스바 제목은 화면 가운데에서 시작하므로 가로는 그대로 둔다. 엔더 드래곤처럼 다른 보스바가
        // 먼저 나와 있어 아래로 밀려났어도 같은 높이에 둔다.
        position.y = mod(position.y, BOSS_BAR_STEP) + screen.y - VITALS_BOTTOM - HUD_MARGIN;
        return position;
    }
    position.x -= floor(screen.x * 0.5);
    if (left) {
        position.x += HUD_MARGIN;
    } else {
        position.x += screen.x - HUD_SIZE.x - HUD_MARGIN;
        position.y += floor((screen.y - HUD_SIZE.y) * 0.5) - HUD_MARGIN;
    }
    return position;
}
#endif

void main() {
#ifdef IS_GUI
    gl_Position = ProjMat * ModelViewMat * vec4(moveHud(Position), 1.0);
#else
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
#endif

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);
    vertexColor = Color * sample_lightmap(Sampler2, UV2);
#else
    vertexColor = Color;
#endif
    texCoord0 = UV0;
}
