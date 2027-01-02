package annina.mixin.pbr;

import annina.init.BackroomsLevels;
import annina.mixininterfaces.BlockMaterial;
import annina.render.RenderLayers;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumers;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.chunk.BlockBufferAllocatorStorage;
import net.minecraft.client.render.chunk.SectionBuilder;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@Mixin(SectionBuilder.class)
public abstract class RebuildTaskMixin {
    @Shadow protected abstract BufferBuilder beginBufferBuilding(Map<RenderLayer, BufferBuilder> buffers,
            BlockBufferAllocatorStorage allocators, RenderLayer layer);

    // 1.21.1 的水和染色玻璃共用半透明图层，只有 renderFluid 这一步能准确区分水与方块模型。
    // 直接分发同一组顶点，保留原版流体高度、侧面裁剪和含水方块形状，不再遍历一次邻居。
    // 即使当前关闭 VHS 也保留池室的水面网格，重新开启时无需重建已加载的区块。
    @WrapOperation(method = "build", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/block/BlockRenderManager;renderFluid(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/BlockRenderView;Lnet/minecraft/client/render/VertexConsumer;Lnet/minecraft/block/BlockState;Lnet/minecraft/fluid/FluidState;)V"))
    private void annina$poolWater(BlockRenderManager manager, BlockPos pos, BlockRenderView view,
            VertexConsumer vertices, BlockState state, FluidState fluid, Operation<Void> original,
            @Local(argsOnly = true) BlockBufferAllocatorStorage allocators,
            @Local Map<RenderLayer, BufferBuilder> buffers) {
        if (view instanceof ChunkRendererRegionAccessor region
                && region.annina$getRegionWorld().getRegistryKey() == BackroomsLevels.POOLROOMS_WORLD_KEY
                && fluid.isIn(FluidTags.WATER)) {
            // 两个缓冲都属于本次建网任务，由原版统一封装、交给渲染线程上传并随区块释放。
            var surface = beginBufferBuilding(buffers, allocators, RenderLayers.POOL_SURFACE);
            vertices = VertexConsumers.union(vertices, surface);
        }
        original.call(manager, pos, view, vertices, state, fluid);
    }

    @WrapOperation(method = "build", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/block/BlockRenderManager;renderBlock(Lnet/minecraft/block/BlockState;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/BlockRenderView;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;ZLnet/minecraft/util/math/random/Random;)V"))
    private void backrooms$bindMaterial(BlockRenderManager manager, BlockState state, BlockPos pos,
            BlockRenderView world, MatrixStack matrices, VertexConsumer vertices, boolean cull, Random random,
            Operation<Void> original) {
        if (vertices instanceof BlockMaterial material) material.setCurrentBlock(state.getBlock());
        try {
            original.call(manager, state, pos, world, matrices, vertices, cull, random);
        } finally {
            if (vertices instanceof BlockMaterial material) material.setCurrentBlock(null);
        }
    }
}
