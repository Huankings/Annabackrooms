#include spb-revamped:shadows
#include veil:fog

#define REFRACTION_MULTIPLIER 0.02

#define REFLECTIVITY 0.6

uniform sampler2D DiffuseSampler0;
uniform sampler2D HandDepth;
uniform sampler2D WaterDepth;
uniform sampler2D OpaqueDepth;
uniform sampler2D UnderWaterBuffer;
uniform sampler2D WaterTexture;
uniform sampler2D CausticsTexture;
uniform sampler2D OpaqueMatSampler;
uniform sampler2D NormalTexture;
uniform sampler2D OpaqueNormalSampler;
uniform sampler2D ShadowSampler;
uniform sampler2D PoolSurface;
uniform sampler2D PoolDepth;

uniform vec2 ScreenSize;
uniform float GameTime;
uniform mat4 viewMatrix;
uniform mat4 orthographMatrix;
uniform mat4 IShadowViewMatrix;
uniform float sunsetTimer;
uniform int blockReflections;
uniform int RenderProfile;
uniform int HasPoolShadow;
uniform vec3 cameraBobOffset;

in vec2 texCoord;
out vec4 fragColor;

const float rayStep = 0.04;
const int maxSteps = 175;

float brightness(vec4 color){
    return (color.r + color.g + color.b) / 3.0;
}

float blendOverlay(float base, float blend) {
    return base<0.5?(2.0*base*blend):(1.0-2.0*(1.0-base)*(1.0-blend));
}

vec3 blendOverlay(vec3 base, vec3 blend) {
    return vec3(blendOverlay(base.r,blend.r),blendOverlay(base.g,blend.g),blendOverlay(base.b,blend.b));
}

vec3 hash(vec3 p){
    p = vec3( dot(p,vec3(127.1,311.7, -74.7)),
    dot(p,vec3(269.5,183.3,-246.1)),
    dot(p,vec3(-113.5,271.9,124.6)));

    return fract(sin(p)*438.5453123);
}

vec2 rayMarch(vec3 dir, vec3 origin, float ditherMult){
    float posDepth = 0.0;
    float dDepth = 0.0;
    vec3 Pos = origin;
    float dist = 0.0;
    vec4 projectedCoords = vec4(0.0);
    vec3 Direction = dir;

    int stride = RenderProfile == 2 ? 3 : 1;
    for(int i = 0; i <= maxSteps; i += stride) {
        dist += (rayStep + smoothstep(0.0, 1.0, float(i) / maxSteps)) * float(stride);
        Pos = origin + Direction * dist;

        projectedCoords = VeilCamera.ProjMat * vec4(Pos, 1.0);
        projectedCoords.xyz /= projectedCoords.w;
        projectedCoords = projectedCoords * 0.5 + 0.5;
        if (projectedCoords.x < 0.0 || projectedCoords.x > 1.0 || projectedCoords.y < 0.0 || projectedCoords.y > 1.0) {
            return vec2(-1.0);
        }
        posDepth = texture(WaterDepth, projectedCoords.xy).r;

        dDepth = Pos.z - posDepth;
        //Hit
        if (projectedCoords.z > posDepth){
            if((projectedCoords.z - posDepth) > 0.001){
                return vec2(-1.0);
            }
            return projectedCoords.xy;
        }


    }
    return projectedCoords.xy;
}

vec4 getReflection(vec4 fragColor, vec4 normal, float depth, vec2 texCoord, vec3 viewPos, float ditherMult){
    vec3 reflected = normalize(reflect(normalize(viewPos + cameraBobOffset), normalize(normal.rgb)));
    vec3 worldSpace = viewToWorldSpace(viewPos);
    vec3 jitter = (hash(worldSpace) * 2.0 - 1.0) * ditherMult;
    vec2 projectedCoord = rayMarch(jitter + reflected * max(rayStep, -viewPos.z), viewPos, ditherMult);
    //Out of the screen, if this isn't included reflections form weird artifacts
    if(projectedCoord.x == -1.0){
        return fragColor;
    }
    vec3 reflectedTexture = texture(DiffuseSampler0, projectedCoord).rgb;

    vec2 dCoords = smoothstep(0.4, 0.55, abs(vec2(0.5) - projectedCoord));

    float screenEdgefactor = clamp(1.0f - (dCoords.x + dCoords.y), 0.0f, 1.0f);

    float ReflectionMultiplier = screenEdgefactor * (reflected.b);
    return mix(fragColor, mix(fragColor, vec4(reflectedTexture, 1.0) * clamp(0.0, 1.0, -ReflectionMultiplier), -ReflectionMultiplier), clamp(REFLECTIVITY, 0.0, 1.0));
}

vec4 getCaustics(vec2 color, vec3 opaqueWorldPos){
    vec4 underWater = texture(UnderWaterBuffer, texCoord);
    float scale = 0.1;
    float mult = 0.1;
    vec3 opaqueNormal = texture(OpaqueNormalSampler, texCoord).rgb;
    opaqueNormal = abs(viewToWorldSpaceDirection(opaqueNormal));

    vec4 caustics = (texture(CausticsTexture, (opaqueWorldPos.yz * scale + GameTime * 40.0) + color * REFRACTION_MULTIPLIER) * mult) * opaqueNormal.r;
    caustics += (texture(CausticsTexture, (opaqueWorldPos.xz * scale + GameTime * 40.0) + color * REFRACTION_MULTIPLIER) * mult) * opaqueNormal.g;
    caustics += (texture(CausticsTexture, (opaqueWorldPos.xy * scale + GameTime * 40.0) + color * REFRACTION_MULTIPLIER) * mult) * opaqueNormal.b;

    caustics += (texture(CausticsTexture, (opaqueWorldPos.yz * scale - vec2(GameTime * 40.0, -GameTime * 10.0)) + color * REFRACTION_MULTIPLIER) * mult) * opaqueNormal.r;
    caustics += (texture(CausticsTexture, (opaqueWorldPos.xz * scale - vec2(GameTime * 40.0, -GameTime * 10.0)) + color * REFRACTION_MULTIPLIER) * mult) * opaqueNormal.g;
    caustics += (texture(CausticsTexture, (opaqueWorldPos.xy * scale - vec2(GameTime * 40.0, -GameTime * 10.0)) + color * REFRACTION_MULTIPLIER) * mult) * opaqueNormal.b;

    return caustics * brightness(underWater) * 2.0;
}



// WaterDepth 是最终世界深度，包含染色玻璃、粒子等后绘制的物体，单靠它与背景的差无法识别水。
// 标记和深度均按像素读取，避免线性过滤把角色边缘混入水面。容差仅用于两次光栅化的深度舍入。
bool visibleWater(ivec2 pixel, float sceneDepth, float backgroundDepth) {
    if (sceneDepth >= backgroundDepth || texelFetch(PoolSurface, pixel, 0).r < 0.5) return false;
    float surfaceDepth = texelFetch(PoolDepth, pixel, 0).r;
    return abs(sceneDepth - surfaceDepth) <= 0.00000012;
}

// 原始水面像素虽可见，噪声偏移后却可能落在玩家、池岸或屏幕外。逐次减半，优先保留
// 安全范围内的波纹。只检查候选位置自己的水面深度，以免斜视水面时误拒绝靠近镜头的水。
ivec2 refractionPixel(ivec2 origin, vec2 offset) {
    ivec2 size = textureSize(PoolDepth, 0);
    for (int i = 0; i < 4; ++i) {
        ivec2 p = ivec2(floor((texCoord + offset) * vec2(size)));
        if (all(equal(p, origin))) break;
        if (all(greaterThanEqual(p, ivec2(0))) && all(lessThan(p, size))
                && visibleWater(p, texelFetch(WaterDepth, p, 0).r, texelFetch(OpaqueDepth, p, 0).r)) {
            return p;
        }
        offset *= 0.5;
    }
    return origin;
}

void main() {
    vec3 cameraPos = VeilCamera.CameraPosition;
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    float waterDepth = texelFetch(WaterDepth, pixel, 0).r;
    float opaqueDepth = texelFetch(OpaqueDepth, pixel, 0).r;
    bool water = visibleWater(pixel, waterDepth, opaqueDepth);
    // 池砖材质 18 只保留独立的弱反射，禁止穿过后绘制的透明方块或粒子。
    bool tile = !water && waterDepth == opaqueDepth && int(round(texture(OpaqueMatSampler, texCoord).r)) == 18;
    if ((!water && !tile) || texture(HandDepth, texCoord).r < 1.0) {
        fragColor = vec4(0.0);
        return;
    }

    vec3 viewPos = viewPosFromDepth(waterDepth, texCoord);

    if (tile) {
        fragColor = vec4(0.0);
        #ifdef BLOCK_REFLECTIONS
            // 保留池砖原有的中心区域及法线限制，不把池砖送入下方的水色与焦散计算。
            vec4 tileNormal = texture(OpaqueNormalSampler, texCoord);
            if (tileNormal.b < 0.6 && texCoord.x > 0.25 && texCoord.x < 0.75) {
                vec4 reflection = getReflection(texture(DiffuseSampler0, texCoord), tileNormal,
                        waterDepth, texCoord, viewPos, 0.1);
                fragColor = mix(reflection * 0.3, vec4(0.0), smoothstep(0.0, 0.52, abs(texCoord.x * 2.0 - 1.0)));
            }
        #endif
        return;
    }

    // 焦散和日照仍在原始水底位置计算，只有背景颜色需要随波纹偏移。
    vec3 worldPos = mat3(VeilCamera.IViewMat) * viewPos + cameraPos;
    vec3 opaquePlayerSpace = mat3(VeilCamera.IViewMat) * viewPosFromDepth(opaqueDepth, texCoord);
    vec3 opaqueWorldPos = opaquePlayerSpace + cameraPos;
    vec3 shadowScreenSpace = getShadowCoords(opaquePlayerSpace, viewMatrix, orthographMatrix);
    float shadowSampler = HasPoolShadow == 0 ? 1.0 : texture(ShadowSampler, shadowScreenSpace.xy).r;
    float shadow = step(shadowScreenSpace.z, shadowSampler);

    vec2 color = texture(WaterTexture, worldPos.xz * 0.05 + vec2(GameTime * 50.0)).rg - 0.5;
    vec2 color2 = texture(WaterTexture, worldPos.xz * 0.05 - vec2(0.0, GameTime * 50.0)).rg - 0.5;
    color = color + color2;

    vec4 normal = texture(NormalTexture, worldPos.xz * 0.1 + vec2(GameTime * 50.0));
    vec4 normal2 = texture(NormalTexture, worldPos.xz * 0.1 - vec2(0, GameTime * 50.0));
    normal2 += texture(NormalTexture, worldPos.xz * 0.1 - vec2(- GameTime * 103.235456, GameTime * 50.0));
    normal = (normal + normal2) / 3.0;
    normal = vec4(normal.r, normal.b, normal.g, normal.a) * 2.0 - 1.0;

    ivec2 refracted = refractionPixel(pixel, color * REFRACTION_MULTIPLIER);
    fragColor = texelFetch(UnderWaterBuffer, refracted, 0) * vec4(vec3(0.0, 1.2, 1.2), 1.0);

    #ifdef WATER_REFLECTIONS
        fragColor = getReflection(fragColor, mix(vec4(worldToViewSpaceDirection(normalize(vec3(0.0, 1.0,0.0))), 1.0), normal, 0.2), waterDepth, texCoord, viewPos, 0.0) * vec4(vec3(0.0, 1.2, 1.2), 1.0);
    #endif

    fragColor += mix(fragColor, fragColor + vec4(0, 0.3, 0.1, 0), abs(abs((abs(sunsetTimer - .5) * 2) - .5) - .5) * 2);

    if (shadow >= 1.0){
        if(sunsetTimer <= 0.27 || (sunsetTimer >= 0.46 && sunsetTimer <= 0.67) || sunsetTimer >= 0.70){
            vec3 lightangle = (viewMatrix * vec4(0.0, 0.0, 1.0, 0.0)).xyz;
            lightangle.y = - lightangle.y;

            vec3 reflectedView = reflect(viewDirFromUv(texCoord), normalize(normal.rgb));
            float specular = dot(reflectedView, normalize(getLightAngle(IShadowViewMatrix)));
            specular = pow(specular, 100.0);
            specular *= 5.0;

            if (specular > 0.0){
                fragColor += specular;
            }

            vec4 caustics = getCaustics(color, opaqueWorldPos);
            fragColor += clamp(caustics, 0.0, 1.0) * 2.0;
        }
    }
}
