package annina.world.generation.chunk_generator;

import annina.world.generation.RoomLayout;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.world.gen.chunk.ChunkGeneratorSettings;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import annina.init.ModBlocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.Blender;
import net.minecraft.world.gen.noise.NoiseConfig;

import java.util.concurrent.CompletableFuture;

public final class Level324ChunkGenerator extends BackroomsChunkGenerator {
    public static final MapCodec<Level324ChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    BiomeSource.CODEC.fieldOf("biome_source").forGetter(generator -> generator.biomeSource),
                    ChunkGeneratorSettings.REGISTRY_CODEC.fieldOf("settings").forGetter(generator -> generator.settings)
            ).apply(instance, instance.stable(Level324ChunkGenerator::new)));
    private final RegistryEntry<ChunkGeneratorSettings> settings;

    public Level324ChunkGenerator(BiomeSource biomeSource, RegistryEntry<ChunkGeneratorSettings> settings) {
        super(biomeSource, 1);
        this.settings = settings;
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> getCodec() {
        return CODEC;
    }

    @Override
    public int getMinimumY() {
        return -16;
    }

    @Override
    protected void plan(RoomLayout layout, int x, int z, long seed, int radius) {
        if (!inStation(x + 8, z + 7)) {
            String suffix = layout.random().nextInt(6) == 0 ? "_on" : "_off";
            layout.add("level324/hanging_lamp" + suffix, x + 8, 4, z + 7);
        }
        for (int dx = 0; dx < 16; dx++) {
            if (Math.floorMod(x + dx, 1000) != 9) continue;
            for (int dz = 0; dz < 16; dz++) {
                if ((z + dz) % 21 == 0 && !inStation(x + dx, z + dz)) {
                    layout.add("inf_grass/utility_pole", x + dx, 65, z + dz);
                }
            }
        }
        // 加油站 48×80×28，所有与之相交的区块都使用同一个模板坐标。
        if (x >= 0 && x < 56 && z >= 0 && z < 28) {
            layout.add("level324/gas_station", 8, -2, 0);
        }
    }

    private static boolean inStation(int x, int z) {
        return x >= 8 && x < 56 && z >= 0 && z < 28;
    }

    @Override
    public CompletableFuture<Chunk> populateNoise(Blender blender, NoiseConfig config, StructureAccessor accessor, Chunk chunk) {
        int x = chunk.getPos().getStartX();
        int z = chunk.getPos().getStartZ();
        var concrete = ModBlocks.CONCRETE_BLOCK_11.getDefaultState();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                if (inStation(x + dx, z + dz)) continue;
                chunk.setBlockState(pos.set(x + dx, 0, z + dz), concrete, false);
                chunk.setBlockState(pos.setY(63), concrete, false);
                var surface = Math.floorMod(x + dx, 1000) < 8 ? ModBlocks.ROAD : ModBlocks.RED_DIRT;
                chunk.setBlockState(pos.setY(64), surface.getDefaultState(), false);
                if ((dx < 2 || dx >= 14) && (dz < 2 || dz >= 14)) {
                    for (int y = 1; y < 63; y++) chunk.setBlockState(pos.setY(y), concrete, false);
                }
            }
        }
        return CompletableFuture.completedFuture(chunk);
    }
}
