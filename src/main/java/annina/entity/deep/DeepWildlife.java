package annina.entity.deep;

import annina.entity.ai.InteriorWildlife;
import annina.entity.custom.DeathmothEntity;
import annina.entity.custom.SmilerEntity;
import annina.init.BackroomsLevels;
import annina.init.InteriorBlocks;
import annina.init.ModEntities;
import annina.world.generation.chunk_generator.CaveMap;
import annina.world.generation.chunk_generator.Level7ChunkGenerator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameRules;

import static annina.entity.deep.DeepSpecies.*;

/**
 * 层级生态只在服务端世界组件调度。自然生成检查所有同层玩家、当前已加载的生境和碰撞，
 * 不通过遍历未加载地形寻找刷怪点。每种海兽整个维度只留一只活动个体。
 */
public final class DeepWildlife {
    private DeepWildlife() {}

    public static void tick(ServerWorld world) {
        boolean sea = world.getRegistryKey() == BackroomsLevels.LEVEL7_WORLD_KEY;
        if (!sea && world.getRegistryKey() != BackroomsLevels.LEVEL8_WORLD_KEY) return;
        if (world.getTime() % 60 != 0 || world.getDifficulty() == Difficulty.PEACEFUL
                || !world.getGameRules().getBoolean(GameRules.DO_MOB_SPAWNING)) return;
        var players = world.getPlayers();
        if (players.isEmpty()) return;
        // 轮换起点避免在线管理员或旁观者占用全部生成机会。
        int base = Math.floorMod(world.getTime() / 60, players.size());
        for (int i = 0; i < players.size(); i++) {
            var p = players.get((base + i) % players.size());
            if (!InteriorWildlife.validTarget(world, p)) continue;
            if (sea) ocean(world, p);
            else caves(world, p);
            return;
        }
    }

    private static boolean occupied(ServerWorld world, Vec3d center, int distance) {
        for (var player : world.getPlayers()) {
            if (player.isAlive() && !player.isSpectator() && player.squaredDistanceTo(center) < distance * distance) return true;
        }
        return false;
    }

    private static boolean clear(ServerWorld w, Entity entity) {
        var b = entity.getBoundingBox().expand(.02);
        // 包围盒也可能跨区块，先检查两端，之后的碰撞查询才不会为了刷一只怪额外请求相邻区块。
        for (double x : new double[]{b.minX - 1, b.maxX + 1})
            for (double z : new double[]{b.minZ - 1, b.maxZ + 1})
                if (!w.isChunkLoaded(BlockPos.ofFloored(x, b.minY, z))) return false;
        return w.isSpaceEmpty(entity, entity.getBoundingBox());
    }

    private static boolean spawn(ServerWorld world, DeepSpecies kind, Vec3d point, int spacing, boolean alternate) {
        var pos = BlockPos.ofFloored(point);
        if (!world.isChunkLoaded(pos) || occupied(world, point, spacing)) return false;
        if (kind.marine()) {
            if (Level7ChunkGenerator.shelter(pos) || world.getFluidState(pos).isEmpty()) return false;
        } else if (kind != GUIDE && CaveMap.protectedArea(world, pos)) return false;
        var mob = kind.type().create(world);
        if (mob == null) return false;
        mob.refreshPositionAndAngles(point.x, point.y, point.z, world.random.nextFloat() * 360, 0);
        if (!clear(world, mob)) return false;
        mob.placeInHabitat(alternate);
        if (kind == RAT) mob.setNoGravity(true);
        return world.spawnEntity(mob);
    }

    private static void ocean(ServerWorld world, PlayerEntity player) {
        if (!player.isTouchingWater() || player.getY() > 161 || player.getY() < 26) return;
        boolean deep = player.getY() < 103;
        var kind = deep ? DEEP : SHALLOW;
        if (!world.getEntitiesByType(kind.type(), Entity::isAlive).isEmpty()) return;
        for (int i = 0; i < 16; i++) {
            int radius = world.random.nextBetween(deep ? 19 : 14, deep ? 27 : 21);
            double angle = world.random.nextDouble() * Math.PI * 2;
            double y = MathHelper.clamp(player.getY() - 3 + world.random.nextBetween(-5, 3), deep ? 29 : 101, deep ? 95 : 155);
            var point = new Vec3d(player.getX() + Math.cos(angle) * radius, y, player.getZ() + Math.sin(angle) * radius);
            if (spawn(world, kind, point, deep ? 16 : 11, false)) return;
        }
    }

    private static int count(ServerWorld w, DeepSpecies kind, Box area) {
        return w.getEntitiesByType(kind.type(), area, Entity::isAlive).size();
    }

    private static void caves(ServerWorld w, PlayerEntity p) {
        var area = p.getBoundingBox().expand(38, 22, 38);
        var habitat = CaveMap.habitat(p.getBlockPos());
        if (CaveMap.TAR.getSquaredDistance(p.getPos()) < 23 * 23 && count(w, TAR, area) == 0
                && w.isChunkLoaded(CaveMap.TAR) && w.getBlockState(CaveMap.TAR.down()).isOf(InteriorBlocks.surface("deep_ocean_tar")))
            spawn(w, TAR, CaveMap.TAR.toBottomCenterPos(), 5, false);

        switch (habitat) {
            case LANE -> {
                if (count(w, GUIDE, area) < 2)
                    spawn(w, GUIDE, new Vec3d(-60.5, 65.4, MathHelper.clamp(p.getZ() + 3, 43, 105)), 1, false);
            }
            case MOVILE -> moths(w, area);
            case ROTTNEST -> {
                if (count(w, RAT, area) < 4) ceilingRat(w, p);
            }
            case HANDYLAND -> {
                if (count(w, CRAWLER, area) < 2) land(w, p, CRAWLER, 12);
                if (w.random.nextInt(9) == 0 && w.getEntitiesByClass(SmilerEntity.class, area, Entity::isAlive).isEmpty())
                    smiler(w, p);
            }
            case WEB, HIVE -> {
                if (count(w, SPIDER, area) < 3) land(w, p, SPIDER, 8);
            }
            case BREAKDOWN -> {
                if (w.random.nextInt(8) == 0 && count(w, WRANGLER, area) == 0) land(w, p, WRANGLER, 9);
            }
            default -> {}
        }
    }

    private static void land(ServerWorld world, PlayerEntity player, DeepSpecies kind, int radius) {
        for (int i = 0; i < 16; i++) {
            double angle = world.random.nextDouble() * Math.PI * 2;
            var pos = BlockPos.ofFloored(player.getX() + radius * Math.cos(angle), 64,
                    player.getZ() + radius * Math.sin(angle));
            if (!world.isChunkLoaded(pos) || !world.getBlockState(pos.down()).isSolidBlock(world, pos.down())
                    || CaveMap.habitat(pos) != CaveMap.habitat(player.getBlockPos())) continue;
            if (kind == WRANGLER && CaveMap.onRoad(CaveMap.seed(world), pos.getX(), pos.getZ())) continue;
            if (spawn(world, kind, pos.toBottomCenterPos(), radius - 2, kind == CRAWLER
                    || kind == SPIDER && world.random.nextBoolean())) return;
        }
    }

    private static void ceilingRat(ServerWorld world, PlayerEntity player) {
        for (int i = 0; i < 9; i++) {
            var pos = new BlockPos(player.getBlockX() + world.random.nextBetween(-9, 9), 70,
                    player.getBlockZ() + world.random.nextBetween(-9, 9));
            if (!world.isChunkLoaded(pos) || CaveMap.habitat(pos) != CaveMap.Habitat.ROTTNEST) continue;
            for (; pos.getY() <= 82; pos = pos.up()) {
                if (world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()) continue;
                if (spawn(world, RAT, pos.toBottomCenterPos().add(0, -.33, 0), 4, false)) return;
                break;
            }
        }
    }

    private static void moths(ServerWorld world, Box area) {
        if (world.getEntitiesByClass(DeathmothEntity.class, area, Entity::isAlive).size() >= 4) return;
        // 茧的位置和调查站模板对应，高度不同于旅馆。复用雌雄死亡飞蛾的巢域及灰瓶安抚规则。
        for (var nest : new BlockPos[]{new BlockPos(62, 69, 139), new BlockPos(68, 69, 138)}) {
            if (!world.isChunkLoaded(nest) || !world.getBlockState(nest).isOf(InteriorBlocks.fixture("silk_cases"))) continue;
            boolean female = nest.getX() == 62;
            var moth = (female ? ModEntities.FEMALE_DEATHMOTH : ModEntities.MALE_DEATHMOTH).create(world);
            if (moth == null) return;
            Vec3d point = nest.down(2).toCenterPos();
            if (occupied(world, point, 4)) continue;
            moth.bindNest(nest);
            moth.refreshPositionAndAngles(point.x, point.y, point.z, 0, 0);
            if (clear(world, moth)) world.spawnEntity(moth);
        }
    }

    private static void smiler(ServerWorld world, PlayerEntity p) {
        BlockPos target = new BlockPos(p.getBlockX() + 8, 64, p.getBlockZ() - 7);
        if (!world.isChunkLoaded(target) || CaveMap.habitat(target) != CaveMap.Habitat.HANDYLAND
                || occupied(world, target.toBottomCenterPos(), 8)) return;
        var mob = ModEntities.SMILER_ENTITY.create(world);
        if (mob == null) return;
        mob.refreshPositionAndAngles(target.getX() + .5, 64, target.getZ() + .5, 0, 0);
        if (clear(world, mob)) world.spawnEntity(mob);
    }
}
