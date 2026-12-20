#include veil:deferred_utils

uniform float GameTime;
uniform int NumOfInstances;

in vec3 localPos;
in vec3 normal;
flat in int InstanceNum;

out vec4 fragColor;

void main() {
    vec3 startColor = vec3(0.0, 0.0, 0.0);
    vec3 endColor = vec3(0.1, 0.1, 0.1);
    #ifdef LEVEL324
        startColor = vec3(0.3, 0.3, 0.3);
        endColor = vec3(0.5, 0.5, 0.5);
    #endif

    vec3 color = mix(startColor, endColor, min(1, (InstanceNum / NumOfInstances) / 10));
    // #veil:albedo
    vec4 surface = vec4(color, 1.0);
    // #veil:normal
    vec3 surfaceNormal = normalize((vec4(worldToViewSpaceDirection(normal), 1.0)).xyz);
    // #veil:debug
    vec4 materialId = vec4(float(0), 0.0, 0.0, 1.0);
    fragColor = vec4(surface.rgb * (vec3(1.0)), surface.a);
}
