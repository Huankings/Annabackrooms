#include spb-revamped:common

uniform sampler2D preSampler;
uniform sampler2D DiffuseSampler0;
uniform sampler2D TotalDepth;
uniform sampler2D HandDepth;
uniform sampler2D MidSampler;
uniform sampler2D VhsNoise;
uniform sampler2D NoEscape;
uniform sampler2D CreepyFace1Image;
uniform sampler2D CreepyFace2Image;

uniform float GameTime;

uniform int youCantEscape;
uniform int Jumpscare;
uniform int CreepyFace1;
uniform int CreepyFace2;
uniform vec2 Rand;

uniform mat4 prevViewMat;
uniform mat4 prevProjMat;
uniform vec3 prevCameraPos;
uniform float MotionBlurStrength;
uniform float DistortionStrength;
uniform int RenderProfile;
uniform int HasHistory;
uniform float SeaDepth;

in vec2 texCoord;
out vec4 fragColor;

//Parts of this code from: https://agatedragon.blog/2023/12/24/barrel-distortion-shader/
//and https://www.shadertoy.com/view/XtlSD7
vec2 BarrelDistortionCoordinates(vec2 uv) {
    vec2 pos = 2.0f * uv - 1.0f;

    float len = distance(pos, vec2(0.0f));
    len = pow(len/1.5f, 1.0f) * DistortionStrength;

    pos = pos + pos * len * len;

    pos = 0.5f * (pos + 1.0f);

    return pos;
}

vec4 Viginette(vec2 uv){
    uv = 2.0f * uv - 1.0f;
    float disty = abs(distance(1*uv, vec2(0,0))-2);
    uv = 0.5f * (uv + 1.0f);
    return vec4(disty);
}

void main() {

    vec2 uv = BarrelDistortionCoordinates(texCoord);
    //    vec2 uv = texCoord;

    vec4 blur3 = texture(DiffuseSampler0, uv);
    #ifdef MOTION_BLUR
    if (HasHistory != 0 && youCantEscape == 0 && Jumpscare == 0 && texture(HandDepth, uv).r >= 1.0) {
        vec3 pos = viewPosFromDepthSample(texture(TotalDepth, uv).r, uv);
        vec3 previous = viewToPlayerSpace(pos) - (prevCameraPos - VeilCamera.CameraPosition);
        vec3 previousView = (prevViewMat * vec4(previous, 1.0)).xyz;
        vec2 delta = (projectAndDivide(VeilCamera.ProjMat, pos).xy - projectAndDivide(prevProjMat, previousView).xy)
                     * (MotionBlurStrength * 0.25);
        // 依据屏幕实际移动的像素数选择采样量，保持曝光和原有拖影长度。
        float pixels = length(delta * vec2(textureSize(DiffuseSampler0, 0)));
        if (pixels > 0.25 && previousView.z < -0.001) {
            int taps = RenderProfile == 0 ? 50 : clamp(int(ceil(pixels * 2.0)), 3, RenderProfile == 1 ? 16 : 8);
            blur3 = vec4(0.0);
            for (int i = 0; i < taps; i++) {
                float x = float(i) * (2.0 / float(taps)) - 1.0;
                blur3 += textureLod(DiffuseSampler0, uv - delta * x, 0.0);
            }
            blur3 /= float(taps);
        }
    }
    #endif
    if(youCantEscape == 0) {
        fragColor = blur3;
    } else {
        vec2 uv2 = vec2(uv.x + octave(uv.y + GameTime * 2000.0) * 0.01, uv.y);

        vec2 offset = uv2 + ((hash12(uv2 * 260.23535 + GameTime * 70.0)) * 0.005) + ((hash12(vec2(GameTime * 4562.0))) * 0.01);

        float red = texture(NoEscape, offset + 0.001).r;
        float green = texture(NoEscape, offset - 0.001).g;
        float blue = texture(NoEscape, offset).b;


        fragColor = vec4(red, green, blue, 1.0);
    }

    if(Jumpscare == 1) {
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);

        if(CreepyFace1 == 1) {
            fragColor = texture(CreepyFace1Image, texCoord);
        }

        if(CreepyFace2 == 1) {
            fragColor = texture(CreepyFace2Image, texCoord + Rand * 0.01) + Rand.x;
        }
    }

    // 第 7 层的远距消光独立于池室折射。用已合成的深度限制 PBR、发光部件与实体，
    // 避免深海灯点穿过整个山体，手持装备和复活动画保持原色。
    if (SeaDepth >= 0.0 && youCantEscape == 0 && Jumpscare == 0 && texture(HandDepth, uv).r >= 1.0) {
        float distanceToSurface = length(viewPosFromDepthSample(texture(TotalDepth, uv).r, uv));
        float light = clamp(1.0 - SeaDepth / 64.0, 0.0, 1.0);
        float end = mix(15.0, 37.0, light);
        vec3 oceanColor = mix(vec3(0.002, 0.009, 0.015), vec3(0.043, 0.163, 0.224), light);
        fragColor.rgb = mix(fragColor.rgb * vec3(0.80 + 0.17 * light, 0.95, 1.0),
                            oceanColor, smoothstep(1.5, end, distanceToSurface));
    }

    //VHS POSST EFFECTS

    fragColor.rgb = rgb2yuv(fragColor.rgb);
    fragColor.rgb += (fragColor.rgb * vec3((hash12(uv * 260.23535 + GameTime * 70.0) + hash12(uv * 737.36346 + GameTime * 100.0)) * 2.0 - 1.0)) * 0.05;
    fragColor.r += step(0.99994, (hash12(uv * 260.23535 + GameTime * 70.0))) * 10.0;
    vec2 vhsNoise = texture(VhsNoise, vec2(uv.x - GameTime * 3000.0, uv.y + GameTime * 5000.0)).gb * 0.1;
    fragColor.gb += vec2(vhsNoise.x * 0.9, vhsNoise.y * 0.9) * 0.2;
    // 直出到 Veil 的浮点目标时同样执行原 RGBA8 中转贴图的范围限制。
    fragColor.rgb = clamp(yuv2rgb(fragColor.rgb), 0.0, 1.0);
}
