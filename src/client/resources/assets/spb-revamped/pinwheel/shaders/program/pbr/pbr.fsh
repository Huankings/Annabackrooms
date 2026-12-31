#include veil:blend

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler3;

in vec4 vertexColor;
in vec2 texCoord0;
flat in vec4 spriteBounds;
in vec2 texCoord2;
in vec4 lightmapColor;
in vec3 normal;
in vec2 worldFacePos;
in vec2 faceRay;
in vec3 Pos;
flat in int Enableheight;
in float Depth;
in mat3 TBN;

const int MaxSteps = 75;

uniform int VanillaLighting;
uniform float AmbientBrightness;
uniform int RenderProfile;
out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, texCoord0) * vertexColor;
    vec4 normalMap = vec4(normal, 1.0);
    float dist = 0.0;
    // 三张 PBR 图集的同名材质按相同尺寸和位置拼接。把烘焙时略微内缩的边界
    // 对齐到首末纹素中心，颜色、法线和高度使用同一个安全矩形，避免读到相邻的透明贴图。
    vec2 atlasSize = vec2(textureSize(Sampler0, 0));
    vec2 uvMin = (floor(spriteBounds.xy * atlasSize) + 0.5) / atlasSize;
    vec2 uvMax = (ceil(spriteBounds.zw * atlasSize) - 0.5) / atlasSize;
    vec2 span = max(uvMax - uvMin, vec2(0.0));

    // 先在连续坐标上求梯度，再把采样点循环到当前贴图内。否则从 0.99 跳到 0.01
    // 会误选过小的 mip 层级，移动时产生细线。视差循环分支也复用进入循环前的梯度。
    vec2 dx = dFdx(worldFacePos) * span;
    vec2 dy = dFdy(worldFacePos) * span;
    if (Enableheight == 0) {
        vec2 uv = uvMin + fract(worldFacePos) * span;
        color = textureGrad(Sampler0, uv, dx, dy) * vertexColor;
        normalMap = textureGrad(Sampler1, uv, dx, dy) * 2.0 - 1.0;
        normalMap.rgb *= TBN;
    } else {
        // 近景保留高度纹理细节，远景加大步长，保持最远搜索深度一致。
        float distanceToCamera = length(Pos);
        vec2 dir = faceRay / max(distanceToCamera, 0.0001);
        int stride = RenderProfile == 0 ? 1 : (distanceToCamera > 10.0 ? 3 : 1);
        if (RenderProfile == 2) stride = distanceToCamera > 7.0 ? 5 : 2;
        for(int i = 0; i < MaxSteps; i += stride) {
            vec2 uv = uvMin + fract(worldFacePos + dir * dist) * span;
            float heightMapDepth = (1.0 - textureGrad(Sampler3, uv, dx, dy).r) * Depth - 0.2;
            if (dist >= heightMapDepth) {
                color = textureGrad(Sampler0, uv, dx, dy) * vertexColor;
                normalMap = textureGrad(Sampler1, uv, dx, dy) * 2.0 - 1.0;
                normalMap.rgb *= TBN;
                break;
            }

            dist = min(0.075, dist + 0.001 * float(stride));
        }
    }

    if (color.a < 0.1) {
        discard;
    }

    // #veil:albedo
    vec4 surface = vec4(color.rgb * (1.0 - dist*5), 1.0);
    // #veil:normal
    vec3 surfaceNormal = normalize((vec4(normalMap.rgb, 1.0)).xyz);
    // #veil:debug
    vec4 materialId = vec4(float(0), 0.0, 0.0, 1.0);
    fragColor = vec4(surface.rgb * (VanillaLighting != 0 ? lightmapColor.rgb : vec3(AmbientBrightness)), surface.a);
}
