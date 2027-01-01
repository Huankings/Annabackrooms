package annina.world.generation.chunk_generator;

import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;

/**
 * 一张 5×5 的室内区域图。每个节点是一个 16 格房间，低四位依次表示北、东、南、西出入口。
 * 规划时不接触 World 或模板管理器，所以算边界连接、判定生物栖息地均不需要读相邻区块。
 */
public final class InteriorPlan {
    public static final int SIZE = 5;
    private static final int MID = SIZE * SIZE / 2;
    private static final int[] DX = {0, 1, 0, -1};
    private static final int[] DZ = {-1, 0, 1, 0};

    public enum Floor {
        STATION("level3", "bulkhead"), OFFICE("level4", "partition"), HOTEL("level5", "partition");

        public final String path;
        public final String seal;

        Floor(String path, String seal) {
            this.path = path + "/";
            this.seal = this.path + seal;
        }
    }

    public record Room(String name, BlockRotation rotation, int doors) {
        public boolean open(int direction) { return (doors & (1 << direction)) != 0; }
        public boolean isSuiteHall() {
            return name.equals("promenade") || name.equals("wing") || name.equals("gallery");
        }
        public boolean hot() {
            return name.equals("hive") || name.equals("boiler") || name.equals("manifold");
        }
    }

    private final List<Room> cells;

    public Room at(int x, int z) {
        return cells.get(x + z * SIZE);
    }

    private static boolean inside(int x, int z) {
        return x >= 0 && x < SIZE && z >= 0 && z < SIZE;
    }

    /** 两块区域分别用同一条边上较小的区域坐标计算开口，和谁先生成、房间如何随机都无关。 */
    private static int crossing(long seed, int rx, int rz, int axis) {
        return new CheckedRandom.Splitter(seed).split(rx, axis + 31, rz).nextInt(SIZE);
    }

    private static void connect(int[] links, int a, int dir, int b) {
        links[a] |= 1 << dir;
        links[b] |= 1 << ((dir + 2) & 3);
    }

    private static boolean forbidden(int a, int b, int dir, boolean corridor) {
        // 起始旅馆走廊两侧是有门的客房，不能把横向连边画到床后的墙里。
        return corridor && (a == MID || b == MID) && (dir & 1) != 0;
    }

    private static int[] maze(Floor floor, long seed, int rx, int rz, Random random) {
        int[] links = new int[SIZE * SIZE];
        boolean[] visited = new boolean[links.length];
        int[] stack = new int[links.length];
        int[] choices = new int[4];
        int head = 0;
        stack[head] = MID;
        visited[MID] = true;
        boolean corridor = rx == 0 && rz == 0 && floor == Floor.HOTEL;

        // 随机深搜先连通全部房间，再按层级补环路。办公室开口多，发电站会出现尽头和回折。
        while (head >= 0) {
            int a = stack[head];
            int count = 0;
            for (int dir = 0; dir < 4; dir++) {
                int x = a % SIZE + DX[dir], z = a / SIZE + DZ[dir];
                int b = x + SIZE * z;
                if (inside(x, z) && !visited[b] && !forbidden(a, b, dir, corridor)) choices[count++] = dir;
            }
            if (count == 0) {
                head--;
                continue;
            }
            int dir = choices[random.nextInt(count)];
            int b = a + DX[dir] + SIZE * DZ[dir];
            connect(links, a, dir, b);
            visited[b] = true;
            stack[++head] = b;
        }
        int percent = switch (floor) { case STATION -> 14; case OFFICE -> 90; case HOTEL -> 12; };
        for (int a = 0; a < links.length; a++) {
            for (int dir = 1; dir <= 2; dir++) {
                int x = a % SIZE + DX[dir], z = a / SIZE + DZ[dir];
                int b = x + SIZE * z;
                if (inside(x, z) && !forbidden(a, b, dir, corridor) && random.nextInt(100) < percent) {
                    connect(links, a, dir, b);
                }
            }
        }
        if (rx == 0 && rz == 0) {
            connect(links, MID, 0, MID - SIZE);
            connect(links, MID, 2, MID + SIZE);
        }
        links[crossing(seed, rx, rz - 1, 0)] |= 1;
        links[SIZE - 1 + SIZE * crossing(seed, rx, rz, 1)] |= 2;
        links[SIZE * (SIZE - 1) + crossing(seed, rx, rz, 0)] |= 4;
        links[SIZE * crossing(seed, rx - 1, rz, 1)] |= 8;
        return links;
    }

    private static String pick(Random random, String... names) {
        return names[random.nextInt(names.length)];
    }

    public InteriorPlan(Floor floor, long seed, int rx, int rz) {
        Random random = new CheckedRandom.Splitter(seed).split(rx, floor.ordinal() + 3, rz);
        int[] doors = maze(floor, seed, rx, rz, random);
        List<Integer> slots = new ArrayList<>();
        String[] tags = new String[doors.length];
        boolean entrance = rx == 0 && rz == 0;
        if (entrance) {
            tags[MID] = switch (floor) {
                case STATION -> "distribution";
                case OFFICE -> "reception";
                case HOTEL -> "promenade";
            };
        }

        // 每个区域都有回程和向前的选择。优先把地标放在非直廊，以保留旅馆成排的双侧客房。
        for (int index = 0; index < doors.length; index++) {
            if (tags[index] == null) slots.add(random.nextInt(slots.size() + 1), index);
        }
        if (floor == Floor.HOTEL) slots.sort(java.util.Comparator.comparing(i -> doors[i] == 5 || doors[i] == 10));
        List<String> guaranteed = switch (floor) {
            case STATION -> List.of("generator_lift", "hotel_lift", "assembly", "sludge_plant", "generator");
            case OFFICE -> List.of("maintenance", "transfer", "stairwell", "ribbon", "break_room");
            case HOTEL -> List.of("lift_lobby", "stairwell", "beverly", "hive", "boiler");
        };
        for (int i = 0; i < guaranteed.size(); i++) tags[slots.get(i)] = guaranteed.get(i);
        if (floor == Floor.STATION && (entrance || random.nextInt(4) == 0)) tags[slots.get(5)] = "sanctum";

        var result = new ArrayList<Room>(doors.length);
        for (int i = 0; i < tags.length; i++) {
            BlockRotation rotation = entrance && i == MID ? BlockRotation.NONE : BlockRotation.values()[random.nextInt(4)];
            if (tags[i] == null) {
                tags[i] = switch (floor) {
                    case STATION -> pick(random, "raceway", "caged", "elbow", "short_circuit", "distribution",
                            "raceway", "elbow", "switchyard", "generator", "assembly", "sludge_plant");
                    case OFFICE -> random.nextInt(5) < 3 ? "open_" + random.nextInt(5)
                            : pick(random, "ribbon", "filing", "break_room", "reception");
                    case HOTEL -> {
                        if (doors[i] == 5 || doors[i] == 10) {
                            rotation = doors[i] == 5 ? BlockRotation.NONE : BlockRotation.CLOCKWISE_90;
                            if (random.nextBoolean()) rotation = rotation.rotate(BlockRotation.CLOCKWISE_180);
                            yield pick(random, "promenade", "wing", "gallery");
                        }
                        yield pick(random, "recess", "recess", "mirror_hall", "boiler", "manifold");
                    }
                };
            }
            result.add(new Room(tags[i], rotation, doors[i]));
        }
        cells = List.copyOf(result);
    }
}
