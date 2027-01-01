package annina.world.events;

import annina.init.ModSounds;
import annina.world.events.generic.lights.LightLevelBlackout;
import net.minecraft.world.World;

/** 发电站断路后保留应急指示灯，十秒后恢复供电。切换事件也会经由 finish 复位。 */
public final class StationBlackout extends LightLevelBlackout {
    @Override public int duration() { return 200; }

    @Override
    public void finish(World world) {
        super.finish(world);
        playSound(world, ModSounds.LIGHTS_ON);
    }
}
