// 区块网格中的 Normal 已经包含方块模型的旋转，尚未叠加玩家视角。
// 1.21.1 的镜头侧倾会进入投影矩阵，Veil 的逆视图矩阵不能直接抵消 NormalMat。
// 用原始法线选定唯一投射面，防止转头时把侧面的 UV 加到地板或天花板上。
vec2 projectFaceUV(vec3 p, vec3 faceNormal) {
    vec3 axis = abs(faceNormal);
    if (axis.y >= axis.x && axis.y >= axis.z) {
        return faceNormal.y > 0.0 ? vec2(p.x, -p.z) : p.xz;
    }
    if (axis.x >= axis.z) {
        return faceNormal.x > 0.0 ? vec2(-p.z, p.y) : p.zy;
    }
    return faceNormal.z > 0.0 ? p.xy : vec2(-p.x, p.y);
}
