#include spb-revamped:common
#include veil:fog

uniform sampler2D DiffuseSampler0;
uniform sampler2D DiffuseDepthSampler;
uniform sampler2D DepthSampler;
uniform sampler2D TransparentDepthSampler;
uniform sampler2D NormalSampler;
uniform sampler2D HandDepth;

uniform sampler2D CloudNoise1;
uniform sampler2D CloudNoise2;

uniform sampler2D SSAOSampler;
uniform sampler2D HalfSSAOSampler;
uniform int RenderProfile;
uniform int HasPoolShadow;
uniform int IsLevel324;
uniform int IsInfiniteField;
uniform sampler2D ShadowSampler;
uniform sampler2D ditherSample;
uniform sampler2D NoiseTex;
uniform sampler2D Stars;

uniform sampler2D OpaqueMatSampler;

uniform mat4 viewMatrix;
uniform mat4 IShadowViewMatrix;
uniform mat4 orthographMatrix;
uniform float sunsetTimer;
uniform float GameTime;
uniform vec2 Rand;
uniform vec2 ScreenSize;
uniform vec3 shadowColor;
uniform int isLightning;



in vec2 texCoord;
layout(location = 0) out vec4 fragColor;


float GetLuminance(vec3 color) {
    return dot(color, vec3(0.299, 0.587, 0.114));
}


//TAA From https://github.com/ComplementaryDevelopment/ComplementaryReimagined/blob/e47b8cf55562bcfacee930fb26ee77978e6035d7/shaders/lib/antialiasing/taa.glsl
//and https://sugulee.wordpress.com/2021/06/21/temporal-anti-aliasingtaa-tutorial/
void main(){
    //Normal Stuff
	vec4 color = texture(DiffuseSampler0, texCoord);


    float depth = texture(DepthSampler, texCoord).r;
    vec4 normal = texture(NormalSampler, texCoord);
    vec3 viewPos = viewPosFromDepth(depth, texCoord);


    //Block Entity Stuff




    int Mat2 = int(round(texture(OpaqueMatSampler, texCoord).r));

    vec3 ao = RenderProfile == 0 ? blur(7.0, 0.001, SSAOSampler, texCoord).rgb
                                 : blur(7.0, 0.001, HalfSSAOSampler, texCoord).rgb;
    color.rgb *= clamp(ao * 2.0, vec3(0.15), vec3(1.0));

    if (Mat2 != 15) {
        if (HasPoolShadow != 0) color = getShadow(color, texCoord, viewPos, normal, ScreenSize, viewMatrix, IShadowViewMatrix, orthographMatrix, NoiseTex, ShadowSampler, ditherSample, sunsetTimer, shadowColor, RenderProfile);
    } else {
        //Sun
        vec3 rd = viewDirFromUv(texCoord);
        vec3 lightAngled = getLightAngle(IShadowViewMatrix);
        color.rgb += smoothstep(0.998, 1.0, dot(rd, lightAngled));
        if(sunsetTimer < 0.35 || sunsetTimer > 0.65) {
            color.rgb += smoothstep(0.7, 1.0, dot(rd, lightAngled)) * 0.6;
        }
        color.rgb += texture(Stars, rd.xz * 0.9).rgb * clamp(sin(sunsetTimer*3.5), 0.0, 1.0);
    }
    if (IsInfiniteField != 0) {
        color = linear_fog(color, length(viewPos), -10, 90, vec4(vec3(0.8), 1.0));
    } else if (IsLevel324 != 0) {
        color = linear_fog(color, length(viewPos), -10, 90, vec4(vec3(0), 1));
    }

    if (isLightning == 1) {
        color = texture(DiffuseSampler0, texCoord);
    }

    fragColor = color;
}
