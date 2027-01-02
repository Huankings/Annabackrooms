package annina.mixin.pbr;

import annina.render.RenderLayers;
import annina.render.VertexFormats;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.chunk.SectionBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SectionBuilder.class)
public class ChunkBuilderMixin {
    @ModifyExpressionValue(method = "beginBufferBuilding", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/render/VertexFormats;POSITION_COLOR_TEXTURE_LIGHT_NORMAL:Lnet/minecraft/client/render/VertexFormat;"))
    private VertexFormat backrooms$terrainFormat(VertexFormat vanilla, @Local(argsOnly = true) RenderLayer layer) {
        if (layer == RenderLayers.getPbrLayer()) return VertexFormats.PBR;
        if (layer == RenderLayers.POOL_SURFACE) return net.minecraft.client.render.VertexFormats.POSITION;
        if (layer == RenderLayer.getSolid() || layer == RenderLayer.getCutout()
                || layer == RenderLayer.getCutoutMipped()) return VertexFormats.BLOCKS;
        return vanilla;
    }
}
