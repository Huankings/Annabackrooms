uniform float DistortionStrength;
out vec2 texCoord;

void main() {
    vec2 uv = vec2(gl_VertexID & 1, gl_VertexID & 2) * 1.5;
    gl_Position = vec4(2.0 * uv - 1.0, 0.0, 1.0);
    texCoord = (uv - 0.5) * mix(1.0, 0.70, DistortionStrength) + 0.5;
}
