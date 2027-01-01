package annina.world.generation.chunk_generator;

import annina.world.generation.RoomLayout;
import com.mojang.serialization.MapCodec;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.ChunkGeneratorSettings;

/**
 * 第 7 层。用两片不相交的空间表现入口室与海面相差九十度的重力。
 * 房间在封闭顶板以上，只在门槛执行个人换向。海洋是真实水方块，不借用池室酸水或日落事件。
 */
public final class Level7ChunkGenerator extends DeepChunkGenerator {
    public static final MapCodec<Level7ChunkGenerator> CODEC = codec(Level7ChunkGenerator::new);
    public static final int SEA = 160, ROOM = 194, MOUTH = 56;
    public static final Vec3d ENTRY = new Vec3d(.5, ROOM, 10.5);
    public static final BlockPos ROPE_TOP = new BlockPos(-1, 164, -1);
    public static final BlockPos CORD = new BlockPos(1, MOUTH, 2);
    public static final BlockPos ARCH = new BlockPos(0, MOUTH, -8);
    public enum Zone { DAYLIGHT, TWILIGHT, MIDNIGHT, ABYSS }

    public static Zone zone(double y) {
        double depth = SEA - y;
        if (depth < 24) return Zone.DAYLIGHT;
        if (depth < 60) return Zone.TWILIGHT;
        return depth < 112 ? Zone.MIDNIGHT : Zone.ABYSS;
    }

    public static boolean shelter(BlockPos pos) {
        // 新手返程梯及海底洞口有短距离缓冲区。正常潜水仍要穿过两个捕食者的领地。
        return pos.getY() > 164 || pos.getY() >= 153 && Math.abs(pos.getX()) < 5 && Math.abs(pos.getZ()) < 5
                || Math.abs(pos.getX()) <= 4 && pos.getZ() <= -2 && pos.getZ() >= -11
                && pos.getY() >= MOUTH - 1 && pos.getY() < MOUTH + 6;
    }

    private Level7ChunkGenerator(BiomeSource source, RegistryEntry<ChunkGeneratorSettings> settings) {
        super(source, settings);
    }

    @Override protected MapCodec<? extends ChunkGenerator> getCodec() { return CODEC; }
    @Override public int getSeaLevel() { return SEA; }

    /** 少量石岛强化空旷感。每个远海大区独立选址，首岛和旧环台互不重叠。 */
    private static double island(long seed, int x, int z) {
        int a = Math.floorDiv(x + 128, 256), b = Math.floorDiv(z + 128, 256);
        long h = mix(seed, a, b);
        if (a == 0 && b == 0) return Math.hypot(x - 74, z - 22);
        if ((h & 3) == 0 || a == -1 && b == 0) return 512;
        return Math.hypot(x - a * 256 - ((h >>> 5) % 100 - 50), z - b * 256 - ((h >>> 17) % 100 - 50));
    }

    @Override
    void terrain(Patch area, long seed) {
        var shelf = material("ocean_shelf");
        var vein = material("ocean_vein");
        var jag = material("ocean_jag");
        var tar = material("ocean_tar");
        var scales = material("tar_scale");
        var carpet = material("sunken_pile");
        var silt = material("ocean_silt");
        var steel = material("ocean_oxide");
        var ceiling = material("tide_ceiling");
        var bubbles = wet("vent_bubbles");
        var cord = wet("descent_line");
        for (int x = area.x(); x < area.x() + 16; x++) {
            for (int z = area.z(); z < area.z() + 16; z++) {
                long h = mix(seed, x, z);
                double rough = noise(seed + 3, x, z, 5) * 3 + noise(seed + 5, x, z, 19) * 5;
                double ridge = Math.hypot(x - 1, z + 14);
                double ring = Math.hypot(x + 150, z);
                double island = island(seed, x, z);
                // 海底多层岩脊和孤岛以连续距离函数相接，未开洞时山体自然覆盖隧道两侧。
                int floor = (int) Math.max(5, 17 + rough + 11 * noise(seed, x, z, 43));
                floor = Math.max(floor, (int) (79 - 2.05 * ridge + rough));
                if (island < 28) floor = Math.max(floor, Math.min(160, (int) (190 - 6.5 * island + rough)));
                if (ring < 20) floor = Math.max(3, (int) (9 + (ring - 11) * 1.4));
                if (ring <= 12) floor = 9;

                boolean lane = Math.abs(x) <= 4 && z >= -17 && z <= 4;
                boolean vault = lane && z <= -2;
                if (lane) floor = 55;
                if (Math.abs(x - 74) <= 5 && Math.abs(z - 22) <= 5) floor = 160;
                boolean black = floor < 36 && noise(~seed, x, z, 8) > .14;
                area.column(x, z, 0, floor - 3, shelf);
                area.set(x, floor - 2, z, black ? tar : vein);
                area.set(x, floor - 1, z, black ? scales : jag);
                area.set(x, floor, z, black ? tar : floor < 31 && (h & 7) == 0 ? carpet
                        : floor >= 156 ? shelf : (h & 3) == 1 ? jag : silt);
                area.column(x, z, floor + 1, SEA - 1, WATER);
                if (vault) {
                    int roof = MOUTH + 5 - Math.abs(x) / 2;
                    area.column(x, z, roof, Math.max(roof + 1, 71 - (z + 10) * 2), (h & 3) == 1 ? vein : shelf);
                    if (Math.abs(x) == 4) area.column(x, z, MOUTH, roof, jag);
                }
                if (black && ring > 15 && (h & 31) == 3) area.set(x, floor + 1, z, bubbles);
                if (x == CORD.getX() && z == CORD.getZ()) area.column(x, z, MOUTH, SEA - 1, cord);

                // 黄昏带遗骸靠岩棚承托，锈板沿边缘沉积。不要把任何一块残骸放进主导线。
                for (int i = 0; i < SHELVES.length; i++) {
                    int[] p = SHELVES[i];
                    int dx = x - p[0], dz = z - p[2];
                    if (Math.abs(dx) > 9 || Math.abs(dz) > 6) continue;
                    double r = Math.hypot(dx * .79, dz);
                    if (r < 6.6 + rough * .12) {
                        area.column(x, z, p[1] - 2 - Math.max(0, (int) (6 - r)), p[1], (h & 7) == 3 ? steel : shelf);
                        if (r < 2.2) area.column(x, z, floor + 1, p[1] - 2, vein);
                        if (r > 5 && h % 3 == 0) area.set(x, p[1] + 1, z, steel);
                    }
                }
                area.set(x, 165, z, ceiling);
                if (x == -1 && z == -1) area.set(x, 166, z, material("oak_wainscot"));
            }
        }
    }

    private static final int[][] SHELVES = {{16, 118, 7}, {-21, 105, -7}, {-28, 78, 22}, {32, 45, -14}, {-43, 34, 2}};

    @Override
    protected void plan(RoomLayout layout, int x, int z, long seed, int radius) {
        landmark(layout, x, z, "level7/entrance", -6, ROOM - 1, 0, 12, 18);
        landmark(layout, x, z, "level7/hatch", -3, SEA - 3, -3, 6, 6);
        landmark(layout, x, z, "level7/mountain", -4, MOUTH - 1, -10, 10, 10);
        landmark(layout, x, z, "level7/fort", 70, SEA, 18, 8, 8);
        // 西方约 150 格的 09 号环台只留地标，不能进入尚未登记的维度。
        landmark(layout, x, z, "level7/ring", -158, 9, -8, 16, 16);
        for (var loc : SHELVES) landmark(layout, x, z, "level7/ossuary", loc[0] - 6, loc[1], loc[2] - 4, 12, 8);
    }
}
