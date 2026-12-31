#include spb-revamped:common

uniform sampler2D DiffuseSampler0;
out vec4 fragColor;

void main(){
    // 与原 9×9 核的权重和增益一致，横向中间结果以浮点精度保存。
    fragColor = blurHighlights(DiffuseSampler0, ivec2(0, 1)) * (25.0 / 81.0);
}
