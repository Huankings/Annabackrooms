package annina.world.generation.chunk_generator;

import annina.world.generation.RoomLayout;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.mojang.serialization.MapCodec;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.ChunkGeneratorSettings;

/** 第 6 层。地面的压纹、潮气、分叉处凿痕和可触摸的开关均无亮度，光照规则另由两端限制。 */
public final class Level6ChunkGenerator extends DeepChunkGenerator {
    public static final Vec3d ENTRY = new Vec3d(4.5, 32, 4.5);
    public static final MapCodec<Level6ChunkGenerator> CODEC = codec(Level6ChunkGenerator::new);
    private record Key(long seed, int rx, int rz) {}
    private final Cache<Key, DarkMaze> maps = CacheBuilder.newBuilder().maximumSize(40).build();

    private Level6ChunkGenerator(BiomeSource source, RegistryEntry<ChunkGeneratorSettings> settings) {
        super(source, settings);
    }

    @Override protected MapCodec<? extends ChunkGenerator> getCodec() { return CODEC; }

    DarkMaze maze(long seed, int x, int z) {
        return maps.asMap().computeIfAbsent(new Key(seed, DarkMaze.region(x), DarkMaze.region(z)),
                k -> new DarkMaze(k.seed, k.rx, k.rz));
    }

    public static DarkMaze.Hint listen(ServerWorld world, BlockPos pos, boolean back) {
        if (!(world.getChunkManager().getChunkGenerator() instanceof Level6ChunkGenerator generator)) return null;
        return generator.maze(layoutSeed(world.getSeed(), world), pos.getX(), pos.getZ()).hint(pos, back);
    }

    @Override
    void terrain(Patch area, long seed) {
        // 96 与边界偏移 48 都整除区块宽度，一份区块只属于一张图。
        DarkMaze m = maze(seed, area.x(), area.z());
        var ground = material("hush_matte");
        var wall = material("hush_cast");
        var damp = material("hush_damp");
        var tactile = material("hush_tactile");
        var lintel = material("hush_lintel");
        for (int x = area.x(); x < area.x() + 16; x++) {
            for (int z = area.z(); z < area.z() + 16; z++) {
                int dx = x - m.left, dz = z - m.top;
                boolean stair = dx >= 82 && dx <= 85 && dz >= 83 && dz <= 87;
                boolean open = m.walk(x, z) || dx >= 50 && dx <= 53 && dz == 34 || stair;
                int feet = stair ? 30 : 32;
                area.column(x, z, 29, feet - 1, (dx % 8 == 4 || dz % 8 == 4) && open ? tactile : ground);
                if (!open) {
                    area.column(x, z, feet, 34, mix(seed, x / 3, z / 3) % 4 == 0 ? damp : wall);
                } else if ((x & 7) == 3 && (z & 7) == 4 && !m.walk(x - 1, z) && !stair
                        && dz != 36 && mix(seed, x, z) % 3 == 0) {
                    area.set(x, 33, z, piece("groove_marks", Direction.NORTH));
                }
                area.set(x, 35, z, lintel);
            }
        }
        area.prop("useless_switch", m.switchX, 32, m.switchZ, Direction.NORTH);
    }

    @Override
    protected void plan(RoomLayout layout, int x, int z, long seed, int radius) {
        DarkMaze m = maze(seed, x, z);
        landmark(layout, x, z, "level6/valve", m.left + 50, 31, m.top + 34, 4, 6);
        landmark(layout, x, z, "level6/tide", m.left + 82, 29, m.top + 83, 4, 5);
    }
}
