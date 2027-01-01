package annina.world.generation.chunk_generator;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

/**
 * 第 8 层的宏观骨架。固定地标只规定大致范围，岩层、支路和主路在种子上仍有差异。
 * 玩法端也查同一份函数，不扫描或生成附近区块来判断玩家在哪种环境里。
 */
public final class CaveMap {
    public static final int FLOOR = 64;
    public static final BlockPos VENT = new BlockPos(6, FLOOR + 7, 344);
    public static final BlockPos RADIO = new BlockPos(-4, FLOOR, 197);
    public static final BlockPos JEWELS = new BlockPos(-67, FLOOR, 76);
    public static final BlockPos TAR = new BlockPos(-20, FLOOR, 240);
    public static final BlockPos SHAFT = new BlockPos(26, FLOOR, 72);
    public static final BlockPos WEB = new BlockPos(64, FLOOR, 72);

    public enum Habitat {
        CAVES, LAKE, TUBE, TROUGH, BREAKDOWN, LANE, MOVILE, HANDYLAND, OUTPOST, ROTTNEST, WEB, HIVE
    }

    private CaveMap() {}

    public static long seed(ServerWorld world) {
        return BackroomsChunkGenerator.layoutSeed(world.getSeed(), world);
    }

    /** 主路一直向南。靠近湖、营地和风口时缓慢回到中轴，入口和各块模板永远留出通行带。 */
    public static int road(long seed, int z) {
        double taper = Math.min(Math.abs((double) z) - 14, Math.min(Math.abs(z - 204.0) - 15, Math.abs(z - 338.0) - 25));
        double curve = 7 * Math.sin(z * .048 + (seed & 31)) + 3.5 * Math.sin(z * .11 + (seed >>> 5 & 15));
        return (int) Math.round(curve * MathHelper.clamp(taper / 22, 0, 1));
    }

    public static boolean onRoad(long seed, int x, int z) {
        return z >= -2 && z <= 356 && Math.abs(x - road(seed, z)) <= 2;
    }

    static double ellipse(int x, int z, int a, int b, double w, double d) {
        double u = (x - a) / w, v = (z - b) / d;
        return u * u + v * v;
    }

    public static Habitat habitat(int x, int z) {
        if (ellipse(x, z, 0, -4, 21, 23) < 1) return Habitat.LAKE;
        if (ellipse(x, z, -64, 76, 17, 48) < 1) return Habitat.LANE;
        if (ellipse(x, z, 64, 72, 17, 16) < 1) return Habitat.WEB;
        if (ellipse(x, z, 65, 140, 22, 24) < 1) return Habitat.MOVILE;
        if (ellipse(x, z, 0, 145, 21, 21) < 1) return Habitat.BREAKDOWN;
        if (ellipse(x, z, 0, 204, 20, 19) < 1) return Habitat.OUTPOST;
        if (ellipse(x, z, -72, 242, 39, 41) < 1) return Habitat.HANDYLAND;
        if (ellipse(x, z, 72, 248, 16, 20) < 1) return Habitat.HIVE;
        if (ellipse(x, z, 0, 332, 38, 42) < 1) return Habitat.ROTTNEST;
        if (Math.abs(x) <= 18 && z >= 76 && z <= 127) return Habitat.TROUGH;
        if (Math.abs(x) <= 18 && z > 18 && z < 76) return Habitat.TUBE;
        return Habitat.CAVES;
    }

    public static Habitat habitat(BlockPos pos) { return habitat(pos.getX(), pos.getZ()); }

    public static boolean floodBed(int x, int z) {
        return x >= 24 && x <= 39 && Math.abs(z - 140) <= 3;
    }

    public static boolean protectedArea(ServerWorld world, BlockPos pos) {
        Habitat habitat = habitat(pos);
        return habitat == Habitat.LAKE || habitat == Habitat.OUTPOST
                || onRoad(seed(world), pos.getX(), pos.getZ()) && habitat != Habitat.ROTTNEST;
    }

    /** 发光菌河通向第九之路的交会点，最后一跳取当前种子下的真实路心。 */
    public static BlockPos guideGoal(ServerWorld world, BlockPos pos) {
        if (Math.abs(pos.getZ() - 72) > 3) return new BlockPos(-60, FLOOR + 1, 72);
        int edge = road(seed(world), 72);
        return new BlockPos(Math.min(edge, pos.getX() + 8), FLOOR + 1, 72);
    }
}
