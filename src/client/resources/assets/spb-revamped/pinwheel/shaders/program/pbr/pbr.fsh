#include spb-revamped:accurateuv
#include veil:blend

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler3;

uniform vec4 ColorModulator;



in vec4 vertexColor;
in vec2 texCoord0;
in vec2 texCoordOffset;
in vec2 texCoord2;
in vec4 lightmapColor;
in vec3 normal;
in vec3 worldPos;
in vec3 Pos;
in float Zoom;
flat in int Resolution;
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
    vec3 repWorldPos = mod(worldPos, Zoom) *1 / Zoom;
    //If height is disabled
    if(Enableheight == 0){

        vec2 faceUV = getAccurateUV(repWorldPos, normal);

        vec2 zoomedUV = faceUV;
        zoomedUV *= (float(Resolution) - 0.5) / vec2(textureSize(Sampler0, 0));
        zoomedUV += texCoordOffset;

        color = texture(Sampler0, zoomedUV) * vertexColor;

        normalMap = (texture(Sampler1, zoomedUV) * 2.0 - 1.0);
        normalMap.rgb *= TBN;
    } else {
        vec3 dir = normalize(Pos);
        // 近景保留高度纹理细节，远景加大步长，保持最远搜索深度一致。
        float distanceToCamera = length(Pos);
        int stride = RenderProfile == 0 ? 1 : (distanceToCamera > 10.0 ? 3 : 1);
        if (RenderProfile == 2) stride = distanceToCamera > 7.0 ? 5 : 2;
        vec3 pos = vec3(0.0);
        for(int i = 0; i < MaxSteps; i += stride) {
            pos = repWorldPos + dir * dist;

            vec3 texCoords = vec3(getAccurateUV(pos, normal), dist);

            vec2 zoomedUV2 = texCoords.xy;
            zoomedUV2 *= (float(Resolution) - 0.5) / vec2(textureSize(Sampler0, 0));
            zoomedUV2 += texCoordOffset;

            float heightMapDepth = ((1 - texture(Sampler3, zoomedUV2).r) * Depth) - 0.2;

            if (texCoords.z >= heightMapDepth) {
                color = texture(Sampler0, zoomedUV2) * vertexColor;
                normalMap = texture(Sampler1, zoomedUV2) * 2.0 - 1.0;
                normalMap.rgb *= TBN;
                normalMap.r = normalMap.r;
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
