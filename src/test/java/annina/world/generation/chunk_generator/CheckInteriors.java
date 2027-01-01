package annina.world.generation.chunk_generator;

import annina.block.custom.FixtureBlock;
import annina.init.BackroomsLevels;
import annina.init.InteriorBlocks;
import annina.world.generation.RoomLayout;
import annina.world.levels.BackroomsLevel;
import annina.world.levels.BranchRoutes;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.structure.StructureTemplateManager;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.EmptyBlockView;

import java.util.*;

/** 检查抽象房间的连接，再用真实方块碰撞框验证通路，不能仅靠模板名判断出口可用。 */
final class CheckInteriors {
    private static final BlockState AIR = Blocks.AIR.getDefaultState();
    private static final List<Direction> SIDES = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);

    static void verify(StructureTemplateManager manager, Map<Identifier, StructureTemplate> templates) {
        int plans = 0;
        for (var floor : InteriorPlan.Floor.values()) {
            for (long seed : new long[]{0L, 1L, -11L, 441122L, Long.MAX_VALUE, Long.MIN_VALUE}) {
                for (int x = -4; x <= 4; x++) {
                    for (int z = -4; z <= 4; z++) {
                        graph(floor, seed, x, z);
                        plans++;
                    }
                }
            }
        }
        int layouts = 0;
        for (var entry : templates.entrySet()) {
            String id = entry.getKey().getPath();
            if (!id.matches("level[345]/.*") || entry.getValue().getSize().getZ() != 16) continue;
            for (var rotation : BlockRotation.values()) {
                var pos = switch (rotation) {
                    case NONE -> new BlockPos(0, 19, 0);
                    case CLOCKWISE_90 -> new BlockPos(15, 19, 0);
                    case CLOCKWISE_180 -> new BlockPos(15, 19, 15);
                    case COUNTERCLOCKWISE_90 -> new BlockPos(0, 19, 15);
                };
                BackroomsLevel level = switch (id.substring(0, 6)) {
                    case "level3" -> BackroomsLevels.LEVEL3_BACKROOMS_LEVEL;
                    case "level4" -> BackroomsLevels.LEVEL4_BACKROOMS_LEVEL;
                    default -> BackroomsLevels.LEVEL5_BACKROOMS_LEVEL;
                };
                var layout = new RoomLayout(manager, level, 123, 0, 0);
                layout.add(entry.getKey(), pos, rotation);
                verifyRoom(id, rotation, level, blocks(layout.finish()));
                layouts++;
            }
        }
        if (layouts < 136) throw new AssertionError("室内模板不足 " + layouts);
        for (var kind : InteriorBlocks.Kind.values()) {
            if (BranchRoutes.destination(BackroomsLevels.LEVEL324_WORLD_KEY, kind) != null)
                throw new AssertionError("324 意外开放");
        }
        System.out.printf("支线检查通过：%d 个跨区域布局，%d 份旋转房间，正负方向检修门与回程。%n", plans, layouts);
    }

    private static void graph(InteriorPlan.Floor floor, long seed, int x, int z) {
        InteriorPlan plan = new InteriorPlan(floor, seed, x, z);
        Set<Integer> seen = new HashSet<>();
        Set<String> names = new HashSet<>();
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        queue.add(12);
        while (!queue.isEmpty()) {
            int cell = queue.remove();
            if (!seen.add(cell)) continue;
            var room = plan.at(cell % 5, cell / 5);
            names.add(room.name());
            if (room.isSuiteHall() && room.doors() != 5 && room.doors() != 10) throw new AssertionError("客房通道方向错误");
            for (int k = 0; k < 4; k++) {
                var dir = SIDES.get(k);
                int a = cell % 5 + dir.getOffsetX(), b = cell / 5 + dir.getOffsetZ();
                boolean outside = a < 0 || b < 0 || a > 4 || b > 4;
                var neighbor = outside ? new InteriorPlan(floor, seed, x + dir.getOffsetX(), z + dir.getOffsetZ()) : plan;
                if (room.open(k) != neighbor.at(Math.floorMod(a, 5), Math.floorMod(b, 5)).open((k + 2) % 4)) {
                    throw new AssertionError("相邻房间开口不一致 " + floor + " " + x + "/" + z + "/" + cell);
                }
                if (room.open(k) && !outside) queue.add(a + 5 * b);
            }
        }
        if (seen.size() != 25 || !names.containsAll(switch (floor) {
            case STATION -> List.of("generator_lift", "hotel_lift");
            case OFFICE -> List.of("stairwell", "transfer", "maintenance");
            case HOTEL -> List.of("stairwell", "lift_lobby", "boiler");
        })) throw new AssertionError("房间或出口不连通 " + floor + " " + names);
    }

    private static Map<BlockPos, BlockState> blocks(List<RoomLayout.Room> rooms) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (var room : rooms) {
            var transform = new StructurePlacementData().setRotation(room.rotation());
            var palette = transform.getRandomBlockInfos(room.template().blockInfoLists, room.origin());
            for (var info : palette.getAll()) {
                BlockPos pos = StructureTemplate.transform(transform, info.pos()).add(room.origin());
                out.put(pos, info.state().rotate(room.rotation()));
            }
        }
        return out;
    }

    private static boolean solid(Map<BlockPos, BlockState> blocks, BlockPos p) {
        return !blocks.getOrDefault(p, AIR).getCollisionShape(EmptyBlockView.INSTANCE, p).isEmpty();
    }

    private static boolean fits(Map<BlockPos, BlockState> blocks, BlockPos feet) {
        return solid(blocks, feet.down()) && !solid(blocks, feet) && !solid(blocks, feet.up());
    }

    private static void verifyRoom(String name, BlockRotation rotation, BackroomsLevel level, Map<BlockPos, BlockState> blocks) {
        String label = name + "/" + rotation;
        List<BlockPos> starts = new ArrayList<>();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                if (!solid(blocks, new BlockPos(x, 19, z))) throw new AssertionError(label + " 缺少地板");
            }
        }
        for (Direction dir : SIDES) {
            boolean suite = name.matches("level5/(promenade|wing|gallery)");
            if (suite && dir.getAxis() == rotation.rotate(Direction.EAST).getAxis()) continue;
            for (int i = 6; i < 10; i++) {
                var feet = switch (dir) {
                    case NORTH -> new BlockPos(i, 20, 0);
                    case SOUTH -> new BlockPos(i, 20, 15);
                    case WEST -> new BlockPos(0, 20, i);
                    default -> new BlockPos(15, 20, i);
                };
                if (!fits(blocks, feet)) throw new AssertionError(label + " 门槛堵塞 " + feet);
                starts.add(feet);
            }
        }

        // 不允许从某个房间绕到邻居再回来，不允许跳上家具。每格上下高度差只对真实楼梯放行。
        Set<BlockPos> seen = new HashSet<>();
        var queue = new ArrayDeque<BlockPos>();
        queue.add(starts.getFirst());
        while (!queue.isEmpty()) {
            var p = queue.remove();
            if (!seen.add(p)) continue;
            for (var direction : SIDES) {
                var q = p.offset(direction);
                if (q.getX() < 0 || q.getZ() < 0 || q.getX() >= 16 || q.getZ() >= 16) continue;
                if (fits(blocks, q)) queue.add(q);
                if (blocks.getOrDefault(q, AIR).isOf(InteriorBlocks.fixture("landing_steps"))
                        && fits(blocks, q.up())) queue.add(q.up());
                if (blocks.getOrDefault(p.down(), AIR).isOf(InteriorBlocks.fixture("landing_steps"))
                        && fits(blocks, q.down())) queue.add(q.down());
            }
        }
        if (!seen.containsAll(starts)) throw new AssertionError(label + " 通道不连通 " + seen.size());
        blocks.forEach((pos, state) -> {
            if (!(state.getBlock() instanceof FixtureBlock fixture)) return;
            var root = fixture.root(pos, state);
            var base = blocks.getOrDefault(root, AIR);
            if (!base.isOf(fixture) || fixture.part(base) != 0 || base.get(FixtureBlock.FACING) != state.get(FixtureBlock.FACING)) {
                throw new AssertionError(label + " 多格设施的基座错误 " + pos + " " + state);
            }
            if (!fixture.kind().isExit() || fixture.part(state) != 0) return;
            if (BranchRoutes.destination(level.getWorldKey(), fixture.kind()) == null
                    || !seen.contains(pos.offset(state.get(FixtureBlock.FACING)))) {
                throw new AssertionError(label + " 不可达的出口 " + pos + " " + state);
            }
        });
    }

    static void doors(BackroomsChunkGenerator generator, StructureTemplateManager manager, BackroomsLevel level) {
        for (int r : new int[]{200, 201, 255, 256, 300, 321, 1000}) {
            for (int sign : new int[]{-1, 1}) {
                for (int center : new int[]{sign * (r / 2), sign * (r - r / 4)}) {
                    for (int z = center - 2; z <= center + 2; z++) {
                        int start = Math.floorDiv(z, 16) * 16;
                        var layout = new RoomLayout(manager, level, 441122, -16, start);
                        generator.plan(layout, -16, start, 441122, r);
                        var states = blocks(layout.finish());
                        if (!fits(states, new BlockPos(0, 20, z))) throw new AssertionError("原主线被阻塞 " + z);
                        if (z == center) {
                            var state = states.get(new BlockPos(-3, 20, center));
                            if (!(state.getBlock() instanceof FixtureBlock door)
                                    || !fits(states, new BlockPos(-1, 20, center))
                                    || !fits(states, new BlockPos(-2, 20, center))
                                    || BranchRoutes.destination(level.getWorldKey(), door.kind()) != (Math.abs(center) == r / 2
                                    ? BackroomsLevels.LEVEL3_BACKROOMS_LEVEL : BackroomsLevels.LEVEL4_BACKROOMS_LEVEL)) {
                                throw new AssertionError("侧门缺失或目标错误 " + z);
                            }
                        }
                    }
                }
            }
            var dest = BranchRoutes.returnPoint(r);
            var start = BlockPos.ofFloored(dest);
            var layout = new RoomLayout(manager, level, 441122, 0, 0);
            generator.plan(layout, 0, (start.getZ() >> 4) * 16, 441122, r);
            if (Math.abs(dest.z) >= r || !fits(blocks(layout.finish()), start)) throw new AssertionError("维修门回程不安全");
        }
    }
}
