package annina.world.events.level1;

import annina.entity.custom.SmilerEntity;
import annina.init.BackroomsLevels;
import annina.init.ModEntities;
import annina.init.ModSounds;
import annina.world.events.AbstractEvent;
import annina.world.levels.BackroomsLevelWithLights;
import annina.world.levels.custom.Level1BackroomsLevel;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.List;

public class Level1Blackout extends AbstractEvent {
    private int smilerSpawnDelay = 80;

    @Override
    public void init(World world) {
        if (!((BackroomsLevels.getLevel(world).orElse(BackroomsLevels.OVERWORLD_REPRESENTING_BACKROOMS_LEVEL)) instanceof Level1BackroomsLevel level)) {
            return;
        }

        if(level.getLightState() != BackroomsLevelWithLights.LightState.BLACKOUT) {
            level.setLightState(BackroomsLevelWithLights.LightState.BLACKOUT);
            playSound(world, ModSounds.LIGHTS_OUT);
        }
    }

    @Override
    public void ticks(int ticks, World world) {
        if (world.getRegistryKey() != BackroomsLevels.LEVEL1_WORLD_KEY) {
            return;
        }

        List<? extends PlayerEntity> playerList = world.getPlayers();

        this.smilerSpawnDelay--;

        if (this.smilerSpawnDelay >= 0) {
            return;
        }
        for (PlayerEntity player : playerList) {
            int rand = player.getRandom().nextBetween(1, 10);

            if (rand != 1) {
                continue;
            }

            SmilerEntity smiler = ModEntities.SMILER_ENTITY.create(world);

            if (smiler == null) {
                continue;
            }

            float randomAngle = player.getRandom().nextFloat() * (float) (2 * Math.PI);
            Vec3d spawnPos = new Vec3d(0, 0, 15).rotateY(randomAngle).add(player.getPos());
            smiler.refreshPositionAndAngles(Math.floor(spawnPos.x) + 0.5, spawnPos.y,
                    Math.floor(spawnPos.z) + 0.5, 0.0f, 0.0f);
            if (world.isSpaceEmpty(smiler) && world.spawnEntity(smiler)) {
                smilerSpawnDelay = 80;
            }
        }
    }

    @Override
    public void finish(World world) {
        super.finish(world);

        if (!((BackroomsLevels.getLevel(world).orElse(BackroomsLevels.OVERWORLD_REPRESENTING_BACKROOMS_LEVEL)) instanceof Level1BackroomsLevel level)) {
            return;
        }

        level.setLightState(BackroomsLevelWithLights.LightState.ON);
        playSound(world, ModSounds.LIGHTS_ON);
    }


    @Override
    public int duration() {
        return 600;
    }
}
