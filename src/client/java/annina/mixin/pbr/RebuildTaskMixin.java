package annina.mixin.pbr;

import annina.mixininterfaces.BlockMaterial;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.chunk.SectionBuilder;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SectionBuilder.class)
public class RebuildTaskMixin {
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
