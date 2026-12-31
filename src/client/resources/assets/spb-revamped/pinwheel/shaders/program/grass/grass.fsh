#include veil:deferred_utils

uniform sampler2D WindNoise;
uniform float GameTime;
uniform float grassHeight;


//out vec4 fragColor;
in vec3 localPos;
in vec3 normal;


float getGrassHeightGradient(float height){
    return height / grassHeight;
}

out vec4 fragColor;

void main() {
//    discard;
    vec3 worldPos = localPos + VeilCamera.CameraPosition;
    float grassGradient = getGrassHeightGradient(worldPos.y - 31);
    vec3 grassColor = mix(vec3(0.0, 0.3, 0.0), vec3(0.6, 0.7, 0.0)*0.8, grassGradient);


    if (grassHeight > 1.0) {
        grassGradient = getGrassHeightGradient(worldPos.y - (31+34));
        grassColor = mix(vec3(0.3, 0.2, 0.1), vec3(0.4, 0.2, 0.0)*0.8, grassGradient);
    }
    float occlusionFactor = clamp(grassGradient, 0.2, 1.0);


//    fragColor = vec4(grassColor * occlusionFactor, 1.0);
    // #veil:albedo
    vec4 surface = vec4(grassColor * occlusionFactor, 1.0);
    // #veil:normal
    vec3 surfaceNormal = normalize((vec4(worldToViewSpaceDirection(normal), 1.0)).xyz);
    // #veil:debug
    vec4 materialId = vec4(float(0), 0.0, 0.0, 1.0);
    fragColor = vec4(surface.rgb * (vec3(1.0)), surface.a);
}
