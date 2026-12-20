package annina.world.generation.chunk_generator;

import annina.world.generation.RoomLayout;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.world.gen.chunk.ChunkGeneratorSettings;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import annina.world.generation.maze_generator.Level1MazeGenerator;
import net.minecraft.util.math.noise.PerlinNoiseSampler;
import net.minecraft.util.math.random.Random;

public final class Level1ChunkGenerator extends BackroomsChunkGenerator {
    public static final MapCodec<Level1ChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    BiomeSource.CODEC.fieldOf("biome_source").forGetter(generator -> generator.biomeSource),
                    ChunkGeneratorSettings.REGISTRY_CODEC.fieldOf("settings").forGetter(generator -> generator.settings)
            ).apply(instance, instance.stable(Level1ChunkGenerator::new)));
    private final RegistryEntry<ChunkGeneratorSettings> settings;

    public Level1ChunkGenerator(BiomeSource biomeSource, RegistryEntry<ChunkGeneratorSettings> settings) {
        super(biomeSource, annina.SPBRevamped.FINAL_MAZE_SIZE);
        this.settings = settings;
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> getCodec() {
        return CODEC;
    }

    @Override
    protected void plan(RoomLayout layout, int x, int z, long seed, int radius) {
        boolean start = x == 0 && z == 0;
        if (start) {
            layout.reserve("level1/stairwell_1", -1, 19, -1);
        } else if (new PerlinNoiseSampler(Random.create(seed)).sample(x * 0.002, 0, z * 0.002) > 0) {
            String light = "level1/light" + layout.random().nextBetween(1, 6);
            layout.add("level1/megaroom1", x - 32, 19, z - 32);
            layout.add("level1/megaroom1", x, 19, z - 32);
            layout.add(light, x - 32, 19, z - 32);
            layout.add(light, x, 19, z - 32);
            return;
        } else if (canHaveExit(x, z, radius) && layout.random().nextBoolean()) {
            // 只生成通往 Level 2 的楼梯，保留原模组中隐藏的 324 支线。
            layout.reserve("level1/stairwell2_1", x + 16, 11, z + 16);
        }
        new Level1MazeGenerator(8, 10, 10, x, z, "level1").setup(layout, false, false, !start);
    }
}
