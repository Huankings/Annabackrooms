#include spb-revamped:sky

uniform sampler2D Sampler0;
uniform sampler2D CloudNoise1;
uniform sampler2D CloudNoise2;

uniform float GameTime;
uniform vec2 ScreenSize;
uniform float sunsetTimer;

in vec3 normal;

out vec4 fragColor;

void main() {
    vec2 screenUv = gl_FragCoord.xy / ScreenSize;
    vec4 color = vec4(0.0);

    //If inside the screen
    if(screenUv.x >= 0.0 && screenUv.x <= 1.0 && screenUv.y >= 0.0 && screenUv.y <= 1.0) {
        color = getSky(screenUv, sunsetTimer, GameTime, CloudNoise1, CloudNoise2);
    }

    // #veil:albedo
    vec4 surface = vec4(color.rgb, 1.0);
    // #veil:normal
    vec3 surfaceNormal = normalize((vec4(normal.rgb, 1.0)).xyz);
    // #veil:debug
    vec4 materialId = vec4(float(15), 0.0, 0.0, 1.0);
    fragColor = vec4(surface.rgb * (vec3(1.0)), surface.a);
}
