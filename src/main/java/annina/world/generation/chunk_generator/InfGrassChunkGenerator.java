package annina.world.generation.chunk_generator;

import annina.world.generation.RoomLayout;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.world.gen.chunk.ChunkGeneratorSettings;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.Random;
import org.joml.SimplexNoise;
import annina.init.ModBlocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.Blender;
import net.minecraft.world.gen.noise.NoiseConfig;

import java.util.concurrent.CompletableFuture;

public final class InfGrassChunkGenerator extends BackroomsChunkGenerator {
    public static final MapCodec<InfGrassChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    BiomeSource.CODEC.fieldOf("biome_source").forGetter(generator -> generator.biomeSource),
                    ChunkGeneratorSettings.REGISTRY_CODEC.fieldOf("settings").forGetter(generator -> generator.settings)
            ).apply(instance, instance.stable(InfGrassChunkGenerator::new)));
    private final RegistryEntry<ChunkGeneratorSettings> settings;

    public InfGrassChunkGenerator(BiomeSource biomeSource, RegistryEntry<ChunkGeneratorSettings> settings) {
        super(biomeSource, 1);
        this.settings = settings;
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> getCodec() {
        return CODEC;
    }

    @Override
    protected void plan(RoomLayout layout, int x, int z, long seed, int radius) {
        float sampler = SimplexNoise.noise(x, 0);
        if (sampler >= 0.6f) {
            for (int j = 0; j < 16; j++) {
                if ((z + j - (int) (sampler * 10)) % 21 == 0) {
                    layout.add("inf_grass/utility_pole", x, 31, z + j);
                }
            }
        }
        // 西侧地标最宽 20 格，跨过边界的最后 4 格也必须落到当前区块。
        for (int origin = x - 16; origin <= x; origin += 16) {
            if (SimplexNoise.noise(origin, 0) >= 0.6f) continue;
            Random random = new CheckedRandom.Splitter(seed).split(origin, 31, z);
            if (random.nextFloat() >= 0.01f) continue;
            int type = random.nextBetween(1, 3);
            String feature = type == 1 && canHaveExit(origin, z, radius) ? "exit" : "feature" + type;
            layout.add("inf_grass/" + feature, origin, 31, z);
        }
    }

    @Override
    public CompletableFuture<Chunk> populateNoise(Blender blender, NoiseConfig config, StructureAccessor accessor, Chunk chunk) {
        int x = chunk.getPos().getStartX();
        int z = chunk.getPos().getStartZ();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                chunk.setBlockState(pos.set(x + dx, 30, z + dz), ModBlocks.DIRT.getDefaultState(), false);
            }
        }
        return CompletableFuture.completedFuture(chunk);
    }
}
