package annina.entity.ai;

import annina.cca_stuff.InitializeComponents;
import annina.entity.custom.DeathmothEntity;
import annina.entity.custom.HoundEntity;
import annina.init.BackroomsLevels;
import annina.init.InteriorBlocks;
import annina.init.ModEntities;
import annina.world.generation.chunk_generator.InteriorChunkGenerator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameRules;

/**
 * 服务端生态。只在有玩家的发电站、旅馆运行，按维度时钟轮流选择玩家，
 * 多人站在一起仍共享 32 格内的上限，不给每个玩家无条件生成一套怪物。
 */
public final class InteriorWildlife {
    private InteriorWildlife() {}

    public static boolean sanctum(ServerWorld world, BlockPos pos) {
        if (world.getRegistryKey() != BackroomsLevels.LEVEL3_WORLD_KEY) return false;
        var room = InteriorChunkGenerator.roomAt(world, pos);
        return room != null && room.name().equals("sanctum");
    }

    public static boolean validTarget(ServerWorld world, PlayerEntity player) {
        if (!player.isAlive() || player.isRemoved() || player.getWorld() != world || player.isCreative()
                || player.isSpectator() || sanctum(world, player.getBlockPos())) return false;
        var state = InitializeComponents.PLAYER.get(player);
        return state.isShouldRender() && state.currentTransition == null && !state.hasBeenCaptured();
    }

    /** 进入圣所的生物沿最近门洞撤退；已在圣所内的玩家一律不能成为目标。 */
    public static boolean repel(MobEntity mob, ServerWorld world) {
        var pos = mob.getBlockPos();
        if (!sanctum(world, pos)) return false;
        var room = InteriorChunkGenerator.roomAt(world, pos);
        Vec3d best = null;
        double distance = Double.POSITIVE_INFINITY;
        int x = pos.getX() & ~15, z = pos.getZ() & ~15;
        for (int side = 0; side < 4; side++) {
            if (room == null || !room.open(side)) continue;
            double px = x + (side == 1 ? 17 : side == 3 ? -1 : 8);
            double pz = z + (side == 2 ? 17 : side == 0 ? -1 : 8);
            var goal = new Vec3d(px, mob.getY(), pz);
            if (mob.squaredDistanceTo(goal) < distance) {
                best = goal;
                distance = mob.squaredDistanceTo(goal);
            }
        }
        if (best != null) {
            var retreat = best.subtract(mob.getPos()).normalize().multiply(.23);
            mob.setVelocity(retreat.x, mob.getVelocity().y, retreat.z);
            mob.velocityModified = true;
        }
        return true;
    }

    public static void tick(ServerWorld world) {
        boolean station = world.getRegistryKey() == BackroomsLevels.LEVEL3_WORLD_KEY;
        if (!station && world.getRegistryKey() != BackroomsLevels.LEVEL5_WORLD_KEY) return;
        if (world.getTime() % 80 != 0 || world.getDifficulty() == Difficulty.PEACEFUL
                || !world.getGameRules().getBoolean(GameRules.DO_MOB_SPAWNING)) return;
        var players = world.getPlayers();
        if (players.isEmpty()) return;
        var player = players.get(Math.floorMod(world.getTime() / 80, players.size()));
        if (!validTarget(world, player) || player.getY() < 19 || player.getY() > 27) return;

        var area = player.getBoundingBox().expand(32, 12, 32);
        if (station && world.getRandom().nextInt(3) != 0 && count(world, HoundEntity.class, area) < 2) {
            spawnHound(world, player);
        } else {
            int available = (station ? 4 : 8) - count(world, DeathmothEntity.class, area);
            if (available > 0) findNest(world, player, Math.min(available, station ? 2 : 3));
        }
    }

    private static <T extends Entity> int count(ServerWorld world, Class<T> type, Box area) {
        return world.getEntitiesByClass(type, area, Entity::isAlive).size();
    }

    private static boolean vacant(ServerWorld world, Vec3d p, double distance) {
        // 保护首个落点，也检查远处的队友，避免为 A 生成的实体正好出现在 B 的脸上。
        return p.squaredDistanceTo(7.5, 20, 2.5) > 12 * 12 && world.getPlayers().stream()
                .noneMatch(other -> !other.isSpectator() && other.squaredDistanceTo(p) < distance * distance);
    }

    private static void spawnHound(ServerWorld world, PlayerEntity player) {
        var random = world.random;
        for (int i = 0; i < 14; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = random.nextBetween(12, 23);
            var p = BlockPos.ofFloored(player.getX() + Math.cos(angle) * radius, 20, player.getZ() + Math.sin(angle) * radius);
            if (!world.isChunkLoaded(p) || sanctum(world, p) || !vacant(world, p.toBottomCenterPos(), 10)
                    || !world.getBlockState(p.down()).isSolidBlock(world, p.down()) || !world.getBlockState(p).isAir()) continue;
            var hound = ModEntities.HOUND.create(world);
            if (hound == null) return;
            hound.refreshPositionAndAngles(p.getX() + .5, 20, p.getZ() + .5, random.nextFloat() * 360, 0);
            if (world.isSpaceEmpty(hound, hound.getBoundingBox()) && world.spawnEntity(hound)) return;
        }
    }

    private static void findNest(ServerWorld world, PlayerEntity player, int budget) {
        // 只查玩家所在和相邻的九个已加载房间；先查规划表排除无巢房间，再寻找实际仍存在的巢。
        // 这样即使管理员删去巢，也不会继续从空气中刷出飞蛾。
        int offset = world.random.nextInt(9);
        for (int i = 0; i < 9; i++) {
            int slot = (i + offset) % 9;
            int x = (player.getBlockX() & ~15) + (slot % 3 - 1) * 16;
            int z = (player.getBlockZ() & ~15) + (slot / 3 - 1) * 16;
            var corner = new BlockPos(x, 21, z);
            if (!world.isChunkLoaded(corner)) continue;
            var room = InteriorChunkGenerator.roomAt(world, corner);
            if (room == null || !switch (room.name()) {
                case "generator", "sludge_plant", "gallery", "wing", "hive", "recess" -> true;
                default -> false;
            }) continue;
            for (var p : BlockPos.iterate(corner, corner.add(15, 1, 15))) {
                if (!world.getBlockState(p).isOf(InteriorBlocks.fixture("moth_nest"))
                        || p.getSquaredDistance(player.getPos()) > 22 * 22 || !vacant(world, p.toCenterPos(), 5)
                        || count(world, DeathmothEntity.class, new Box(p).expand(5)) >= 4) continue;
                if (swarm(world, p, budget)) return;
            }
        }
    }

    private static boolean swarm(ServerWorld world, BlockPos nest, int budget) {
        int spawned = 0;
        for (int i = 0; i < 10 && spawned < budget; i++) {
            var p = nest.add(world.random.nextBetween(-2, 2), world.random.nextBetween(-1, 0), world.random.nextBetween(-2, 2));
            if (!world.isChunkLoaded(p) || sanctum(world, p) || !world.getBlockState(p).isAir()
                    || !vacant(world, p.toCenterPos(), 4)) continue;
            var type = spawned == 1 ? ModEntities.MALE_DEATHMOTH : ModEntities.FEMALE_DEATHMOTH;
            var moth = type.create(world);
            if (moth == null) continue;
            moth.bindNest(nest);
            moth.refreshPositionAndAngles(p.getX() + .5, p.getY() + .45, p.getZ() + .5, world.random.nextFloat() * 360, 0);
            if (world.isSpaceEmpty(moth, moth.getBoundingBox()) && world.spawnEntity(moth)) spawned++;
        }
        return spawned > 0;
    }
}
