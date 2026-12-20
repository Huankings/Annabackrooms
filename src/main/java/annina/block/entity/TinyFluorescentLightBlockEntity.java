package annina.block.entity;


import annina.block.custom.TinyFluorescentLightBlock;
import annina.init.BackroomsLevels;
import annina.init.ModBlockEntities;
import annina.init.ModBlocks;
import annina.world.levels.BackroomsLevelWithLights;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;



public class TinyFluorescentLightBlockEntity extends BlockEntity {
    BlockState currentState;
    public boolean playingSound;
    public boolean prevOn;
    public final int randInt;
    public int ticks = 0;
    public final Random random = Random.create();

    public TinyFluorescentLightBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TINY_FLUORESCENT_LIGHT_BLOCK_ENTITY, pos, state);
        java.util.Random random = new java.util.Random();

        this.currentState = state;
        this.playingSound = false;
        this.randInt = random.nextInt(1,8);
    }

    @Override
    public void markRemoved() {
        if (world != null && world.isClient) LightHooks.remove.accept(this);
        super.markRemoved();
    }

    public void tick(World world, BlockPos pos, BlockState state) {
        if (world.getBlockState(pos).getBlock() != ModBlocks.TINY_FLUORESCENT_LIGHT) {
            return;
        }





        this.currentState = state;
        if (world.isClient) {
            LightHooks.tick.update(world, pos, state, this);
        }

        if (ticks > 100) {
            ticks = 1;
        }

        // 1.21.1 以属性对象为键，同名的普通荧光灯属性不能跨方块读取。
        prevOn = state.get(TinyFluorescentLightBlock.ON);
    }

    public BlockState getCurrentState() {
        return this.currentState;
    }

    public boolean isPlayingSound() {
        return playingSound;
    }

    public void setPlayingSound(boolean playingSound) {
        this.playingSound = playingSound;
    }
}
