package annina.block.custom;

import annina.init.InteriorBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Waterloggable;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;

/** 仅水下设施和出水绳梯需要含水属性，单独的子类避免给旧室内家具增加存档状态。 */
class WetFixture extends FixtureBlock implements Waterloggable {
    WetFixture(Settings settings, InteriorBlocks.Fixture spec) {
        super(settings, spec);
        setDefaultState(getDefaultState().with(Properties.WATERLOGGED, false));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        super.appendProperties(builder);
        builder.add(Properties.WATERLOGGED);
    }

    static BlockState preserveWater(BlockState state, World world, BlockPos at) {
        return state.with(Properties.WATERLOGGED, world.getFluidState(at).isOf(Fluids.WATER));
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext context) {
        var block = super.getPlacementState(context);
        return block == null ? null : preserveWater(block, context.getWorld(), context.getBlockPos());
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.get(Properties.WATERLOGGED) ? Fluids.WATER.getStill(false) : super.getFluidState(state);
    }

    @Override
    protected BlockState getStateForNeighborUpdate(BlockState state, Direction direction, BlockState neighbor,
                                                   WorldAccess world, BlockPos pos, BlockPos other) {
        // 保留原版水体的更新节奏。区块首次写入不触发此处，水线由生成器和模板显式给出。
        if (state.get(Properties.WATERLOGGED)) world.scheduleFluidTick(pos, Fluids.WATER, Fluids.WATER.getTickRate(world));
        return super.getStateForNeighborUpdate(state, direction, neighbor, world, pos, other);
    }
}
