package annina.world.generation.chunk_generator;

import annina.world.generation.RoomLayout;
import com.mojang.serialization.MapCodec;
import net.minecraft.block.BlockState;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.ChunkGeneratorSettings;

import static annina.world.generation.chunk_generator.CaveMap.*;

/**
 * 第 8 层。沿主轴留出无须跳跃的第九之路，再叠加弯曲支洞、横向水沟、下层矿脉和钟形洞室。
 * 挖洞与生境均以绝对坐标求值，装饰只在同一组锚点上采样，生成顺序不会改变区块边界。
 */
public final class Level8ChunkGenerator extends DeepChunkGenerator {
    public static final MapCodec<Level8ChunkGenerator> CODEC = codec(Level8ChunkGenerator::new);
    public static final Vec3d ENTRY = new Vec3d(.5, FLOOR, .5);
    private static final String[] FUNGI = {"fungus_lilac", "fungus_red", "fungus_green", "fungus_blue"};
    private static final int[] JUNCTIONS = {72, 140, 240, 312};

    private Level8ChunkGenerator(BiomeSource source, RegistryEntry<ChunkGeneratorSettings> settings) {
        super(source, settings);
    }

    @Override protected MapCodec<? extends ChunkGenerator> getCodec() { return CODEC; }

    /** 在一个高度区间计算平滑噪声，垂直方向错开采样层，避免侧壁看成地面轮廓的直线拉伸。 */
    private static double strata(long seed, int x, int y, int z) {
        int layer = Math.floorDiv(y, 6);
        double t = Math.floorMod(y, 6) / 6.0;
        t *= t * (3 - 2 * t);
        return noise(seed + layer * 47L, x, z, 5) * (1 - t) + noise(seed + (layer + 1) * 47L, x, z, 5) * t;
    }

    static int crossing(int z) {
        int distance = 999;
        for (int center : JUNCTIONS) distance = Math.min(distance, Math.abs(center - z));
        return distance;
    }

    // 宏观支洞间距不依赖视距。远离主路仍有纵横交叉的空间，玩家不会在地图边界撞到方形围墙。
    private static double passage(long seed, int x, int z) {
        int u = Math.floorDiv(x + 32, 64), v = Math.floorDiv(z + 40, 80);
        double longitudinal = x - u * 64 - noise(seed + u, u, z, 36) * 11;
        double lateral = z - v * 80 - noise(~seed + v, x, v, 31) * 13;
        double raw = Math.max(4.8 - Math.abs(longitudinal), 3.8 - Math.abs(lateral));
        if (Math.abs(x) < 103 && z > -26 && z < 370) {
            if (u == 0) raw = Math.max(3.8 - Math.abs(lateral), -6);
            raw = Math.max(raw, 4.7 - crossing(z));
        }
        return raw;
    }

    /** 返回顶面相对高度。岩室取椭球的上半部，狭长洞穴保留接近圆形的横截面。 */
    private static double dome(int x, int z, Habitat biome) {
        return switch (biome) {
            case LAKE -> cap(ellipse(x, z, 0, -4, 21, 23), 12);
            case LANE -> cap(ellipse(x, z, -64, 76, 17, 48), 9);
            case MOVILE -> cap(ellipse(x, z, 65, 140, 22, 24), 10);
            case HANDYLAND -> cap(ellipse(x, z, -72, 242, 39, 41), 23);
            case OUTPOST -> cap(ellipse(x, z, 0, 204, 20, 19), 12);
            case ROTTNEST -> cap(ellipse(x, z, 0, 332, 38, 42), 15);
            case WEB -> cap(ellipse(x, z, 64, 72, 17, 16), 9);
            case HIVE -> cap(ellipse(x, z, 72, 248, 16, 20), 9);
            case BREAKDOWN -> Math.min(13, cap(ellipse(x, z, 0, 145, 21, 21), 18));
            default -> -10;
        };
    }

    private static double cap(double ratio, int height) { return height * Math.sqrt(Math.max(0, 1 - ratio)); }

    @Override
    void terrain(Patch area, long seed) {
        var rock = material("karst_bed");
        var chert = material("karst_chert");
        var slate = material("karst_slate");
        var loose = material("karst_loose");
        var drip = material("karst_drip");
        var cold = material("karst_cold");
        var soot = material("karst_carbon");
        var ochre = material("karst_ochre");
        var gravel = material("dry_sand");
        var pipe = material("verdigris");
        var ladder = piece("shaft_rungs", Direction.EAST);
        var spikes = piece("cave_spikes", Direction.SOUTH);
        var stalactite = piece("stalactite", Direction.SOUTH);
        var thread = piece("lantern_threads", Direction.SOUTH);
        var sprout = piece("river_flower", Direction.SOUTH);
        var fern = piece("jungle_fern", Direction.SOUTH);
        var rubble = piece("loose_stones", Direction.SOUTH);
        for (int z = area.z(); z < area.z() + 16; z++) {
            int road = road(seed, z);
            for (int x = area.x(); x < area.x() + 16; x++) {
                long hash = mix(seed, x, z);
                Habitat biome = habitat(x, z);
                int offset = x - road, lateral = Math.abs(offset);
                boolean route = z >= -3 && z < 363 && lateral <= 2;
                boolean transverse = Math.abs(x) < 95 && crossing(z) <= 2;
                boolean flat = route || transverse;
                double rough = noise(seed, x, z, 7) * 1.7 + noise(~seed, x, z, 3) * .7;
                double room = dome(x, z, biome);
                double span = passage(seed, x, z);
                if (z >= -13 && z < 365) span = Math.max(span, (biome == Habitat.TROUGH ? 6.8 : 4.6) - lateral);
                // 管状洞、深沟与坍塌厅：取多种空腔的并集，主路的安全净空最后钳制。
                double centre = Math.max(room, span > -1 ? 1 + 2.1 * Math.sqrt(span + 1) : -10);
                if (biome == Habitat.TROUGH && lateral <= 6) centre += 4.5;
                int roof = FLOOR + (int) Math.floor(centre + rough);
                if (flat) roof = Math.max(roof, FLOOR + 4);
                if (biome == Habitat.ROTTNEST && Math.abs(x) < 14 && Math.abs(z - 343) < 9)
                    roof = Math.max(roof, FLOOR + 11);
                int foot = FLOOR;
                int waterTop = 0;
                BlockState crust = (hash & 3) == 0 ? chert : drip;
                BlockState bottom = (hash & 3) == 0 ? loose : rock;
                switch (biome) {
                    case LAKE -> {
                        crust = ochre;
                        double pool = ellipse(x, z, 0, -8, 14, 7);
                        if (pool < 1) {
                            foot -= 1 + (int) (3 * (1 - pool));
                            waterTop = FLOOR - 1;
                            bottom = material("karst_pond");
                        }
                    }
                    case LANE -> {
                        crust = cold;
                        bottom = hash % 3 == 0 ? material("lane_bloom") : slate;
                        int bank = Math.abs(x + 64 - (int) (2 * Math.sin((z - 76) * .12)));
                        if (bank <= 2 && Math.abs(z - 76) < 38 && !transverse) {
                            foot -= bank == 0 ? 2 : 1;
                            waterTop = FLOOR - 1;
                            bottom = material("lane_river");
                        }
                    }
                    case ROTTNEST -> {
                        crust = hash % 4 == 0 ? cold : soot;
                        bottom = (hash & 3) == 1 ? material("jade_moss") : material("soil");
                    }
                    case MOVILE -> {
                        crust = hash % 3 == 0 ? material("muriatic") : material("sulfur_shelf");
                        bottom = (hash & 3) == 0 ? material("sulfur_dust") : material("bacterial_mat");
                        if (Math.abs(x - 65) <= 1) bottom = material("soaked_boards");
                        else if (!flat && x > 58 && x < 72 && Math.abs(z - 140) < 15) {
                            foot--;
                            waterTop = FLOOR - 1;
                            bottom = (hash & 1) == 0 ? material("karst_mud") : material("marsh");
                        }
                    }
                    case HANDYLAND -> {
                        bottom = hash % 3 == 0 ? material("black_soil") : material("blood_moss");
                        crust = hash % 2 == 0 ? soot : cold;
                    }
                    case WEB, HIVE -> crust = soot;
                    case OUTPOST -> bottom = gravel;
                    case TROUGH -> {
                        if (offset >= 3 && offset <= 5 && z > 79 && z < 124) {
                            foot -= offset == 4 ? 6 : 3;
                            waterTop = FLOOR - 1;
                            bottom = material("karst_pond");
                        }
                    }
                    case BREAKDOWN -> bottom = hash % 2 == 0 ? chert : loose;
                    default -> {
                        if (!flat && !route && span > 1 && Math.abs(x) > 17 && Math.abs(x) < 100 && z > 25 && z < 350)
                            bottom = hash % 3 == 0 ? slate : loose;
                    }
                }
                if (route) bottom = (hash & 7) == 2 ? gravel : ochre;
                if (Math.abs(x - TAR.getX()) <= 2 && Math.abs(z - TAR.getZ()) <= 2) bottom = material("ocean_tar");
                if (floodBed(x, z)) {
                    foot = FLOOR - 2;
                    roof = Math.max(roof, FLOOR + 5);
                    bottom = drip;
                }
                // 两侧低岸用水槽和半格踏阶衔接。无洪水时也有通向干岸的路。
                boolean floodStep = (x == 24 || x == 25 || x == 38 || x == 39) && Math.abs(z - 140) <= 3;
                if (floodStep && (x == 24 || x == 39)) foot++;
                boolean shaft = x >= 26 && x <= 28 && z >= 71 && z <= 73;
                int channel = 72 + (int) (3 * Math.sin((x - 26) * .1));
                boolean low = x >= 23 && x <= 72 && Math.abs(z - channel) <= 2;
                boolean shaft2 = x >= 63 && x <= 65 && z >= 69 && z <= 71;
                if (shaft || shaft2) { foot = 49; roof = Math.max(roof, FLOOR + 4); }
                // 在未挖通的列内保留约六十格厚的封闭岩体；岩缝外不生成不必要的超高实心区块。
                area.column(x, z, 32, 47, soot);
                if (low && !shaft && !shaft2) {
                    area.set(x, 48, z, slate);
                    area.column(x, z, 53, foot - 2, rock);
                } else area.column(x, z, 48, foot - 2, rock);
                area.set(x, foot - 1, z, bottom);
                if (waterTop > 0) area.column(x, z, foot, waterTop, WATER);
                if (floodStep) area.set(x, foot, z, piece("chert_stair", x < 30 ? Direction.EAST : Direction.WEST));
                if (shaft && x == 26 && z == 72 || shaft2 && x == 63 && z == 70)
                    area.column(x, z, 49, 64, ladder);

                roof = Math.max(foot, roof);
                int minimum = flat || shaft || shaft2 || floodBed(x, z) ? FLOOR + 3 : foot;
                // 岩壁内部的三维扰动只作用于洞缘。布置好的入口、踏阶、营地绝不被后一次噪声覆盖。
                if (room < 0 && !flat && !shaft && !shaft2 && !floodBed(x, z)) {
                    for (int y = foot; y < roof; y++) {
                        double slope = (y - FLOOR - 2) * .24;
                        if (span + 1.65 * strata(seed, x, y, z) - slope * slope < -.25)
                            area.set(x, y, z, (y + x) % 4 == 0 ? chert : crust);
                    }
                }
                roof = Math.max(roof, minimum);
                area.column(x, z, roof, roof + 1, crust);
                area.column(x, z, roof + 2, 93, rock);
                if (biome == Habitat.ROTTNEST && (x + 96) % 6 == 0 && Math.abs(z - 332) < 31) {
                    area.set(x, roof - 1, z, piece("brass_duct", Direction.EAST));
                    if (hash % 4 == 0) area.set(x, roof - 2, z, pipe);
                }
                if (biome == Habitat.LANE && roof >= 70 && hash % 3 == 0) area.set(x, roof - 1, z, thread);
                if (roof - foot < 4 || flat || waterTop > 0 || shaft || shaft2 || floodBed(x, z)) continue;
                if (biome == Habitat.LANE && (hash & 7) == 2) area.set(x, foot, z, sprout);
                if (biome == Habitat.LAKE && Math.abs(x) >= 7 && roof > 70 && (hash & 7) == 2)
                    area.prop("calcite_spear", x, foot, z, Direction.SOUTH);
                if ((biome == Habitat.BREAKDOWN || biome == Habitat.OUTPOST || biome == Habitat.LAKE
                        || biome == Habitat.ROTTNEST) && (hash & 15) == 0)
                    area.set(x, foot, z, rubble);
                if ((hash & 15) == 6 && roof >= 71 && biome != Habitat.LANE)
                    area.prop("ceiling_drops", x, roof - 2, z, Direction.SOUTH);
                if (biome == Habitat.ROTTNEST && (hash & 7) < 3 && Math.abs(x) > 4) area.set(x, foot, z, fern);
                if ((biome == Habitat.CAVES || biome == Habitat.TROUGH || biome == Habitat.TUBE)
                        && lateral >= 4 && (hash & 31) == 0) area.set(x, foot, z, spikes);
                if ((hash & 7) == 0 && biome != Habitat.LANE) area.set(x, roof - 1, z, stalactite);
            }
        }
        landmarks(area, seed);
    }

    private static void landmarks(Patch area, long seed) {
        // 侧井旁的告示和冷色矿灯先于井口出现，防止沿支洞直行时毫无预警坠落。
        area.prop("cave_detour", 24, FLOOR, 70, Direction.WEST);
        area.set(25, FLOOR, 73, piece("grotto_ice", Direction.SOUTH));
        area.prop("cave_detour", 61, FLOOR, 69, Direction.WEST);
        area.set(62, FLOOR, 70, piece("grotto_ice", Direction.SOUTH));
        area.set(8, FLOOR, 143, piece("grotto_ice", Direction.SOUTH));
        area.set(-16, FLOOR, 237, piece("grotto_orange", Direction.SOUTH));
        // 点光源只放在实际房间内。洞湖拾级、入口上方的滴石及浅滩使水面边缘可以辨认。
        for (int x : new int[]{-14, -9, 9, 14}) {
            area.set(x, FLOOR, -15, piece("grotto_ice", Direction.SOUTH));
            area.set(x, FLOOR, 1, piece("grotto_amber", Direction.SOUTH));
        }
        for (int z = 45; z <= 110; z += 9) {
            area.set(-70, FLOOR, z, piece("grotto_blue", Direction.SOUTH));
            area.set(-58, FLOOR, z + 1, piece("grotto_ice", Direction.SOUTH));
        }
        for (int x = -25; x <= 25; x += 5) {
            int z = 239 + (int) Math.round(Math.sin(x * .16) * 7);
            area.prop("aurora_fold", -72 + x, 77 + (int) (Math.sin(x * .13) * 1.6), z, Direction.SOUTH);
        }
        // 每隔 40 格立一次路牌，牌面朝东，在主路上向西看时左手就是南方。
        for (int z = 40; z <= 320; z += 40) {
            if (z == 200) continue;
            area.prop("ninth_way", road(seed, z) - 2, FLOOR, z, Direction.EAST);
        }
        // 先扩展一个网格搜索锚点，再裁剪。高大的菌盖和石指跨越区块时只能有一个统一的朝向。
        int ax = Math.floorDiv(area.x() - 8, 7), az = Math.floorDiv(area.z() - 8, 7);
        for (int a = ax; a <= ax + 5; a++) {
            for (int b = az; b <= az + 5; b++) {
                long h = mix(seed + 301, a, b);
                int x = a * 7 + (int) (h & 3), z = b * 7 + (int) (h >>> 2 & 3);
                Direction dir = Direction.fromHorizontal((int) (h >>> 6 & 3));
                if (ellipse(x, z, -72, 242, 33, 35) < 1) {
                    if (Math.abs(z - 240) > 2) {
                        area.prop("stone_hand_" + (1 + (int) (h >>> 12 & 7)), x, FLOOR, z, dir);
                        if ((h & 1) == 0) area.set(x + 2, FLOOR, z, piece("grotto_red", dir));
                    }
                    if ((h & 1) == 0) {
                        int y = FLOOR + (int) dome(x, z, Habitat.HANDYLAND) - 5;
                        area.prop("aurora_fold", x, y, z, Direction.SOUTH);
                    }
                }
                if (ellipse(x, z, 0, 332, 32, 35) < 1 && Math.abs(x - road(seed, z)) > 5 && Math.abs(x) > 4 && Math.abs(z - 312) > 3
                        && (Math.abs(x - 6) > 6 || Math.abs(z - 345) > 6)
                        && (Math.abs(x + 6) > 5 || Math.abs(z - 331) > 5)) {
                    int variant = (int) (h >>> 8 & 3);
                    area.prop(FUNGI[variant], x, FLOOR, z, dir);
                    if ((h & 1) != 0) {
                        var lamp = switch (variant) {
                            case 0 -> "grotto_lilac";
                            case 1 -> "grotto_orange";
                            case 2 -> "grotto_jade";
                            default -> "grotto_blue";
                        };
                        area.set(x + 2, FLOOR, z, piece(lamp, dir));
                    }
                }
                if (ellipse(x, z, 0, 145, 16, 15) < 1 && Math.abs(x - road(seed, z)) > 4) {
                    int y = FLOOR + 5 + (int) (h & 3);
                    var stone = material("karst_loose");
                    area.column(x, z, y, y + 1, stone);
                    area.set(x + 1, y, z, stone);
                    area.set(x, y, z + 1, material("karst_chert"));
                    area.set(x - 1, y - 2, z + 2, piece("floating_shard", dir));
                }
            }
        }
    }

    @Override
    protected void plan(RoomLayout layout, int x, int z, long seed, int radius) {
        int y = FLOOR - 1;
        landmark(layout, x, z, "level8/landing", -5, y, 0, 10, 12);
        landmark(layout, x, z, "level8/lane", -69, y, 72, 11, 10);
        landmark(layout, x, z, "level8/web", 60, y, 73, 8, 8);
        landmark(layout, x, z, "level8/breakdown", -18, y, 140, 8, 8);
        landmark(layout, x, z, "level8/survey", 62, y, 135, 8, 10);
        landmark(layout, x, z, "level8/hollow_nest", -9, y, 195, 18, 18);
        landmark(layout, x, z, "level8/hive_rim", 68, y, 243, 8, 12);
        // 神殿和风口在主路两侧，沿中轴走不必跳到祭台上。
        landmark(layout, x, z, "level8/temple", -9, y, 328, 7, 7);
        landmark(layout, x, z, "level8/shaft", 4, y, 342, 6, 7);
    }
}
