package annina.cca_stuff;

import annina.init.BackroomsLevels;
import annina.init.ModBlocks;
import annina.init.ModSounds;
import annina.world.generation.chunk_generator.CaveMap;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/** 一次洪水由维度时间决定。只访问已加载的低洼侧沟，停服重进或区块卸载后能恢复到当前水位。 */
public final class CaveFlood {
    private CaveFlood() {}

    public static int height(long time) {
        int phase = Math.floorMod(time, 2400);
        if (phase < 1600 || phase >= 2020) return 0;
        return phase < 1640 || phase >= 1980 ? 1 : 2;
    }

    static void tick(ServerWorld world) {
        if (world.getRegistryKey() != BackroomsLevels.LEVEL8_WORLD_KEY || world.getTime() % 20 != 0) return;
        int phase = Math.floorMod(world.getTime(), 2400);
        var center = new BlockPos(31, CaveMap.FLOOR, 140);
        if (phase == 1500 || phase == 1560) {
            for (var p : world.getPlayers()) {
                if (!p.isSpectator() && p.squaredDistanceTo(center.toCenterPos()) < 35 * 35) {
                    DeepExploration.hint(p, "flood");
                    DeepExploration.sound(p, ModSounds.FLOOD_RUSH, center.toCenterPos(), 1.8f, .95f);
                }
            }
        }
        int height = height(world.getTime());
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int x = 26; x <= 37; x++) {
            for (int z = 137; z <= 143; z++) {
                if (!world.isChunkLoaded(pos.set(x, 62, z))) continue;
                for (int dy = 0; dy < 2; dy++) {
                    pos.set(x, 62 + dy, z);
                    var state = world.getBlockState(pos);
                    if (dy < height && state.isAir())
                        world.setBlockState(pos, ModBlocks.CAVE_FLOOD.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
                    else if (dy >= height && state.isOf(ModBlocks.CAVE_FLOOD))
                        world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
                }
            }
        }
    }
}
