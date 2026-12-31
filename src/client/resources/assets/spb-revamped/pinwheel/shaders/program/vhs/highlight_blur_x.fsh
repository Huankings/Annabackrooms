#include spb-revamped:common

uniform sampler2D DiffuseSampler0;
out vec4 fragColor;

void main() {
    fragColor = blurHighlights(DiffuseSampler0, ivec2(1, 0));
}
