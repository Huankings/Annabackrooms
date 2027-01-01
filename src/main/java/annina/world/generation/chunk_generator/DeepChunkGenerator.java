package annina.world.generation.chunk_generator;

import annina.init.InteriorBlocks;
import annina.world.generation.RoomLayout;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.chunk.ChunkGeneratorSettings;

import java.util.function.BiFunction;

/**
 * 深层先按世界列生成连续地形，再放离散的 NBT 地标。这里的单元是一个目标区块，
 * 迷宫区域和洞穴的尺寸并不受它限制。测试与正式生成使用完全相同的裁剪和摆放入口。
 */
abstract class DeepChunkGenerator extends BackroomsChunkGenerator {
    final RegistryEntry<ChunkGeneratorSettings> settings;
    static final BlockState WATER = Blocks.WATER.getDefaultState();
    static final BlockState AIR = Blocks.AIR.getDefaultState();

    DeepChunkGenerator(BiomeSource source, RegistryEntry<ChunkGeneratorSettings> settings) {
        super(source, 1);
        this.settings = settings;
    }

    static <G extends DeepChunkGenerator> MapCodec<G> codec(
            BiFunction<BiomeSource, RegistryEntry<ChunkGeneratorSettings>, G> create) {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                BiomeSource.CODEC.fieldOf("biome_source").forGetter((G g) -> g.getBiomeSource()),
                ChunkGeneratorSettings.REGISTRY_CODEC.fieldOf("settings").forGetter((G g) -> g.settings)
        ).apply(instance, create));
    }

    @FunctionalInterface
    interface Writer {
        void put(int x, int y, int z, BlockState state);
    }

    @Override
    protected final void prepareTerrain(StructureWorldAccess world, Chunk chunk, long seed) {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        // Mutable 只活在这一份区块的调用栈中。计算相邻列只用坐标，无 World.getChunk 或跨线程共享写缓冲。
        terrain(new Patch(chunk.getPos().getStartX(), chunk.getPos().getStartZ(),
                (x, y, z, state) -> {
                    pos.set(x, y, z);
                    // 稀疏的灯具必须由区块区域登记待加载的方块实体。大量普通岩块直接写入本区块。
                    if (state.hasBlockEntity()) world.setBlockState(pos, state,
                            net.minecraft.block.Block.NOTIFY_LISTENERS | net.minecraft.block.Block.FORCE_STATE);
                    else chunk.setBlockState(pos, state, false);
                }), seed);
    }

    abstract void terrain(Patch area, long seed);

    static BlockState material(String name) {
        return InteriorBlocks.surface("deep_" + name).getDefaultState();
    }

    static BlockState piece(String id, Direction facing) {
        return InteriorBlocks.fixture(id).generated(facing, 0);
    }

    static BlockState wet(String name) {
        return piece(name, Direction.SOUTH).with(Properties.WATERLOGGED, true);
    }

    /** 结构原点可在负坐标或前一个区块，所有相交块使用完全相同的世界原点。 */
    static void landmark(RoomLayout layout, int x, int z, String id, int left, int bottom, int top, int width, int depth) {
        if (x + 15 >= left && z + 15 >= top && x < left + width && z < top + depth)
            layout.add(id, left, bottom, top);
    }

    record Patch(int x, int z, Writer writer) {
        boolean inside(int worldX, int worldZ) {
            return worldX >= x && worldX < x + 16 && worldZ >= z && worldZ < z + 16;
        }

        void set(int px, int y, int pz, BlockState state) {
            if (inside(px, pz)) writer.put(px, y, pz, state);
        }

        void column(int px, int pz, int bottom, int top, BlockState state) {
            if (inside(px, pz)) for (int y = bottom; y <= top; y++) writer.put(px, y, pz, state);
        }

        void prop(String name, int px, int py, int pz, Direction face) {
            var block = InteriorBlocks.fixture(name);
            var spec = block.spec();
            var side = face.rotateYCounterclockwise();
            // 编号始终在模型本地坐标系内。即使根部在邻区块，旋转后的每一片亦可单独重建。
            for (int part = 0; part < spec.size(); part++) {
                if (!spec.present(part)) continue;
                int u = part % spec.width(), v = part / spec.width() % spec.depth();
                int bx = px + u * side.getOffsetX() + v * face.getOffsetX();
                int bz = pz + u * side.getOffsetZ() + v * face.getOffsetZ();
                if (inside(bx, bz)) writer.put(bx, py + part / (spec.width() * spec.depth()), bz, block.generated(face, part));
            }
        }
    }

    // 纯坐标散列用于离散变化。连续形状另用平滑插值，不能用 Java 全局随机数决定跨界结构。
    static long mix(long seed, int x, int z) {
        long h = seed ^ (x * 0x9e3779b97f4a7c15L) ^ (z * 0xd1b54a32d192ed03L);
        h = (h ^ (h >>> 30)) * 0xbf58476d1ce4e5b9L;
        h = (h ^ (h >>> 27)) * 0x94d049bb133111ebL;
        return h ^ (h >>> 31);
    }

    static double noise(long seed, int x, int z, int size) {
        int a = Math.floorDiv(x, size), b = Math.floorDiv(z, size);
        double fx = Math.floorMod(x, size) / (double) size, fz = Math.floorMod(z, size) / (double) size;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        double left = mix(seed, a, b) * (1 - fz) + mix(seed, a, b + 1) * fz;
        double right = mix(seed, a + 1, b) * (1 - fz) + mix(seed, a + 1, b + 1) * fz;
        return (left * (1 - fx) + right * fx) / (double) Long.MAX_VALUE;
    }
}
