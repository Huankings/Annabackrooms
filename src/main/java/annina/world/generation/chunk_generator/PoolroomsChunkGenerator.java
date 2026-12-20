package annina.world.generation.chunk_generator;

import annina.world.generation.RoomLayout;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.world.gen.chunk.ChunkGeneratorSettings;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import annina.world.generation.maze_generator.PoolroomsMazeGenerator;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.noise.PerlinNoiseSampler;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;

public final class PoolroomsChunkGenerator extends BackroomsChunkGenerator {
    public static final MapCodec<PoolroomsChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    BiomeSource.CODEC.fieldOf("biome_source").forGetter(generator -> generator.biomeSource),
                    ChunkGeneratorSettings.REGISTRY_CODEC.fieldOf("settings").forGetter(generator -> generator.settings)
            ).apply(instance, instance.stable(PoolroomsChunkGenerator::new)));
    private final RegistryEntry<ChunkGeneratorSettings> settings;

    public PoolroomsChunkGenerator(BiomeSource biomeSource, RegistryEntry<ChunkGeneratorSettings> settings) {
        super(biomeSource, annina.SPBRevamped.FINAL_MAZE_SIZE);
        this.settings = settings;
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> getCodec() {
        return CODEC;
    }

    @Override
    public int getMinimumY() {
        return -64;
    }

    @Override
    protected void plan(RoomLayout layout, int x, int z, long seed, int radius) {
        boolean start = x == 0 && z == 0;
        boolean sky = start || new PerlinNoiseSampler(Random.create(seed)).sample(x * 0.002, 0, z * 0.002) > 0;
        String directory = sky ? "poolrooms/sky" : "poolrooms/dark";
        if (start) {
            layout.reserve("poolrooms/entrance", 0, 18, 0);
        } else if (canHaveExit(x, z, radius) && layout.random().nextInt(5) == 0) {
            // 出口下半段占据中心 8×8 单元，第二段接到区域西边的高层。
            layout.reserve("poolrooms/poolrooms_exit", x - 24, 18, z - 24);
            layout.add("poolrooms/poolrooms_exit2", x - 32, 39, z + 17);
        } else {
            addMegaRooms(layout, directory, x - 32, z - 32);
        }
        new PoolroomsMazeGenerator(8, 10, 10, x, z, directory).setup(layout, sky, !start, false);
    }

    private record Footprint(int width, int depth) {}

    private void addMegaRooms(RoomLayout layout, String directory, int x, int z) {
        Random random = layout.random();
        List<Footprint> sizes = new ArrayList<>();
        for (int width = 2; width <= 4; width++) {
            for (int depth = 2; depth <= 4; depth++) sizes.add(new Footprint(width, depth));
        }
        while (!sizes.isEmpty()) {
            Footprint room = sizes.remove(random.nextInt(sizes.size()));
            int columns = 9 - room.width;
            int rows = 9 - room.depth;
            int start = random.nextInt(columns * rows);
            for (int i = 0; i < columns * rows; i++) {
                int index = (start + i) % (columns * rows);
                int px = x + (1 + index % columns) * 8;
                int pz = z + (1 + index / columns) * 8;
                if (!available(layout, px, pz, room)) continue;
                int width = Math.min(room.width, room.depth) * 8;
                int depth = Math.max(room.width, room.depth) * 8;
                int variant = random.nextBetween(1, 3);
                // 原资源的暗区少两个变体，使用同尺寸、同光照的现有房间。
                if (directory.equals("poolrooms/dark") && width == 16
                        && ((depth == 16 && variant == 1) || (depth == 24 && variant == 3))) {
                    variant = 2;
                }
                boolean rotate = room.width > room.depth;
                String name = directory + "/megaroom_" + width + "x" + depth + "_" + variant;
                layout.reserve(name, px, 18, rotate ? pz + width - 1 : pz,
                        rotate ? BlockRotation.COUNTERCLOCKWISE_90 : BlockRotation.NONE);
                break;
            }
        }
    }

    private boolean available(RoomLayout layout, int x, int z, Footprint room) {
        // 各大房间之间保留至少一个可通行的小房间。
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int dx = -1; dx <= room.width; dx++) {
            for (int dz = -1; dz <= room.depth; dz++) {
                if (!layout.getBlockState(pos.set(x + dx * 8, 18, z + dz * 8)).isAir()) return false;
            }
        }
        return true;
    }
}
