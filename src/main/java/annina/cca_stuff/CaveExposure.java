package annina.cca_stuff;

import annina.SPBRevamped;
import annina.init.ModDamageTypes;
import annina.init.ModItems;
import annina.init.ModSounds;
import annina.world.generation.chunk_generator.CaveMap;
import annina.world.generation.chunk_generator.CaveMap.Habitat;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.Locale;

import static annina.cca_stuff.DeepExploration.hint;
import static annina.cca_stuff.DeepExploration.sound;

/** 洞内暴露按个人计算。世界洪水只改变地形，不会让另一个人在不同洞室继承本人的窒息值。 */
final class CaveExposure {
    private Habitat previous;
    private int stale, heat, chill, shockDelay, rubbleTicks, foldDelay, relief;
    private BlockPos rubble;

    void clear() {
        previous = null;
        stale = heat = chill = shockDelay = rubbleTicks = foldDelay = relief = 0;
        rubble = null;
    }

    void drink() {
        relief = 600;
        heat = Math.max(0, heat - 340);
        stale = Math.max(0, stale - 80);
    }

    void tick(ServerPlayerEntity p, PlayerComponent state, int ticks, boolean warm) {
        var world = p.getServerWorld();
        var at = p.getBlockPos();
        var zone = CaveMap.habitat(at);
        long seed = CaveMap.seed(world);
        boolean road = CaveMap.onRoad(seed, at.getX(), at.getZ());
        if (zone != previous && ticks > 30) {
            previous = zone;
            hint(p, "area." + zone.name().toLowerCase(Locale.ROOT));
        }
        if (foldDelay > 0) foldDelay--;
        if (ticks % 170 == 0) sound(p, zone == Habitat.HANDYLAND ? ModSounds.RAIN_CAVE : ModSounds.DRIP_ECHO,
                p.getEyePos().add(1, 2, -2), .42f, .9f);
        if (zone == Habitat.ROTTNEST && ticks % 80 == 0 && at.getZ() >= 337) hint(p, "rungs",
                net.minecraft.text.Text.keybind("key.jump"), net.minecraft.text.Text.keybind("key.use"));

        // 下层矿脉的折叠段把人送回另一竖井的梯脚。只在侧洞触发，目的地有玩家改建时保留原位。
        if (foldDelay == 0 && at.getY() < 52 && at.getX() >= 47 && at.getX() <= 48
                && Math.abs(at.getZ() - 74) <= 3 && !p.isSneaking()) {
            Vec3d goal = new Vec3d(p.getRotationVec(1).x < 0 ? 27.5 : 64.5, 49, p.getRotationVec(1).x < 0 ? 72.5 : 70.5);
            if (world.isChunkLoaded(BlockPos.ofFloored(goal)) && world.isSpaceEmpty(p, p.getBoundingBox().offset(goal.subtract(p.getPos())))) {
                p.requestTeleport(goal.x, goal.y, goal.z);
                p.fallDistance = 0;
                foldDelay = 100;
                hint(p, "fold");
                return;
            }
        }
        if (p.isCreative() || !state.isShouldRender()) return;
        if (relief > 0) relief--;
        if (shockDelay > 0) shockDelay--;

        if (zone == Habitat.BREAKDOWN && !road && p.getY() >= 64 && !p.isSneaking()) {
            // 只施加短促偏转与缓降；不直接设置玩家飞行、无重力或修改长效属性。
            if (ticks % 80 == 0 && p.isOnGround()) {
                p.addVelocity(.03, .28, -.02);
                p.velocityModified = true;
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 32, 0, false, false));
            }
            if (rubbleTicks == 0 && ticks % 160 == 0) {
                rubble = at.toImmutable();
                rubbleTicks = 38;
                hint(p, "collapse");
                sound(p, ModSounds.COLLAPSE, at.up(3).toCenterPos(), .75f, .9f);
            }
        }
        if (rubbleTicks > 0 && --rubbleTicks % 5 == 0) {
            // 落石锁定预警时的位置，躲开有效。不生成会填死通道或砸坏容器的落沙实体。
            world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.ANDESITE.getDefaultState()),
                    rubble.getX() + .5, rubble.getY() + 1 + rubbleTicks / 12., rubble.getZ() + .5,
                    12, .45, .3, .45, .03);
            if (rubbleTicks == 0 && p.squaredDistanceTo(rubble.toCenterPos()) < 3.24) {
                p.damage(ModDamageTypes.of(world, ModDamageTypes.ROCKFALL), 4);
                SPBRevamped.sendCameraShakePacket(p, 5, .17);
            }
        }

        if (zone == Habitat.ROTTNEST && at.getY() > 70 && at.getY() < 75 && !p.isClimbing()
                && !p.isSneaking() && ticks % 8 == 0) {
            p.addVelocity(0, .12, 0);
            p.velocityModified = true;
            p.fallDistance = 0;
        }
        if (shockDelay == 0 && world.getBlockState(at).isOf(annina.init.InteriorBlocks.fixture("cave_spikes"))) {
            shockDelay = 34;
            p.damage(ModDamageTypes.of(world, ModDamageTypes.SHARP_ROCK), 2);
            hint(p, "spike");
        }
        if (ticks % 5 != 0) return;
        var mask = p.getEquippedStack(EquipmentSlot.HEAD);
        var suit = p.getEquippedStack(EquipmentSlot.CHEST);
        boolean protectedBreath = mask.isOf(ModItems.RESPIRATOR);
        boolean protectedBody = suit.isOf(ModItems.CAVING_SUIT);
        boolean fumes = zone == Habitat.MOVILE && p.getY() < 68;
        boolean stillAir = p.getY() < 53 && p.getY() >= 48;
        boolean frozen = zone == Habitat.TROUGH && p.isTouchingWater() || stillAir;
        if (fumes && ticks % 20 == 0) {
            world.spawnParticles(ParticleTypes.SPORE_BLOSSOM_AIR, p.getX(), p.getY() + 1.6, p.getZ(), 12, 2, .8, 2, .01);
            if (protectedBreath && ticks % 200 == 0) mask.damage(1, p, EquipmentSlot.HEAD);
        }
        stale = Math.clamp(stale + (protectedBreath ? -20 : fumes ? 10 : stillAir ? 3 : -15), 0, 480);
        if (stale == 80 || stale == 81) hint(p, "gas");
        if (stale >= 240 && ticks % 60 == 0) {
            p.damage(ModDamageTypes.of(world, ModDamageTypes.FOUL_AIR), 2);
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 44, 0));
        }
        heat = Math.clamp(heat + (fumes && relief <= 0 && !protectedBody ? 5 : -15), 0, 960);
        chill = Math.clamp(chill + (frozen && !warm && !protectedBody ? 5 : -15), 0, 960);
        if (heat == 470 || chill == 470) hint(p, heat == 470 ? "heat" : "freezing");
        if ((heat >= 640 || chill >= 640) && ticks % 100 == 0)
            p.damage(ModDamageTypes.of(world, heat >= 640 ? ModDamageTypes.CAVE_HEAT : ModDamageTypes.HYPOTHERMIA), 1);
        // 熵增用额外饥饿消耗和装备磨损表现，只作用于离开主路后的临时装备，绝不触碰入场备份。
        if (!road && zone != Habitat.OUTPOST && zone != Habitat.LAKE && ticks % 200 == 0) {
            if (relief <= 0) p.addExhaustion(1.25f);
            if (protectedBody && ticks % 600 == 0) suit.damage(1, p, EquipmentSlot.CHEST);
        }
    }
}
