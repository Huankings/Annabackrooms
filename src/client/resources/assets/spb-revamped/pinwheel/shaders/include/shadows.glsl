#include veil:deferred_utils

#define SHADOW_SAMPLES 3

#define SHADOW_STRENGTH 0.5

vec3 distort(in vec3 shadowPosition) {
    const float bias0 = 0.95;
    const float bias1 = 1.0 - bias0;

    float factorDistance = length(shadowPosition.xy);

    float distortFactor = factorDistance * bias0 + bias1;

    return shadowPosition * vec3(vec2(1.0 / distortFactor), 0.2);
}

mat2 randRotMat(vec2 coord, sampler2D NoiseTex){
    float randomAngle = texture(NoiseTex, coord * 20.0).r * 100.0;
    float cosTheta = cos(randomAngle);
    float sinTheta = sin(randomAngle);
    return mat2(cosTheta, -sinTheta, sinTheta, cosTheta) / 2048.0;
}

vec3 getShadowCoords(vec4 normal, vec3 viewPos, mat4 viewMatrix, mat4 orthographMatrix){
    vec3 playerSpace = viewToPlayerSpace(viewPos);
    vec3 adjustedPlayerSpace = playerSpace + 0.02 * viewToWorldSpaceDirection(normal.rgb) * length(viewPos);
    vec3 shadowViewPos = (viewMatrix * vec4(adjustedPlayerSpace, 1.0)).xyz;
    vec4 homogenousPos = orthographMatrix * vec4(shadowViewPos, 1.0);
    vec3 shadowNdcPos = homogenousPos.xyz / homogenousPos.w;
    vec3 distortedNdcSpace = distort(shadowNdcPos);
    vec3 shadowScreenSpace = distortedNdcSpace * 0.5 + 0.5;
    shadowScreenSpace.z = shadowScreenSpace.z;

    return shadowScreenSpace;
}

vec3 getShadowCoords(vec3 playerSpace, mat4 viewMatrix, mat4 orthographMatrix){
    vec3 shadowViewPos = (viewMatrix * vec4(playerSpace, 1.0)).xyz;
    vec4 homogenousPos = orthographMatrix * vec4(shadowViewPos, 1.0);
    vec3 shadowNdcPos = homogenousPos.xyz / homogenousPos.w;
    vec3 distortedNdcSpace = distort(shadowNdcPos);
    vec3 shadowScreenSpace = distortedNdcSpace * 0.5 + 0.5;
    shadowScreenSpace.z = shadowScreenSpace.z - 0.0001;

    return shadowScreenSpace;
}

vec3 getLightAngle(mat4 viewMatrix){
    vec3 lightangle = mat3(viewMatrix) * vec3(0.0, 0.0, 1.0);
    return normalize(lightangle);
}

const mat4 ditherMap = mat4(
    0.0,  8.0,  2.0,  10.0,
    12.0, 4.0,  14.0, 6.0,
    3.0,  11.0, 1.0,  9.0,
    15.0, 7.0,  13.0, 5.0
);

float dither(vec2 texCoord, vec2 ScreenSize, float spread){
    vec2 pos = texCoord * ScreenSize * spread;
    float value = ditherMap[int(mod(pos.x, 4))][int(mod(pos.y, 4))];
    return value * 1.0/16.0 - 0.5;
}

vec4 getShadow(vec4 incolor, vec2 texCoord, vec3 viewPos, vec4 normal, vec2 ScreenSize,
                mat4 viewMatrix, mat4 IShadowViewMatrix, mat4 orthographMatrix,
                sampler2D NoiseTex, sampler2D ShadowSampler, sampler2D ditherSample,
                float sunsetTimer, vec3 shadowColor, int profile) {
    vec4 color = incolor;

    //SHADOWS
    color.rgb = pow(color.rgb, vec3(2.2));
    vec3 lightangle = getLightAngle(IShadowViewMatrix);

    float lightDir = dot(normalize(lightangle), viewToWorldSpaceDirection(normal.rgb));

    if(sunsetTimer <= 0.32 || sunsetTimer >= 0.37) {
        if (lightDir > -0.01) {
            vec3 shadowScreenSpace = getShadowCoords(normal, viewPos, viewMatrix, orthographMatrix);

            float shadowDepth = shadowScreenSpace.z;
    //        float shadowSampler = texture(ShadowSampler, shadowScreenSpace.xy).r;

            float shadowSum = 0.0;
            mat2 randRotation = randRotMat(texCoord, NoiseTex);
            int radius = SHADOW_SAMPLES - profile;
            float samples = float((radius * 2 + 1) * (radius * 2 + 1));
            // 缩减样本时保持原有软阴影覆盖范围。达到最暗值后不再继续采样。
            for (int x = -radius; x <= radius && shadowSum < samples * SHADOW_STRENGTH; x++){
                for (int y = -radius; y <= radius; y++){
                    vec2 offset = randRotation * vec2(x, y) * (1.5 / float(radius));
                    float shadowSampler = texture(ShadowSampler, shadowScreenSpace.xy + offset).r;

                    if (shadowDepth > shadowSampler){
                        shadowSum += 1.0;
                    }
                }
            }

            shadowSum /= samples;
            color.rgb *= (clamp(1.0 - shadowSum, 1.0 - SHADOW_STRENGTH, 1.0));
        }
        else {
            color.rgb = (color.rgb * (SHADOW_STRENGTH));
        }
    } else {
        color.rgb = (color.rgb * (SHADOW_STRENGTH));
    }
    color.rgb *= clamp((lightDir * 0.5 + 0.5), 0.2, 1.0);



    color.rgb = pow(color.rgb, vec3(1.0 / 2.2));

    return color;
}

vec3 getVolumetricLight(vec4 incolor, vec2 texCoord, vec3 viewPos, vec2 ScreenSize,
        mat4 viewMatrix, mat4 orthographMatrix, sampler2D ShadowSampler,
        float sunsetTimer, vec3 shadowColor, int hasShadow, int profile) {

    float worldDepth = length(viewPos);
    vec4 color = incolor;

    color.rgb = pow(color.rgb, vec3(2.2));

    //VOLUMETRIC LIGHT
    if(sunsetTimer < 0.35 || sunsetTimer > 0.6) {
        vec3 rayOrigin = VeilCamera.CameraPosition;
        vec3 rayDirection = normalize(viewToPlayerSpace(viewPos) + dither(texCoord, ScreenSize, 0.9) * 0.5);
            //
        float dist = 0.0;
        float brightness = 0.0;

        // 关闭阴影时模拟原本已经清空的深度图，不采样历史帧。
        int stride = profile == 0 ? 1 : (profile == 1 ? 3 : 5);
        if (hasShadow == 0) {
            brightness = min(151.0, floor(worldDepth * 100.0) + 1.0) * 0.0002;
        }
        for (int i = 0; hasShadow != 0 && i <= 150 && dist <= worldDepth; i += stride) {
            float steps = float(min(stride, 151 - i));
            vec3 playerSpace = rayDirection * dist;
            vec3 shadowScreenSpace = getShadowCoords(playerSpace, viewMatrix, orthographMatrix);
            float shadowDepth = shadowScreenSpace.z;
            float shadowSampler = texture(ShadowSampler, shadowScreenSpace.xy).r;


            if (shadowDepth < shadowSampler){
                brightness += 0.0002 * min(steps, floor((worldDepth - dist) * 100.0) + 1.0);
                dist += 0.01 * steps;
            } else {
                dist += 0.2 * steps;
            }

        }
        vec3 light = (brightness * shadowColor);

        color.rgb += light;
    }

    color.rgb = pow(color.rgb, vec3(1.0 / 2.2));

    return color.rgb;
}
