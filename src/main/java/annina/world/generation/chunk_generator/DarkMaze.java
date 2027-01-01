package annina.world.generation.chunk_generator;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.Arrays;
import java.util.SplittableRandom;

/**
 * 每 96 格一张冷廊图，走廊中心间隔八格。先挖连通树，再补环路和共享边界，
 * 最后在实际可走的方块上反向广搜。波声会绕过拐角，不会错误地引导玩家撞向薄墙。
 */
public final class DarkMaze {
    public static final int SIZE = 96;
    private static final int CELLS = 12;
    private static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};
    private static final int V = 4 * CELLS + 6, SEA = 10 * CELLS + 10;
    private final boolean[] floor = new boolean[SIZE * SIZE];
    private final short[] boiler;
    private final short[] ocean;
    final int left, top;
    final int switchX, switchZ;

    public record Hint(Vec3d towards, int distance, boolean boiler) {}

    public static int region(int pos) { return Math.floorDiv(pos + SIZE / 2, SIZE); }

    DarkMaze(long seed, int rx, int rz) {
        left = rx * SIZE - SIZE / 2;
        top = rz * SIZE - SIZE / 2;
        var rng = new SplittableRandom(DeepChunkGenerator.mix(seed, rx, rz));
        int[] mask = new int[CELLS * CELLS];
        int[] stack = new int[mask.length];
        boolean[] seen = new boolean[mask.length];
        int head = 0;
        seen[V] = seen[SEA] = seen[0] = true;
        while (head >= 0) {
            int a = stack[head];
            int k = -1, count = 0;
            for (int i = 0; i < 4; i++) {
                int x = a % CELLS + DX[i], z = a / CELLS + DZ[i];
                if (x < 0 || z < 0 || x >= CELLS || z >= CELLS || seen[z * CELLS + x]) continue;
                if (rng.nextInt(++count) == 0) k = i;
            }
            if (k < 0) {
                head--;
                continue;
            }
            int b = connect(mask, a, k);
            seen[b] = true;
            stack[++head] = b;
        }
        for (int a = 0; a < mask.length; a++) {
            for (int k = 1; k <= 2; k++) {
                int b = a + DX[k] + DZ[k] * CELLS;
                if (a % CELLS + DX[k] >= CELLS || b >= mask.length || a == V || a == SEA || b == V || b == SEA) continue;
                if (rng.nextInt(100) < 23) connect(mask, a, k);
            }
        }
        // 固定两个端点只朝一个方向开口，楼梯背后不可还有被门板堵住的必经道路。
        connect(mask, V, 2);
        connect(mask, SEA, 0);
        connect(mask, 5 * CELLS + 6, 2);
        connect(mask, 6 * CELLS + 6, 2);
        mask[edge(seed, rx, rz - 1)] |= 1;
        mask[CELLS - 1 + CELLS * edge(~seed, rx, rz)] |= 2;
        mask[(CELLS - 1) * CELLS + edge(seed, rx, rz)] |= 4;
        mask[CELLS * edge(~seed, rx - 1, rz)] |= 8;

        int panel = -1;
        for (int a = 0; a < mask.length; a++) {
            int x = a % CELLS * 8, z = a / CELLS * 8;
            for (int v = 0; v < 8; v++) for (int u = 0; u < 8; u++) {
                boolean middleX = u >= 3 && u <= 5, middleZ = v >= 3 && v <= 5;
                boolean pass = middleX && middleZ
                        || middleX && (mask[a] & (v < 3 ? 1 : 4)) != 0
                        || middleZ && (mask[a] & (u < 3 ? 8 : 2)) != 0;
                if (a == V) pass = u >= 2 && u <= 5 && v >= 2 && (v <= 6 || u >= 3);
                if (a == SEA) pass = u >= 2 && u <= 5 && (v >= 2 || u >= 3);
                // 门板本身不纳入导航，目标是站在门前即可右键的位置。
                if (a == V && v == 2 || a == SEA && v == 7) pass = false;
                floor[(z + v) * SIZE + x + u] = pass;
            }
            if (a != V && a != SEA && (mask[a] & 2) == 0 && a != 78 && (panel == -1 || rng.nextInt(12) == 0))
                panel = a;
        }
        switchX = left + panel % CELLS * 8 + 5;
        switchZ = top + panel / CELLS * 8 + 4;
        boiler = distances(52, 36);
        ocean = distances(84, 85);
    }

    private static int connect(int[] mask, int a, int dir) {
        int b = a + DX[dir] + DZ[dir] * CELLS;
        mask[a] |= 1 << dir;
        mask[b] |= 1 << ((dir + 2) & 3);
        return b;
    }

    private static int edge(long seed, int x, int z) {
        return Math.floorMod(DeepChunkGenerator.mix(seed, x, z), CELLS);
    }

    private short[] distances(int x, int z) {
        short[] costs = new short[floor.length];
        Arrays.fill(costs, (short) -1);
        int[] queue = new int[costs.length];
        int head = 0, tail = 0;
        costs[z * SIZE + x] = 0;
        queue[tail++] = z * SIZE + x;
        while (head < tail) {
            int a = queue[head++];
            for (int k = 0; k < 4; k++) {
                int px = a % SIZE + DX[k], pz = a / SIZE + DZ[k];
                int b = pz * SIZE + px;
                if (px < 0 || pz < 0 || px >= SIZE || pz >= SIZE || !floor[b] || costs[b] >= 0) continue;
                costs[b] = (short) (costs[a] + 1);
                queue[tail++] = b;
            }
        }
        return costs;
    }

    boolean walk(int x, int z) { return floor[(z - top) * SIZE + x - left]; }

    public Hint hint(BlockPos pos, boolean back) {
        int x = pos.getX() - left, z = pos.getZ() - top;
        short[] costs = back ? boiler : ocean;
        int i = z * SIZE + x;
        if (x < 0 || z < 0 || x >= SIZE || z >= SIZE || costs[i] < 0) return null;
        int distance = costs[i];
        int dir = back ? 0 : 2, steps = 0;
        // 沿同一条直线先听到下一个转角，避免将十字路口中多个等距分支轮番报给玩家。
        for (int k = 0; k < 4; k++) {
            int n = 0;
            for (int j = 1; j <= Math.min(6, distance); j++) {
                int px = x + j * DX[k], pz = z + j * DZ[k];
                if (px < 0 || pz < 0 || px >= SIZE || pz >= SIZE || costs[pz * SIZE + px] != distance - j) break;
                n++;
            }
            if (n > steps) { dir = k; steps = n; }
        }
        if (distance <= 1) {
            return new Hint(new Vec3d(left + (back ? 52 : 84), back ? 33.4 : 31.4,
                    top + (back ? 34.2 : 87.8)), distance, back);
        }
        return new Hint(pos.toCenterPos().add(DX[dir] * steps, 1, DZ[dir] * steps), distance, back);
    }
}
