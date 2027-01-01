package annina.sounds;

import annina.block.custom.InteriorLampBlock;
import annina.init.BackroomsLevels;
import annina.init.InteriorBlocks;
import annina.init.ModSounds;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.world.World;

/** 每个本地玩家只播放一层低音量底噪，避免给每个灯盘或锅炉分别分配声源。 */
public final class InteriorLoopSound extends MovingSoundInstance {
    private final PlayerEntity player;
    private final World level;
    private final boolean office;
    private final boolean hotel;

    public InteriorLoopSound(PlayerEntity player) {
        super(player.getWorld().getRegistryKey() == BackroomsLevels.LEVEL4_WORLD_KEY
                ? ModSounds.FLUORESCENT_LIGHT_HUM : ModSounds.STATION_HUM, SoundCategory.AMBIENT, SoundInstance.createRandom());
        this.player = player;
        level = player.getWorld();
        office = level.getRegistryKey() == BackroomsLevels.LEVEL4_WORLD_KEY;
        hotel = level.getRegistryKey() == BackroomsLevels.LEVEL5_WORLD_KEY;
        pitch = hotel ? .73f : office ? 1.08f : .93f;
        volume = .01f;
        relative = true;
        repeat = true;
        repeatDelay = 0;
    }

    @Override
    public void tick() {
        if (player.isRemoved() || !player.isAlive() || player.getWorld() != level) {
            setDone();
            return;
        }
        // 仅查看当前柱下的地板，不向客户端泄露世界种子。走入锅炉房后淡入机械声，回主厅后淡出。
        float target = office ? .085f : .22f;
        if (hotel) target = level.getBlockState(player.getBlockPos().withY(19)).isOf(InteriorBlocks.boilerFloor) ? .31f : 0;
        if (!InteriorLampBlock.powered(level)) target = 0;
        volume += (target - volume) * .14f;
    }
}
