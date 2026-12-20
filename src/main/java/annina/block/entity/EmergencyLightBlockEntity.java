package annina.block.entity;

import annina.init.ModBlockEntities;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

public class EmergencyLightBlockEntity extends BlockEntity {
    public final float randomOffset;
    public boolean initEmergencyLights = false;
    public boolean playingEmergencyAlarm = false;
    public boolean initNormalLights = false;


    public EmergencyLightBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.EMERGENCY_LIGHT_BLOCK_ENTITY, pos, state);
        this.randomOffset = Random.create().nextFloat() * 180;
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

    public void setEmergencyAlarm(boolean b) {
        this.playingEmergencyAlarm = b;
    }

}
