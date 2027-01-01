package annina.block.entity;

import annina.block.custom.InteriorLampBlock;
import annina.init.ModBlockEntities;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** 只给真实灯具创建光源，墙纸、家具、机器上的指示灯无需方块实体。 */
public final class InteriorLampEntity extends BlockEntity {
    public InteriorLampEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.INTERIOR_LAMP, pos, state);
    }

    public void tick(World level, BlockPos pos, BlockState current) {
        if (level.isClient) {
            LightHooks.tick.update(level, pos, current, this);
            return;
        }
        // 大面积停电按坐标分摊至四个 tick；区块停电期间卸载也能在重新加载后自动恢复。
        if (((level.getTime() + pos.getX() + pos.getZ()) & 3) != 0) return;
        boolean lit = InteriorLampBlock.powered(level);
        if (current.get(InteriorLampBlock.LIT) != lit) {
            level.setBlockState(pos, current.with(InteriorLampBlock.LIT, lit), Block.NOTIFY_LISTENERS);
        }
    }

    @Override
    public void markRemoved() {
        if (world != null && world.isClient) LightHooks.remove.accept(this);
        super.markRemoved();
    }
}
