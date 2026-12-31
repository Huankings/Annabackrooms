#include spb-revamped:shadows


//Conversions from https://www.shadertoy.com/view/3lycWz
vec3 rgb2yuv(vec3 rgb){
    float y = 0.299*rgb.r + 0.587*rgb.g + 0.114*rgb.b;
    return vec3(y, 0.493*(rgb.b-y), 0.877*(rgb.r-y));
}

vec3 yuv2rgb(vec3 yuv){
    float y = yuv.x;
    float u = yuv.y;
    float v = yuv.z;

    return vec3(
    y + 1.0/0.877*v,
    y - 0.39393*u - 0.58081*v,
    y + 1.0/0.493*u
    );
}

//Because for some reason clamp doesn't work on some GPUs
float specialClamp(float a, float b, float c){
    if(c > b){
        return b;
    }
    else if(c < a){
        return a;
    }

    return c;
}

float specialClamp2(float c, float a, float b){
    if(c > b){
        return b;
    }
    else if(c < a){
        return a;
    }

    return c;
}

const mat3 weight = mat3(
    0.0778,	0.1233,	0.0778,
    0.1233,	0.1953,	0.1233,
    0.0778,	0.1233,	0.0778
);

const float weight2[9] = float[](
    0.0002,	0.0060,	0.0606,	0.2417,	0.3829,	0.2417,	0.0606,	0.0060,	0.0002
);


// 高光图集只写入下半区。保留跨边缘的四行，越界时按黑色处理。
vec4 blurHighlights(sampler2D source, ivec2 axis) {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    ivec2 size = textureSize(source, 0);
    if (pixel.y > size.y / 2 + 4) return vec4(0.0);
    vec4 sum = vec4(0.0);
    for (int i = -4; i <= 4; i++) {
        ivec2 p = pixel + axis * i;
        if (all(greaterThanEqual(p, ivec2(0))) && all(lessThan(p, size)))
            sum += texelFetch(source, p, 0) * weight2[i + 4];
    }
    return sum;
}

vec4 blur(float kernalSize, float offset, sampler2D textureSampler, vec2 texCoord){
    vec4 blur = vec4(0.0);
    float halfSize = (kernalSize - 1.0) / 2.0;
    float coeff = 1.0 / (kernalSize * kernalSize);
    vec2 dx = vec2(offset, 0.0);
    vec2 dy = vec2(0.0, offset);

    for (float x = -halfSize; x <= halfSize; x++) {
        blur += (coeff) * texture(textureSampler, texCoord + x * dx);
        blur += (coeff) * texture(textureSampler, texCoord + x * dy);
    }
    return blur * 2;
}

bool ddaRayMarch(vec3 offset, vec3 pos, mat4 viewMatrix, mat4 orthographMatrix, sampler2D ShadowSampler){
    // 射线参数 0 是表面，1 是灯心。每步只比较下一个格面，不再重建射线位置并求长度。
    vec3 stepDir = sign(offset);
    vec3 delta = 1.0 / max(abs(offset), vec3(1e-8));
    vec3 next = mix(fract(pos), 1.0 - fract(pos), greaterThanEqual(offset, vec3(0))) * delta;
    vec3 center = floor(pos) + 0.5 - VeilCamera.CameraPosition;
    for (int i = 0; i < 20; i++) {
        vec3 projected = getShadowCoords(center, viewMatrix, orthographMatrix);
        if (projected.z > textureLod(ShadowSampler, projected.xy, 0.0).r) return true;
        float t = min(next.x, min(next.y, next.z));
        if (t > 1.0) break;
        vec3 crossed = step(next, vec3(t));
        center += stepDir * crossed;
        next += delta * crossed;
    }
    return false;
}
float random (vec2 st) {
    float p = fract(sin(dot(st.xy,vec2(0.0,300.233))));
    return p;
}


//Hash Functions from https://www.shadertoy.com/view/4djSRW
float hash12(vec2 p){
    vec3 p3  = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

vec2 hash22(vec2 p){
    vec3 p3 = fract(vec3(p.xyx) * vec3(.1031, .1030, .0973));
    p3 += dot(p3, p3.yzx+33.33);
    return fract((p3.xx+p3.yz)*p3.zy);
}

vec2 hash2d(vec2 p){
    vec3 p3 = fract(vec3(p.xyx));
    p3 += dot(p3, p3.yzx+19.19);
    return fract((p3.xx+p3.yz)*p3.zy);
}

float octave(float x){
    return mod(sin(x * 2.0) * sin(x * 4.0) * sin(x * 32.0), 1.0);
}

//https://github.com/ComplementaryDevelopment/ComplementaryReimagined/blob/e47b8cf55562bcfacee930fb26ee77978e6035d7/shaders/lib/util/reprojection.glsl
vec2 Reproject(vec3 pos, vec3 prevCameraPos, mat4 previousModelView, mat4 previousProjection) {
    pos = pos * 2.0 - 1.0;

    vec4 viewPosPrev = VeilCamera.IProjMat * vec4(pos, 1.0);
    viewPosPrev /= viewPosPrev.w;
    viewPosPrev = VeilCamera.IViewMat * viewPosPrev;

    vec3 cameraOffset = VeilCamera.CameraPosition - VeilCamera.CameraPosition;

    vec4 previousPosition = viewPosPrev + vec4(cameraOffset, 0.0);
    previousPosition = previousModelView * previousPosition;
    previousPosition = previousProjection * previousPosition;
    return previousPosition.xy / previousPosition.w * 0.5 + 0.5;
//        return vec2(previousPosition.xy);
}

vec2 getVelocity(vec3 pos, vec3 prevCameraPos, mat4 previousModelView, mat4 previousProjection){
    vec2 prevCoord = Reproject(pos, prevCameraPos, previousModelView, previousProjection);
    return pos.xy - prevCoord;
}


//Coordinate space transformations
//https://shaderlabs.org/mw/images/5/5a/Space_conversion_cheat_sheet.png

vec3 projectAndDivide(mat4 projMat, vec3 position){
    vec4 homogeneousPos = projMat * vec4(position, 1.0);
    return homogeneousPos.xyz / homogeneousPos.w;
}

vec3 projectAndDivideDir(mat4 projMat, vec3 position){
    vec4 homogeneousPos = projMat * vec4(position, 0.0);
    return homogeneousPos.xyz / homogeneousPos.w;
}

vec3 worldToScreenSpace(vec3 worldPos) {
    vec3 feetPlayerPos = worldPos - VeilCamera.CameraPosition;
    vec3 viewPos = (VeilCamera.ViewMat * vec4(feetPlayerPos, 1.0)).xyz;
    vec3 ndcPos = projectAndDivide(VeilCamera.ProjMat, viewPos);
    return ndcPos * 0.5 + 0.5;
}

const float pi = 3.14159265;
float atan2(float y, float x) {
    if (x > 0.0) {
        return atan(y / x);
    }
    else if (x == 0.0) {
        if (y > 0.0) {
            return pi / 2.0;
        }
        else if (y < 0.0) {
            return -(pi / 2.0);
        }
        else {
            return 0.0;
        }
    }
    else { //(x < 0.0)
        if (y >= 0.0) {
            return atan(y / x) + pi;
        }
        else {
            return atan(y / x) - pi;
        }
    }
}
