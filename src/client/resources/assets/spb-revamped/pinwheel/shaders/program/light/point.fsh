#include spb-revamped:common
#include veil:light

in vec3 lightPos;
in vec3 lightColor;
in float radius;

uniform sampler2D VeilDynamicAlbedoSampler;
uniform sampler2D VeilDynamicNormalSampler;
uniform sampler2D DiffuseDepthSampler;
uniform sampler2D ShadowSampler;

uniform mat4 viewMatrix;
uniform mat4 orthographMatrix;
uniform vec2 ScreenSize;
out vec4 fragColor;

void main() {
    vec2 uv = gl_FragCoord.xy / ScreenSize;
    vec4 albedo = texture(VeilDynamicAlbedoSampler, uv);
    if (albedo.a == 0.0) discard;
    vec3 pos = viewToWorldSpace(viewPosFromDepth(texture(DiffuseDepthSampler, uv).r, uv));
    vec3 offset = lightPos - pos;
    float dist = length(offset);
    if (dist >= radius) discard;
    vec3 normal = texture(VeilDynamicNormalSampler, uv).xyz;
    vec3 worldNormal = viewToWorldSpaceDirection(normal);
    vec3 lightDir = worldToViewSpaceDirection(offset / max(dist, 0.0001));
    float lambert = clamp(dot(normal, lightDir), 0.0, 1.0);
    float diffuse = (lambert + MINECRAFT_AMBIENT_LIGHT) / (1.0 + MINECRAFT_AMBIENT_LIGHT);
    vec3 color = mix(albedo.rgb, vec3(1.0), 0.1) * lightColor * diffuse * attenuate_no_cusp(dist, radius);

    if (pos.y <= 30.6 && pos.y >= -19.5 && lightPos.y >= 20.5) {
        vec3 tangent = normalize(cross(worldNormal, normalize(vec3(1.0))));
        vec3 bitangent = normalize(cross(worldNormal, tangent));
        vec2 jitter = (hash22(uv * 453.346) * 2.0 - 1.0) * 0.01;
        vec3 ray = pos + 0.009 * worldNormal + tangent * jitter.x + bitangent * jitter.y;
        if (ddaRayMarch(offset, ray, viewMatrix, orthographMatrix, ShadowSampler)) color *= 0.08;
    }
    fragColor = vec4(color, albedo.a);
}
