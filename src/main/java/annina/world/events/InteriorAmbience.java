package annina.world.events;

import annina.init.BackroomsLevels;
import annina.init.ModSounds;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.world.World;

/** 玩家各自听到走廊另一端的短声响。这里绝不读取语音聊天或复用玩家的录音。 */
public final class InteriorAmbience extends AbstractEvent {
    @Override
    public void init(World world) {
        if (world.isClient) return;
        for (var player : world.getPlayers()) {
            if (!(player instanceof ServerPlayerEntity listener)) continue;
            SoundEvent event;
            if (world.getRegistryKey() == BackroomsLevels.LEVEL3_WORLD_KEY) {
                event = world.random.nextBoolean() ? ModSounds.CREAKING1 : ModSounds.STATION_HUM;
            } else if (world.getRegistryKey() == BackroomsLevels.LEVEL4_WORLD_KEY) {
                event = world.random.nextBoolean() ? SoundEvents.BLOCK_IRON_DOOR_CLOSE : ModSounds.LIGHT_BLINK;
            } else {
                event = world.random.nextBoolean() ? SoundEvents.BLOCK_WOODEN_DOOR_CLOSE : ModSounds.HOTEL_WHISPER;
            }
            listener.playSoundToPlayer(event, SoundCategory.AMBIENT, .46f, .83f + world.random.nextFloat() * .19f);
        }
    }

    @Override public int duration() { return 40; }
}
