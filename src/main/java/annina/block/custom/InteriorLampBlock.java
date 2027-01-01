package annina.block.custom;

import annina.block.entity.InteriorLampEntity;
import annina.init.BackroomsLevels;
import annina.init.InteriorBlocks;
import annina.init.ModBlockEntities;
import annina.world.levels.BackroomsLevelWithLights;
import net.minecraft.block.*;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/** 灯盘、笼灯和壁灯的公共部分。原版亮度与 Veil 共用 LIT，关闭 VHS 时也能看到停电。 */
public final class InteriorLampBlock extends FixtureBlock implements BlockEntityProvider {
    public static final BooleanProperty LIT = Properties.LIT;

    public InteriorLampBlock(Settings settings, InteriorBlocks.Fixture spec) {
        super(settings, spec);
        setDefaultState(getDefaultState().with(LIT, true));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        super.appendProperties(builder);
        builder.add(LIT);
    }

    public static boolean powered(World world) {
        if (world.getRegistryKey() != BackroomsLevels.LEVEL3_WORLD_KEY) return true;
        var state = BackroomsLevels.LEVEL3_BACKROOMS_LEVEL.getLightState();
        return state == BackroomsLevelWithLights.LightState.ON
                || (state == BackroomsLevelWithLights.LightState.FLICKER && world.getTime() % 17 >= 4);
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new InteriorLampEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
        if (type != ModBlockEntities.INTERIOR_LAMP || (!world.isClient && world.getRegistryKey() != BackroomsLevels.LEVEL3_WORLD_KEY)) {
            return null;
        }
        return (level, pos, current, lamp) -> ((InteriorLampEntity) lamp).tick(level, pos, current);
    }
}
