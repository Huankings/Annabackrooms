#include veil:light
#include veil:deferred_utils
#include spb-revamped:accurateuv

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV2;
layout(location = 4) in vec3 Normal;
layout(location = 5) in vec4 PbrParams;

uniform sampler2D Sampler2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 ChunkOffset;
uniform mat3 NormalMat;

out vec4 VertexColor;
out vec2 TexCoord0;
out vec2 TexCoord2;
out vec4 LightmapColor;
out vec3 normall;
out vec2 WorldFacePos;
out vec2 FaceRay;
out vec3 position;
flat out int enableHeight;
out float depth;

void main() {
    vec3 pos = Position + ChunkOffset;
    position = pos;
    gl_Position = vec4(pos, 1.0);

    enableHeight = int(PbrParams.z);
    depth = PbrParams.w;

    VertexColor = Color;
    TexCoord0 = UV0;
    TexCoord2 = minecraft_sample_lightmap_coords(UV2);
    LightmapColor = pow(texture(Sampler2, TexCoord2), vec4(1));
    normall = NormalMat * Normal;

    // 光照仍用视图空间法线。纹理按世界坐标连续平铺，跨区块也不重置地毯的 1.25 格周期。
    // 此处不能先取小数，否则同一三角形跨过纹理边界时会反向插值。
    WorldFacePos = projectFaceUV(playerSpaceToWorldSpace(pos), Normal) / PbrParams.x;
    // 高度映射使用相同的投射面，方向在片元阶段按三维距离归一化，保留原视差深度。
    FaceRay = projectFaceUV(pos, Normal);
}
