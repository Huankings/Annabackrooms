package annina.cca_stuff;

import annina.SPBRevamped;
import annina.block.custom.FixtureBlock;
import annina.block.custom.InteriorLampBlock;
import annina.init.BackroomsLevels;
import annina.init.InteriorBlocks.Kind;
import annina.init.ModDamageTypes;
import annina.init.ModSounds;
import annina.world.generation.chunk_generator.InteriorChunkGenerator;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * 仅在服务端持有当前玩家的接触计时，不同步到 CCA，也不随背包备份持久化。
 * 玩家换层、登出、死亡重建或取消传送时丢弃这些数值，因此不会把上一个世界的窗或阀门带到下一层。
 */
public final class InteriorExposure {
    private int sludgeDelay;
    private int shockDelay;
    private int windowDelay;
    private int steamDelay;
    private int watchedTicks;
    private int heat;
    private BlockPos watchedWindow;

    public void reset() {
        sludgeDelay = shockDelay = windowDelay = steamDelay = watchedTicks = heat = 0;
        watchedWindow = null;
    }

    public void coolDown() {
        heat = Math.max(0, heat - 240);
    }

    private static boolean vulnerable(ServerPlayerEntity player) {
        return player.isAlive() && !player.isSpectator() && !player.isCreative();
    }

    public void contact(ServerPlayerEntity player, BlockPos pos, Kind kind) {
        var world = player.getServerWorld();
        if (world.getRegistryKey() != BackroomsLevels.LEVEL3_WORLD_KEY || !vulnerable(player)) return;
        if (kind == Kind.SLUDGE && sludgeDelay <= 0 && player.getY() < pos.getY() + .12) {
            sludgeDelay = 32;
            player.damage(ModDamageTypes.of(world, ModDamageTypes.SLUDGE), 2);
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 60, 0));
            player.sendMessage(Text.translatable("spb-revamped.hazard.sludge"), true);
        } else if (kind == Kind.CABLE && shockDelay <= 0 && InteriorLampBlock.powered(world)) {
            shockDelay = 25;
            player.damage(ModDamageTypes.of(world, ModDamageTypes.CABLE), 3);
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 24, 1));
            SPBRevamped.sendCameraShakePacket(player, 4, .24);
            world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + .5, pos.getY() + .12, pos.getZ() + .5,
                    14, .18, .12, .18, .09);
            world.playSound(null, pos, SoundEvents.BLOCK_REDSTONE_TORCH_BURNOUT, SoundCategory.BLOCKS, .65f, 1.45f);
        }
    }

    public void tick(ServerPlayerEntity player) {
        if (!vulnerable(player)) {
            reset();
            return;
        }
        if (sludgeDelay > 0) sludgeDelay--;
        if (shockDelay > 0) shockDelay--;
        if (windowDelay > 0) windowDelay--;
        if (steamDelay > 0) steamDelay--;
        // 按玩家 ID 错峰，每 5 tick 检查一次局部环境；不在每一台设备上放一个服务端轮询器。
        if ((player.age + player.getId()) % 5 != 0) return;
        var world = player.getServerWorld();
        if (world.getRegistryKey() == BackroomsLevels.LEVEL4_WORLD_KEY && windowDelay == 0) {
            checkWindow(player, world);
        } else if (world.getRegistryKey() == BackroomsLevels.LEVEL5_WORLD_KEY) {
            checkBoiler(player, world);
        }
    }

    private void checkWindow(ServerPlayerEntity player, ServerWorld world) {
        var pos = nearby(player, world, Kind.WINDOW, 2.55);
        if (pos == null) {
            watchedTicks = 0;
            watchedWindow = null;
            return;
        }
        if (!pos.equals(watchedWindow)) {
            watchedWindow = pos;
            watchedTicks = 0;
            player.playSoundToPlayer(SoundEvents.BLOCK_GLASS_HIT, SoundCategory.AMBIENT, .85f, .55f);
            player.sendMessage(Text.translatable("spb-revamped.hazard.window"), true);
        }
        watchedTicks += 5;
        // 先有敲击和暗影，退到范围外或绕柱遮挡都能打断。抓取只施加短暂冲量，不切换模式和镜头。
        Vec3d start = pos.toCenterPos().add(0, .85, 0);
        Vec3d ray = player.getPos().add(0, 1.2, 0).subtract(start);
        for (int j = 0; j < Math.min(10, watchedTicks / 3); j++) {
            Vec3d p = start.add(ray.multiply(j * .1));
            world.spawnParticles(ParticleTypes.SQUID_INK, p.x, p.y, p.z, 3, .045, .06, .045, .008);
        }
        if (watchedTicks >= 20) {
            Vec3d pull = ray.multiply(-1, 0, -1).normalize().multiply(.22);
            player.addVelocity(pull);
            player.velocityModified = true;
        }
        if (watchedTicks >= 35) {
            player.damage(ModDamageTypes.of(world, ModDamageTypes.WINDOW), 5);
            SPBRevamped.sendCameraShakePacket(player, 3, .28);
            windowDelay = 100;
            watchedTicks = 0;
            watchedWindow = null;
        }
    }

    private void checkBoiler(ServerPlayerEntity player, ServerWorld world) {
        var room = InteriorChunkGenerator.roomAt(world, player.getBlockPos());
        boolean hot = room != null && room.hot();
        int prev = heat;
        heat = Math.clamp(heat + (hot ? 5 : -20), 0, 500);
        if (!hot) return;
        if (prev < 220 && heat >= 220) player.sendMessage(Text.translatable("spb-revamped.hazard.heat"), true);
        if (heat >= 400 && ((player.age + player.getId()) % 40 == 0)) {
            player.damage(ModDamageTypes.of(world, ModDamageTypes.STEAM), 1);
            player.addExhaustion(.35f);
        }
        if (steamDelay > 0) return;
        BlockPos valve = nearby(player, world, Kind.STEAM, 2.65);
        if (valve == null) return;
        // 阀门由时间和坐标错开开合。先有白汽和嘶声，喷发中段才会烫伤。
        int cycle = Math.floorMod(world.getTime() + valve.asLong(), 100);
        if (cycle >= 45) return;
        var dir = world.getBlockState(valve).get(FixtureBlock.FACING);
        var jet = valve.offset(dir).toCenterPos().add(0, .75, 0);
        world.spawnParticles(ParticleTypes.CLOUD, jet.x, jet.y, jet.z, 8, .2, .24, .2, .05);
        if (cycle < 5) player.playSoundToPlayer(ModSounds.STEAM_VENT, SoundCategory.BLOCKS, .7f, 1);
        if (cycle >= 20 && player.getEyePos().squaredDistanceTo(jet) < 3.25) {
            steamDelay = 50;
            player.damage(ModDamageTypes.of(world, ModDamageTypes.STEAM), 3);
            player.sendMessage(Text.translatable("spb-revamped.hazard.steam"), true);
        }
    }

    private static BlockPos nearby(ServerPlayerEntity player, ServerWorld world, Kind kind, double range) {
        BlockPos center = player.getBlockPos();
        BlockPos best = null;
        double distance = range * range;
        for (BlockPos pos : BlockPos.iterate(center.add(-3, -1, -3), center.add(3, 1, 3))) {
            if (!world.isChunkLoaded(pos)) continue;
            var state = world.getBlockState(pos);
            if (!(state.getBlock() instanceof FixtureBlock block) || block.kind() != kind || block.part(state) != 0) continue;
            var point = pos.toCenterPos().add(0, .7, 0);
            double d = player.getEyePos().squaredDistanceTo(point);
            if (d >= distance || player.getPos().subtract(point).dotProduct(Vec3d.of(state.get(FixtureBlock.FACING).getVector())) <= 0) continue;
            // 只有在同一可见空间才能受影响，薄隔墙、关闭的门或另一侧的办公室不会穿墙抓人。
            var trace = world.raycast(new RaycastContext(player.getEyePos(), point,
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
            if (trace.getType() != HitResult.Type.MISS) {
                var hit = trace.getBlockPos();
                var piece = world.getBlockState(hit);
                if (!piece.isOf(block) || !block.root(hit, piece).equals(pos)) continue;
            }
            distance = d;
            best = pos.toImmutable();
        }
        return best;
    }
}
