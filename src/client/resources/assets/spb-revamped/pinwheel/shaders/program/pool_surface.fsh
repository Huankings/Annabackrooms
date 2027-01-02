layout(location = 0) out vec4 fragColor;

void main() {
    // R8 保存几何覆盖，深度附件由光栅化阶段写入。后处理再判断水面是否被前景挡住。
    fragColor = vec4(1.0);
}
