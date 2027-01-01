package annina.world.generation.chunk_generator;

import annina.SPBRevamped;
import annina.world.generation.RoomLayout;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.ChunkGeneratorSettings;

import static annina.world.generation.chunk_generator.InteriorPlan.Floor;
import static annina.world.generation.chunk_generator.InteriorPlan.SIZE;

/** 室内层共享放置算法，分别注册独立 Codec。各层的布局和栖息地只由维度种子和区域坐标决定。 */
public final class InteriorChunkGenerator extends BackroomsChunkGenerator {
    public static final MapCodec<InteriorChunkGenerator> STATION = codec(Floor.STATION);
    public static final MapCodec<InteriorChunkGenerator> OFFICE = codec(Floor.OFFICE);
    public static final MapCodec<InteriorChunkGenerator> HOTEL = codec(Floor.HOTEL);
    private final RegistryEntry<ChunkGeneratorSettings> settings;
    private final Floor floor;
    private record Key(long seed, int x, int z) {}
    private final Cache<Key, InteriorPlan> plans = CacheBuilder.newBuilder().maximumSize(128).build();

    private static MapCodec<InteriorChunkGenerator> codec(Floor floor) {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource),
                ChunkGeneratorSettings.REGISTRY_CODEC.fieldOf("settings").forGetter(g -> g.settings)
        ).apply(instance, (biome, settings) -> new InteriorChunkGenerator(biome, settings, floor)));
    }

    private InteriorChunkGenerator(BiomeSource source, RegistryEntry<ChunkGeneratorSettings> settings, Floor floor) {
        super(source, SIZE);
        this.settings = settings;
        this.floor = floor;
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> getCodec() {
        return switch (floor) { case STATION -> STATION; case OFFICE -> OFFICE; case HOTEL -> HOTEL; };
    }

    private InteriorPlan layout(long seed, int x, int z) {
        return plans.asMap().computeIfAbsent(new Key(seed, x, z), key -> new InteriorPlan(floor, seed, x, z));
    }

    /** 在服务器游戏线程查询房间类型，避免为了查找圣所或锅炉房逐格扫描，更不能强制加载未生成区块。 */
    public static InteriorPlan.Room roomAt(ServerWorld world, BlockPos pos) {
        if (!(world.getChunkManager().getChunkGenerator() instanceof InteriorChunkGenerator generator)) return null;
        int x = (pos.getX() >> 4) + SIZE / 2;
        int z = (pos.getZ() >> 4) + SIZE / 2;
        return generator.layout(layoutSeed(world.getSeed(), world), Math.floorDiv(x, SIZE), Math.floorDiv(z, SIZE))
                .at(Math.floorMod(x, SIZE), Math.floorMod(z, SIZE));
    }

    @Override
    protected void plan(RoomLayout layout, int x, int z, long seed, int exitRadius) {
        InteriorPlan plan = layout(seed, x / (SIZE * 16), z / (SIZE * 16));
        for (int i = 0; i < SIZE; i++) {
            for (int j = 0; j < SIZE; j++) {
                var cell = plan.at(i, j);
                int left = x + (i - SIZE / 2) * 16;
                int top = z + (j - SIZE / 2) * 16;
                put(layout, floor.path + cell.name(), left, 19, top, 0, cell.rotation());
                // 客房走廊两侧本来就是连续墙。办公室开放节点封闭时需要完整隔断，避免突兀的半截墙。
                for (int side = 0; side < 4; side++) {
                    if (cell.open(side) || cell.isSuiteHall()) continue;
                    boolean full = cell.name().startsWith("open_");
                    // 锅炉房、圣所和装配车间各自使用周围墙体的材料，不能把旅馆壁纸封在蒸汽管道之间。
                    String seal = switch (cell.name()) {
                        case "boiler", "manifold", "hive" -> "level5/boiler_wall";
                        case "sanctum", "generator", "switchyard", "generator_lift", "hotel_lift" -> "level3/dark_bulkhead";
                        case "assembly" -> "level3/assembly_wall";
                        case "stairwell" -> floor == Floor.OFFICE ? "level4/landing_wall" : floor.seal;
                        default -> full ? "level4/end_panel" : floor.seal;
                    };
                    put(layout, seal, left, 20, top, full ? 0 : 6,
                            BlockRotation.values()[side]);
                }
            }
        }
    }

    private static void put(RoomLayout layout, String name, int x, int y, int z, int inset, BlockRotation rotation) {
        // 结构默认绕西北角转动。将新的原点平移到目标区块相应角点，旋转后仍落在原 16×16 网格内。
        BlockPos pos = switch (rotation) {
            case NONE -> new BlockPos(x + inset, y, z);
            case CLOCKWISE_90 -> new BlockPos(x + 15, y, z + inset);
            case CLOCKWISE_180 -> new BlockPos(x + 15 - inset, y, z + 15);
            case COUNTERCLOCKWISE_90 -> new BlockPos(x, y, z + 15 - inset);
        };
        layout.add(Identifier.of(SPBRevamped.MOD_ID, name), pos, rotation);
    }
}
