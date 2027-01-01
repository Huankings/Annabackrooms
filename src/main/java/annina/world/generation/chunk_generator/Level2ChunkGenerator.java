package annina.world.generation.chunk_generator;

import annina.world.generation.RoomLayout;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.world.gen.chunk.ChunkGeneratorSettings;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.noise.PerlinNoiseSampler;
import net.minecraft.util.math.random.Random;

public final class Level2ChunkGenerator extends BackroomsChunkGenerator {
    public static final MapCodec<Level2ChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    BiomeSource.CODEC.fieldOf("biome_source").forGetter(generator -> generator.biomeSource),
                    ChunkGeneratorSettings.REGISTRY_CODEC.fieldOf("settings").forGetter(generator -> generator.settings)
            ).apply(instance, instance.stable(Level2ChunkGenerator::new)));
    private final RegistryEntry<ChunkGeneratorSettings> settings;

    public Level2ChunkGenerator(BiomeSource biomeSource, RegistryEntry<ChunkGeneratorSettings> settings) {
        super(biomeSource, 1);
        this.settings = settings;
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> getCodec() {
        return CODEC;
    }

    @Override
    protected void plan(RoomLayout layout, int x, int z, long seed, int radius) {
        // 走廊跨越 x=-1/0 区块边界，两侧必须使用相同的房间编号。
        if (x != -16 && x != 0) return;
        if (z == 0) {
            layout.add("level2/stairwell2_2", -1, 19, 0);
            return;
        }
        boolean dark = new PerlinNoiseSampler(Random.create(seed)).sample(0, 0, z * 0.02) <= 0;
        int type = new CheckedRandom.Splitter(seed).split(0, 19, z).nextBetween(1, 18);
        layout.add((dark ? "level2/dark_room" : "level2/room") + type, -1, 19, z);

        // 原通道行走线在 X=0，检修间只挖开西墙 X=-1。在两侧各安排一对可选入口。
        // 同一个门可能跨 Z 区块，凡与模板相交的区块都按相同中心规划，再由 Room.place 裁剪。
        if (x == -16 && radius >= 40) {
            for (int sign : new int[]{-1, 1}) {
                addDoor(layout, z, sign * (radius / 2), 3);
                addDoor(layout, z, sign * (radius - radius / 4), 4);
            }
        }
    }

    private static void addDoor(RoomLayout layout, int z, int center, int level) {
        if (center - 2 <= z + 15 && center + 2 >= z) {
            layout.add("level2/service_" + level, -4, 19, center - 2);
        }
    }
}
