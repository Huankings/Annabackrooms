package annina.block.custom;

import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;

/**
 * 洪水格显示为真实的静水并参与游泳、含氧和雾效。它不排入原版扩散队列，
 * 退潮时能通过唯一方块 ID 精确回收，不删除玩家放下的水、箱子或者路标。
 */
public final class FloodWaterBlock extends Block {
    public FloodWaterBlock() {
        super(Settings.copy(Blocks.WATER).noCollision().nonOpaque().dropsNothing().strength(-1, 3600000));
    }

    @Override protected FluidState getFluidState(BlockState state) { return Fluids.WATER.getStill(false); }
    @Override protected BlockRenderType getRenderType(BlockState state) { return BlockRenderType.INVISIBLE; }
}
