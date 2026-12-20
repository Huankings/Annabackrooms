package annina.block.entity;

import annina.init.ModBlockEntities;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

public class CeilingLightBlockEntity extends BlockEntity {
    public CeilingLightBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CEILING_LIGHT_BLOCK_ENTITY, pos, state);

    }

    @Override
    public void markRemoved() {
        if (world != null && world.isClient) LightHooks.remove.accept(this);
        super.markRemoved();
    }

    public void tick(World world, BlockPos pos, BlockState state) {
        if (!world.isClient) {
            return;
        }

        LightHooks.tick.update(world, pos, state, this);
    }
}
