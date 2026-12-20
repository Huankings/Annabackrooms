package annina.render;

import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormatElement;

/** 1.21 的顶点格式以元素 id 分配位掩码，材质参数打包成一个 vec4。 */
public final class VertexFormats {
    private VertexFormats() {}

    public static final VertexFormatElement MATERIAL = register(1);
    public static final VertexFormatElement PBR_PARAMS = register(4);
    public static final VertexFormat BLOCKS = terrain("Material", MATERIAL);
    public static final VertexFormat PBR = terrain("PbrParams", PBR_PARAMS);

    private static VertexFormatElement register(int size) {
        for (int id = 6; id < 32; id++) {
            if (VertexFormatElement.get(id) == null) {
                return VertexFormatElement.register(id, 0, VertexFormatElement.ComponentType.FLOAT,
                        VertexFormatElement.Usage.GENERIC, size);
            }
        }
        throw new IllegalStateException("No free vertex attribute for Backrooms materials");
    }

    private static VertexFormat terrain(String name, VertexFormatElement element) {
        return VertexFormat.builder().add("Position", VertexFormatElement.POSITION)
                .add("Color", VertexFormatElement.COLOR).add("UV0", VertexFormatElement.UV_0)
                .add("UV2", VertexFormatElement.UV_2).add("Normal", VertexFormatElement.NORMAL)
                .skip(1).add(name, element).build();
    }
}
