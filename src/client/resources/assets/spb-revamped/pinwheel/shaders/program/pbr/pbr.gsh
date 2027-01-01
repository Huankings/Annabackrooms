#include veil:deferred_utils

layout (triangles) in;
layout (triangle_strip, max_vertices = 3) out;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 ChunkOffset;
uniform mat3 NormalMat;

in vec4 VertexColor[];
in vec2 TexCoord0[];
in vec2 TexCoord2[];
in vec4 LightmapColor[];
in vec3 normall[];
in vec2 WorldFacePos[];
in vec2 FaceRay[];
in vec3 position[];
flat in int enableHeight[];
in float depth[];

out vec4 vertexColor;
out vec2 texCoord0;
flat out vec4 spriteBounds;
out vec2 texCoord2;
out vec4 lightmapColor;
out vec3 normal;
out vec2 worldFacePos;
out vec2 faceRay;
out vec3 Pos;
flat out int Enableheight;
out float Depth;
out mat3 TBN;

void main() {
    // 地形四边形拆分出的每个三角形都含有矩形 UV 的两个对角点。
    // 直接取模型烘焙后的实际范围，兼容只占一小条纹理的铁丝网侧面和不同分辨率的资源包。
    vec2 uvMin = min(TexCoord0[0], min(TexCoord0[1], TexCoord0[2]));
    vec2 uvMax = max(TexCoord0[0], max(TexCoord0[1], TexCoord0[2]));

    //TBN MATRIX
    vec3 edge0 = gl_in[1].gl_Position.xyz - gl_in[0].gl_Position.xyz;
    vec3 edge1 = gl_in[2].gl_Position.xyz - gl_in[0].gl_Position.xyz;
    vec2 deltaUV0 = TexCoord0[1] - TexCoord0[0];
    vec2 deltaUV1 = TexCoord0[2] - TexCoord0[0];

    float invDet = 1.0f / (deltaUV0.x * deltaUV1.y - deltaUV1.x * deltaUV0.y);

    vec3 tangent = vec3(invDet * (deltaUV1.y * edge0 - deltaUV0.y * edge1));
    vec3 biTangent = vec3(invDet * (-deltaUV1.x * edge0 + deltaUV0.x * edge1));

    vec3 T = normalize((VeilCamera.ViewMat * vec4(tangent, 0.0)).xyz);
    vec3 B = normalize((VeilCamera.ViewMat * vec4(biTangent, 0.0)).xyz);
    vec3 N = normall[1];
    mat3 basis = transpose(mat3(T, B, N));

    for(int i = 0; i < 3; i++){
        // EmitVertex 之后输出变量的值未定义，三角形共享的边界和切线基也必须逐顶点写入。
        spriteBounds = vec4(uvMin, uvMax);
        TBN = basis;
        gl_Position = ProjMat * ModelViewMat * gl_in[i].gl_Position;
        vertexColor = VertexColor[i];
        texCoord0 = TexCoord0[i];
        texCoord2 = TexCoord2[i];
        lightmapColor = LightmapColor[i];
        normal = normall[i];
        worldFacePos = WorldFacePos[i];
        faceRay = FaceRay[i];
        Pos = position[i];
        // 旅馆长廊的中心线落在偶数格边界，偏移半个周期将两道金边移到地毯外缘。
        // 切线来自已旋转的顶面，可同时处理横向走廊和负坐标区块，不影响旧层的平铺相位。
        if ((enableHeight[i] & 2) != 0) {
            if (abs(tangent.z) > abs(tangent.x)) worldFacePos = vec2(-worldFacePos.y, worldFacePos.x);
            worldFacePos.x += 0.5;
        }
        Enableheight = enableHeight[i] & 1;
        Depth = depth[i];
        EmitVertex();
    }

    EndPrimitive();
}
