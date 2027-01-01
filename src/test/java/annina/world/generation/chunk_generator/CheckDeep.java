package annina.world.generation.chunk_generator;

import annina.block.custom.FixtureBlock;
import annina.cca_stuff.CaveFlood;
import annina.init.InteriorBlocks;
import annina.world.generation.RoomLayout;
import annina.world.levels.BackroomsLevel;
import annina.world.levels.BranchRoutes;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.structure.StructureTemplateManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EmptyBlockView;

import java.util.*;

import static annina.init.BackroomsLevels.*;

/** 对三种真实生成器做裁剪、连通、门前净空和水线回归。不需要启动客户端或打开任何存档。 */
final class CheckDeep {
    private static final long[] SEEDS = {441122, 0, -11, Long.MIN_VALUE, Long.MAX_VALUE, 12398765};
    private static long writes;
    private final DeepChunkGenerator generator;
    private final BackroomsLevel level;
    private final StructureTemplateManager manager;
    private int chunks;
    private long seed;
    private final Map<Long, BlockState[]> cache = new LinkedHashMap<>(64, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Long, BlockState[]> entry) { return size() > 32; }
    };

    private CheckDeep(DeepChunkGenerator generator, StructureTemplateManager manager, BackroomsLevel level) {
        this.generator = generator;
        this.manager = manager;
        this.level = level;
    }

    static int verify(DeepChunkGenerator generator, StructureTemplateManager manager, BackroomsLevel level) {
        var test = new CheckDeep(generator, manager, level);
        long start = writes;
        if (generator instanceof Level6ChunkGenerator) checkRoutes();
        for (long seed : SEEDS) {
            test.cache.clear();
            test.seed = seed ^ level.getWorldKey().getValue().toString().hashCode();
            var feet = BlockPos.ofFloored(level.getSpawnPos());
            test.ground(feet);
            test.chunk(-32, -32);
            if (!Arrays.equals(test.chunk(-16, 0), test.chunk(-16, 0))) throw new AssertionError("重复生成不一致");
            if (generator instanceof Level6ChunkGenerator g) test.maze(g);
            if (generator instanceof Level7ChunkGenerator) test.sea();
            if (generator instanceof Level8ChunkGenerator) test.caves();
        }
        System.out.printf("%s 通过 %d 个地形区块，%d 次地形写入，含负坐标、入口和出口检查。%n",
                level.getLevelId(), test.chunks, writes - start);
        return test.chunks;
    }

    private static void checkRoutes() {
        // 全量枚举方块行为与源维度，意外放宽某条旧门规则也必须使测试失败。
        var expected = Set.of("2>3", "2>4", "3>4", "3>5", "4>2", "4>3", "4>5", "5>3", "5>4",
                "4>6", "5>6", "6>5", "6>7", "7>6", "7>8", "8>2");
        var actual = new HashSet<String>();
        for (var source : definitions.values()) {
            for (var kind : InteriorBlocks.Kind.values()) {
                var dest = BranchRoutes.destination(source, kind);
                if (dest == null) continue;
                String edge = source.getValue().getPath().replace("level", "") + ">" + dest.getLevelId().replace("level", "");
                if (!kind.isExit() || !actual.add(edge)) throw new AssertionError("无效或重复的出口 " + edge + " " + kind);
            }
        }
        if (!expected.equals(actual)) throw new AssertionError("方案 A 的主动出口不符 " + actual);
        if (LEVEL6_BACKROOMS_LEVEL.allowsTorch().value() || !LEVEL7_BACKROOMS_LEVEL.allowsTorch().value()
                || !LEVEL8_BACKROOMS_LEVEL.allowsTorch().value()) throw new AssertionError("深层手电权限错误");
    }

    private BlockState[] chunk(int x, int z) {
        chunks++;
        BlockState[] blocks = new BlockState[212 * 256];
        var target = new DeepChunkGenerator.Patch(x, z, (a, y, b, state) -> {
            if (a < x || a >= x + 16 || b < z || b >= z + 16 || y < 0 || y >= 212)
                throw new AssertionError("越界写入 " + x + "/" + z + " " + new BlockPos(a,y,b));
            blocks[y * 256 + (b - z) * 16 + a - x] = state;
            writes++;
        });
        generator.terrain(target, seed);
        var layout = new RoomLayout(manager, level, seed, x, z);
        generator.plan(layout, x, z, seed, 300);
        var placed = new HashMap<BlockPos, BlockState>();
        CheckLayouts.checkPlacement(layout.finish(), x, z, 16, placed);
        placed.forEach((p, state) -> target.set(p.getX(), p.getY(), p.getZ(), state));
        return blocks;
    }

    private BlockState get(BlockPos pos) {
        int x = pos.getX(), z = pos.getZ();
        var states = cache.computeIfAbsent(BlockPos.asLong(x >> 4, 0, z >> 4), k -> chunk(x & ~15, z & ~15));
        var state = states[pos.getY() * 256 + (z & 15) * 16 + (x & 15)];
        return state == null ? Blocks.AIR.getDefaultState() : state;
    }

    private boolean solid(BlockPos pos) {
        return !get(pos).getCollisionShape(EmptyBlockView.INSTANCE, pos).isEmpty();
    }

    private void ground(BlockPos pos) {
        if (!solid(pos.down()) || !get(pos).getFluidState().isEmpty() || solid(pos) || solid(pos.up()))
            throw new AssertionError("落脚点不可通行 " + level.getLevelId() + " " + seed + " " + pos
                    + " " + get(pos.down()) + " " + get(pos) + " " + get(pos.up()));
    }

    private void fixture(BlockPos pos, String expected) {
        var state = get(pos);
        if (!(state.getBlock() instanceof FixtureBlock fixture) || fixture != InteriorBlocks.fixture(expected))
            throw new AssertionError("预期 " + expected + " 实际 " + state + " " + pos);
        var root = fixture.root(pos, state);
        if (!get(root).isOf(fixture) || fixture.part(get(root)) != 0) throw new AssertionError("基座缺失 " + root);
        if (fixture.kind().isExit() && BranchRoutes.destination(level.getWorldKey(), fixture.kind()) == null)
            throw new AssertionError("出口去向无效 " + state + " " + level.getLevelId());
    }

    private void maze(Level6ChunkGenerator g) {
        for (int rx = -2; rx <= 2; rx++) for (int rz = -2; rz <= 2; rz++) {
            var maze = g.maze(seed, rx * 96, rz * 96);
            var east = g.maze(seed, rx * 96 + 96, rz * 96);
            var south = g.maze(seed, rx * 96, rz * 96 + 96);
            for (int i = 0; i < 96; i++) {
                if (maze.walk(maze.left + 95, maze.top + i) != east.walk(east.left, maze.top + i)
                        || maze.walk(maze.left + i, maze.top + 95) != south.walk(maze.left + i, south.top))
                    throw new AssertionError("迷宫边缘错位");
                for (int j = 0; j < 96; j++) {
                    BlockPos p = new BlockPos(maze.left + i, 32, maze.top + j);
                    if (!maze.walk(p.getX(), p.getZ())) continue;
                    if (maze.hint(p, false) == null || maze.hint(p, true) == null) throw new AssertionError("存在孤立走廊 " + p);
                    if (rx == 0 && rz == 0 && !(i >= 82 && i <= 85 && j >= 83 && j <= 87)) ground(p);
                }
            }
        }
        fixture(new BlockPos(3, 32, -14), "pipe_v");
        fixture(new BlockPos(36, 30, 39), "wave_07");
        ground(new BlockPos(36, 30, 37));
        fixture(new BlockPos(36, 31, 35), "hush_stair");
        fixture(new BlockPos(36, 30, 36), "hush_stair");
    }

    private void sea() {
        fixture(new BlockPos(0, 196, 16), "wet_return");
        fixture(new BlockPos(3, 194, 1), "diving_station");
        fixture(Level7ChunkGenerator.ROPE_TOP, "escape_rope");
        // 门口落水脚面为 Y=164.45，头部会短暂进入 166。只检查起跳格会遗漏一帧窒息伤害。
        for (int y = 160; y <= 166; y++) if (solid(new BlockPos(0, y, 0)))
            throw new AssertionError("海门净空不足 Y=" + y);
        for (int y = 56; y < 160; y++) {
            var p = new BlockPos(1, y, 2);
            fixture(p, "descent_line");
            if (get(p).getFluidState().isEmpty() || get(p.west()).getFluidState().isEmpty() || solid(p.west()))
                throw new AssertionError("导线或潜水路径缺水 " + p + " " + get(p) + "/" + get(p).getFluidState() + " " + get(p.west()) + "/" + get(p.west()).getFluidState());
        }
        for (int z = -7; z <= 2; z++) for (int y = 56; y < 58; y++) {
            var p = new BlockPos(0, y, z);
            if (solid(p) || get(p).getFluidState().isEmpty()) throw new AssertionError("山洞堵塞 " + p);
        }
        fixture(Level7ChunkGenerator.ARCH, "benthic_arch");
        fixture(new BlockPos(-151, 10, -1), "ring_cap");
        fixture(new BlockPos(72, 161, 20), "fort_wreck");
    }

    private void caves() {
        int prev = 0;
        for (int z = 0; z <= 353; z++) {
            int cx = CaveMap.road(seed, z);
            if (Math.abs(cx - prev) > 2) throw new AssertionError("路标横移过快");
            // 折角处也必须存在水平衔接，不能依赖对角穿墙或跳跃。
            for (int x = Math.min(prev, cx); x <= Math.max(prev, cx); x++) ground(new BlockPos(x, 64, z));
            prev = cx;
        }
        fixture(CaveMap.VENT, "return_duct");
        for (int i = 0; i < 7; i++) fixture(new BlockPos(6, 64 + i, 345), "shaft_rungs");
        for (int x = 0; x <= 6; x++) ground(new BlockPos(x, 64, 347));
        fixture(CaveMap.RADIO, "hollow_nest");
        fixture(CaveMap.JEWELS, "xenon_cluster");
        fixture(new BlockPos(27, 62, 140).west(2), "chert_stair");
        if (CaveFlood.height(1599) != 0 || CaveFlood.height(1600) != 1 || CaveFlood.height(1640) != 2
                || CaveFlood.height(1980) != 1 || CaveFlood.height(2020) != 0) throw new AssertionError("潮汐异常");
        if (BranchRoutes.destination(LEVEL4_WORLD_KEY, InteriorBlocks.Kind.TO_DARK) != LEVEL6_BACKROOMS_LEVEL
                || BranchRoutes.destination(LEVEL5_WORLD_KEY, InteriorBlocks.Kind.TO_DARK) != LEVEL6_BACKROOMS_LEVEL
                || BranchRoutes.destination(LEVEL8_WORLD_KEY, InteriorBlocks.Kind.TO_PIPES) != LEVEL2_BACKROOMS_LEVEL)
            throw new AssertionError("支线接入断开");
    }
}
