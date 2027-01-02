#include spb-revamped:puddles
#include veil:blend


#define OFFSET vec2(0.1965249, 0.6546237)

uniform sampler2D DiffuseSampler0;
uniform sampler2D DiffuseSampler2;
uniform sampler2D DepthSampler;
uniform sampler2D TransparentDepthSampler;
uniform sampler2D NormalSampler;
uniform sampler2D HandSampler;
uniform sampler2D HandDepth;
uniform sampler2D WaterSampler;
uniform sampler2D NoiseTexture;
uniform sampler2D NoiseTexture2;
uniform sampler2D FogTexture;

uniform sampler2D ShadowSampler;
uniform sampler2D OpaqueMatSampler;
uniform sampler2D OpaqueAlbedoSampler;
uniform sampler2D CloudNoise1;
uniform sampler2D CloudNoise2;

uniform mat4 viewMatrix;
uniform int ShadowToggle;
uniform mat4 orthographMatrix;
uniform vec2 ScreenSize;
uniform vec2 Velocity;
uniform int FogToggle;
uniform int blackScreen;
uniform int TogglePuddles;
uniform int RenderProfile;
uniform int HasPoolWater;
uniform int PoolWaterReady;
uniform int IsOceanRoom;
uniform int IsKarst;
uniform int IsLevel324;
uniform int HasPoolShadow;
uniform float GameTime;
uniform float sunsetTimer;
uniform vec3 shadowColor;
uniform vec3 cameraBobOffset;

#define FOG_COLOR vec4(0.8, 0.8, 0.8, 1.0)


in vec2 texCoord;
out vec4 fragColor;

float map(vec3 p){
	return p.y - 21.75;
}

float noise3D(vec3 p){
	float z = p.z;
	vec2 z1 = (floor(z) * OFFSET + p.xz)/5.0;
	vec2 z2 = ((floor(z) + 1.0) * OFFSET + p.xz)/5.0;
	float n1 = texture(FogTexture, z1 + GameTime * 100.0).r;
	float n2 = texture(FogTexture, z2 + GameTime * 100.0).r;
	float ratio = fract(z);
	return mix(n1, n2, ratio);
}

void main() {
	if(blackScreen == 0){
		float handDepth = texture(HandDepth, texCoord).r;
		vec4 handColor = texture(HandSampler, texCoord);

		vec4 color = texture(DiffuseSampler0, texCoord);
		float depth = texture(DepthSampler, texCoord).r;
		float transparentDepth = texture(TransparentDepthSampler, texCoord).r;

		vec3 viewPos = viewPosFromDepth(depth, texCoord);
		vec3 transparentViewPos = viewPosFromDepth(transparentDepth, texCoord);

		float worldDepth = length(viewPos);
		vec4 normal = texture(NormalSampler, texCoord);



    int OpaqueMat = int(round(texture(OpaqueMatSampler, texCoord).r));


        // 入口地毯水层、洞湖和荧菌河独立采样本帧的透明深度。不能读取池室专用的折射缓冲。
        // 只对可见水面做屏幕空间反射，性能档跳过昂贵的光线步进。
        #if defined(BLOCK_REFLECTIONS) && defined(PUDDLES)
        if (RenderProfile != 2 && (IsOceanRoom != 0 || IsKarst != 0) && transparentDepth < depth
                && handDepth >= 1.0 && length(transparentViewPos) < 19.0) {
            vec3 top = viewToWorldSpace(transparentViewPos);
            bool roomWet = IsOceanRoom != 0 && abs(top.y - 194.02) < .085;
            bool caveWet = IsKarst != 0 && abs(top.y - 63.89) < .12;
            if (roomWet || caveWet) {
                vec2 ripple = texture(NoiseTexture2, top.xz * 0.041 + GameTime * vec2(9.0, 6.0)).rg - .5;
                vec3 n = normalize(vec3(ripple.x * .03, 1.0, ripple.y * .03));
                vec4 nView = vec4(worldToViewSpaceDirection(n), 1.0);
                float grazing = 1.0 - abs(dot(normalize(transparentViewPos), nView.xyz));
                vec4 reflected = getReflection(color, nView, transparentViewPos, cameraBobOffset, .004,
                                               DiffuseSampler0, TransparentDepthSampler);
                color.rgb = mix(color.rgb, clamp(reflected.rgb, 0.0, 1.8), .18 + .61 * grazing);
            }
        }
        #endif

		#ifdef BLOCK_REFLECTIONS
		if (OpaqueMat == 22) {
			color = getReflection(color, texCoord, vec4(worldToViewSpaceDirection(normalize(vec3(0.0,1.0,0.0))), 1.0), cameraBobOffset, DiffuseSampler0, TransparentDepthSampler, 1);
		}

		if (OpaqueMat == 23) {
			color = getReflection(color, texCoord, vec4(worldToViewSpaceDirection(normalize(vec3(0.0,1.0,0.0))), 1.0), cameraBobOffset, DiffuseSampler0, TransparentDepthSampler, 10);
		}

		if (OpaqueMat == 25) {
			color = getReflection(color, texCoord, vec4(worldToViewSpaceDirection(normalize(vec3(0.0,1.0,0.0))), 1.0), cameraBobOffset, DiffuseSampler0, TransparentDepthSampler, 1);
		}

		if (OpaqueMat == 26) {
			color = getReflection(color, texCoord, vec4(worldToViewSpaceDirection(normalize(vec3(0.0,1.0,0.0))), 1.0), cameraBobOffset, DiffuseSampler0, TransparentDepthSampler, 20);
		}
		#endif

		#ifdef PUDDLES
		if ((OpaqueMat < 4 || OpaqueMat > 7) || OpaqueMat == 22) {
			if (TogglePuddles == 1) {
                color = getPuddles(color, texCoord, vec4(worldToViewSpaceDirection(normalize(vec3(0.0,1.0,0.0))), 1.0), cameraBobOffset, DiffuseSampler0, TransparentDepthSampler, NoiseTexture, NoiseTexture2);
            }

            if (IsLevel324 != 0) {

            vec2[MAX_PUDDLE_CENTERS] puddleCenters = vec2[MAX_PUDDLE_CENTERS](
                vec2(300.0,  0.0),
                vec2(-300.0, 0.0),
                vec2(0.0,    300.0),
                vec2(0.0,   -300.0),
                vec2(150.0,  150.0),
                vec2(150.0, -150.0),
                vec2(-150.0, 150.0),
                vec2(-150.0,-150.0),
                vec2(100.0, 200.0),
                vec2(100.0, -200.0),
                vec2(-100.0, 200.0),
                vec2(-100.0, -200.0),
                vec2(200.0, 100.0),
                vec2(-200.0, 100.0),
                vec2(200.0, -100.0),
                vec2(-200.0, -100.0)
            );

            int puddleCentersCount = MAX_PUDDLE_CENTERS;

            color = getPuddlesFrFrFr(
            color,
            texCoord,
            vec4(worldToViewSpaceDirection(normalize(vec3(0.0,1.0,0.0))), 1),
            cameraBobOffset,
            DiffuseSampler0,
            TransparentDepthSampler,
            NoiseTexture,
            NoiseTexture2,
            1,
            .4,
            .7,
            .75,
            puddleCenters,
            puddleCentersCount);


            float depth = texture(DepthSampler, texCoord).r;
            vec3 viewSpace = viewPosFromDepth(depth, texCoord);
            vec3 worldSpace = viewToWorldSpace(viewSpace);

            if (!((worldSpace.z > 0 && worldSpace.z < 27) && (worldSpace.x > 33 && worldSpace.x < 56))) {
                    color = getPuddlesFrFr(
                    color,
                    texCoord,
                    vec4(worldToViewSpaceDirection(normalize(vec3(0.0,1.0,0.0))), 1.0),
                    cameraBobOffset, DiffuseSampler0,
                    TransparentDepthSampler,
                    NoiseTexture,
                    NoiseTexture2,
                    65,
                    .4,
                    .9,
                    .95);
            }

            }
		}
		#endif

		#ifdef LEVEL1_FOG
		vec3 ro = VeilCamera.CameraPosition;
		vec3 rd = normalize(viewToPlayerSpace(viewPos));
		float travDist = 0.0;
		vec4 col = vec4(0.0);
		bool inside = false;
		float fog = 0.0;
		vec3 p;
		if (FogToggle == 1) {
			//Raymarching
            int fogStride = RenderProfile == 0 ? 1 : (RenderProfile == 1 ? 2 : 4);
			for (int i = 0; i < 100; i++) {
				if (inside == false) {
					if (worldDepth > 500.0) {
						break;
					}

					p = ro + rd * travDist;
					float d = map(p);
					travDist += d;


					if (d < 0.001) {
						inside = true;
					}

				}
				else {
					float noise = noise3D(p);
                    int steps = min(fogStride, 100 - i);
					fog += 0.001 * noise * float(steps);
					p = ro + rd * travDist;
					travDist += 0.1 * float(steps);
                    i += steps - 1;
					if (travDist > worldDepth || fog >= 1.0 || travDist > 50.0 || p.y < 20.5) {
						break;
					}
				}
			}
			color.rgb = mix(color.rgb, FOG_COLOR.rgb, fog);
		}
		#endif

        // 本帧已完成池室背景和水面标记后方可合成，资源重载及窗口切换时保留原版场景。
        if (PoolWaterReady != 0) color.rgb = blend(color, texture(WaterSampler, texCoord));

		//Do this after the water
		#ifdef VOLUMETRIC_LIGHT
				if(OpaqueMat != 15 && HasPoolWater != 0) {
					color.rgb = getVolumetricLight(color, texCoord, transparentViewPos, ScreenSize, viewMatrix, orthographMatrix, ShadowSampler, sunsetTimer, shadowColor, HasPoolShadow, RenderProfile);
				}
		#endif

		//Emergency Light. Need this to get it to shine easier
		if(OpaqueMat == 19){
			vec4 testColor = texture(OpaqueAlbedoSampler, texCoord);

			//If the color is pure white
			if(testColor.r + testColor.g + testColor.b >= 3){
				color = testColor;
			} else if(testColor.r >= 1 && testColor.g + testColor.b <= 0) {
				color = vec4(1.0, 0.0, 0.0, 1.0);
			}
		}


		if (handDepth < 1.0){
			color = handColor;
		}

		fragColor = color;
	}else{
		fragColor = vec4(0.0,0.0,0.0,1.0);
	}
}
