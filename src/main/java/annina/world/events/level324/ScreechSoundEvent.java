package annina.world.events.level324;

import annina.init.ModSounds;
import annina.world.events.AbstractEvent;
import net.minecraft.world.World;

public class ScreechSoundEvent extends AbstractEvent {
    @Override
    public void init(World world) {
        long playerOverLand = world.getPlayers().stream().filter(player -> player.getY() > 60).count();

        if (playerOverLand == 0) {
            playDistantSound(world, ModSounds.SCREECH_SOUNDEVENT_FAR);
        }
    }

    @Override
    public int duration() {
        return 200;
    }
}
