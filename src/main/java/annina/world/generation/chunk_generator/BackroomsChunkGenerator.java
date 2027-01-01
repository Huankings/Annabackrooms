package annina.world.generation.chunk_generator;

import annina.SPBRevamped;
import annina.init.BackroomsLevels;
import annina.world.generation.RoomLayout;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.HeightLimitView;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.source.BiomeAccess;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.Blender;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.VerticalBlockSample;
import net.minecraft.world.gen.noise.NoiseConfig;

import java.util.List;
import java.util.concurrent.CompletableFuture;

public abstract class BackroomsChunkGenerator extends ChunkGenerator {
    // 每个生成器只缓存最近的区域，不缓存世界、区块或正在构建的布局。
    private final Cache<Region, List<RoomLayout.Room>> layouts = CacheBuilder.newBuilder().maximumSize(128).build();
    private final int regionSize;

    protected BackroomsChunkGenerator(BiomeSource biomeSource, int regionSize) {
        super(biomeSource);
        this.regionSize = regionSize;
    }

    private record Region(int x, int z, long seed, int exitRadius, ResourceManager resources) {}

    protected abstract void plan(RoomLayout layout, int x, int z, long seed, int exitRadius);

    /** 有体积地形的层先写基岩、洞室及水体，随后统一放置已按区块裁剪的地标。旧层继续只用模板。 */
    protected void prepareTerrain(StructureWorldAccess world, Chunk chunk, long seed) {}

    protected void finishChunk(StructureWorldAccess world, Chunk chunk, BlockBox bounds) {}

    @Override
    public final void generateFeatures(StructureWorldAccess world, Chunk chunk, StructureAccessor accessor) {
        ChunkPos pos = chunk.getPos();
        BlockBox box = new BlockBox(pos.getStartX(), chunk.getBottomY(), pos.getStartZ(),
                pos.getEndX(), chunk.getTopY() - 1, pos.getEndZ());
        // 原版迷宫以中心区块为锚点，5×5 区域起于锚点西北方 32 格。负坐标同样向下取整。
        int rx = Math.floorDiv(pos.x + regionSize / 2, regionSize) * regionSize * 16;
        int rz = Math.floorDiv(pos.z + regionSize / 2, regionSize) * regionSize * 16;
        var server = world.toServerWorld();
        int radius = SPBRevamped.getExitSpawnRadius(server);
        long seed = layoutSeed(world.getSeed(), server);
        prepareTerrain(world, chunk, seed);
        Region key = new Region(rx, rz, seed, radius, server.getServer().getResourceManager());
        List<RoomLayout.Room> rooms = layouts.asMap().computeIfAbsent(key, ignored -> {
            var level = BackroomsLevels.getLevel(server).orElseThrow();
            RoomLayout layout = new RoomLayout(server.getStructureTemplateManager(), level, seed, rx, rz);
            plan(layout, rx, rz, seed, radius);
            return layout.finish();
        });
        for (var room : rooms) room.place(world, box);
        finishChunk(world, chunk, box);
    }

    // 世界生成和游戏线程查询室内房间时共用同一个混种公式，保持已有六层的布局不变。
    protected static long layoutSeed(long seed, net.minecraft.server.world.ServerWorld world) {
        return seed ^ world.getRegistryKey().getValue().toString().hashCode();
    }

    protected static boolean canHaveExit(int x, int z, int radius) {
        return (long) x * x + (long) z * z >= (long) radius * radius;
    }

    @Override
    public CompletableFuture<Chunk> populateNoise(Blender blender, NoiseConfig noiseConfig, StructureAccessor structureAccessor, Chunk chunk) {
        return CompletableFuture.completedFuture(chunk);
    }

    @Override
    public int getSeaLevel() {
        return 0;
    }

    @Override
    public int getMinimumY() {
        return 0;
    }

    @Override
    public int getHeight(int x, int z, Heightmap.Type heightmap, HeightLimitView world, NoiseConfig noiseConfig) {
        return this.getWorldHeight();
    }

    @Override
    public VerticalBlockSample getColumnSample(int x, int z, HeightLimitView world, NoiseConfig noiseConfig) {
        BlockState[] states = new BlockState[world.getHeight()];

        for (int i = 0; i < states.length; i++) {
            states[i] = Blocks.AIR.getDefaultState();
        }

        return new VerticalBlockSample(world.getBottomY(), states);
    }

    @Override
    public void getDebugHudText(List<String> text, NoiseConfig noiseConfig, BlockPos pos) {
    }

    @Override
    public int getWorldHeight() {
        return 384;
    }

    @Override
    public void carve(ChunkRegion chunkRegion, long seed, NoiseConfig noiseConfig, BiomeAccess biomeAccess, StructureAccessor structureAccessor, Chunk chunk, GenerationStep.Carver carverStep) {
    }

    @Override
    public void buildSurface(ChunkRegion region, StructureAccessor structures, NoiseConfig noiseConfig, Chunk chunk) {

    }
    @Override
    public void populateEntities(ChunkRegion region) {

    }
}
