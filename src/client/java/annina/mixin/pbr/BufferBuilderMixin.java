package annina.mixin.pbr;

import annina.mixininterfaces.BlockMaterial;
import annina.render.VertexFormats;
import annina.render.pbr.BlockIdMap;
import annina.render.pbr.PbrRegistry;
import net.minecraft.block.Block;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormatElement;
import net.minecraft.client.render.VertexConsumer;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BufferBuilder.class)
public abstract class BufferBuilderMixin implements BlockMaterial {
    @Shadow @Final private VertexFormat format;
    @Shadow protected abstract long beginElement(VertexFormatElement element);
    @Unique private int backrooms$id = -1;
    @Unique private PbrRegistry.PbrMaterial backrooms$material;

    @Override
    public void setCurrentBlock(Block block) {
        // 同一方块的所有面共享材质。缓存只属于当前构建线程的 BufferBuilder。
        if (format == VertexFormats.BLOCKS) {
            backrooms$id = block == null ? -1 : BlockIdMap.getBlockID(block);
        } else if (format == VertexFormats.PBR) {
            backrooms$material = block == null ? null : PbrRegistry.getMaterial(block);
        }
    }

    // 1.21 在写下一个顶点时自动提交上一个顶点，此时区块的方块状态可能已经改变。
    // 紧跟法线写入材质，只处理本模组为地形创建的格式。
    @Inject(method = "normal", at = @At("RETURN"))
    private void backrooms$material(float x, float y, float z, CallbackInfoReturnable<VertexConsumer> cir) {
        if (format == VertexFormats.BLOCKS) {
            long address = beginElement(VertexFormats.MATERIAL);
            if (address != -1L) MemoryUtil.memPutFloat(address, backrooms$id);
        } else if (format == VertexFormats.PBR) {
            long address = beginElement(VertexFormats.PBR_PARAMS);
            if (address == -1L) return;
            PbrRegistry.PbrMaterial material = backrooms$material;
            MemoryUtil.memPutFloat(address, material == null ? 1f : material.zoom());
            MemoryUtil.memPutFloat(address + 4, material == null ? 16f : material.textureResolution());
            MemoryUtil.memPutFloat(address + 8, material != null && material.enableHeight() ? 1f : 0f);
            MemoryUtil.memPutFloat(address + 12, material == null ? 0f : material.depthMultiplier());
        }
    }
}
