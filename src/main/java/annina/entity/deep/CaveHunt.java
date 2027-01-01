package annina.entity.deep;

import annina.cca_stuff.InitializeComponents;
import annina.init.ModSounds;
import annina.world.generation.chunk_generator.CaveMap;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

/** 共享陆地寻路和命中校验。伪装爬行者只记噪声，岩穴蛛守巢，尸鼠会在洞顶倒行。 */
final class CaveHunt extends DeepCreature.Behavior {
    private int warning, strike, retreat, memory, distraction, ceilingTime;
    private final java.util.Set<Integer> heardItems = new java.util.HashSet<>();
    private Vec3d lastSound;
    private final boolean blind, rat;

    CaveHunt(DeepCreature creature) {
        super(creature);
        blind = creature.species() == DeepSpecies.CRAWLER;
        rat = creature.species() == DeepSpecies.RAT;
    }

    private void stop() {
        mob.getNavigation().stop();
        mob.setTarget(null);
        memory = strike = warning = 0;
        lastSound = null;
    }

    @Override void hit() {
        if (!blind) return;
        stop();
        mob.variant(false);
        mob.act("retreat");
        retreat = 21;
        cooldown = 38;
        var away = mob.getAttacker() == null ? Vec3d.fromPolar(0, mob.getYaw()).negate()
                : mob.getPos().subtract(mob.getAttacker().getPos()).normalize();
        mob.addVelocity(away.x * .25, .07, away.z * .25);
    }

    /** 真正的落地物只引开一次，绝不删除玩家的物品。隔墙可听到，但只获得声音所在点，不跟踪投掷者。 */
    private void thrownItem(ServerWorld world) {
        if (mob.age % 4 != 0 || distraction > 35) return;
        if (mob.age % 60 == 0) heardItems.removeIf(id -> !(world.getEntityById(id) instanceof ItemEntity i) || i.getItemAge() > 45);
        for (var item : world.getEntitiesByClass(ItemEntity.class, mob.getBoundingBox().expand(14, 5, 14),
                it -> it.isAlive() && !heardItems.contains(it.getId()) && it.isOnGround() && it.getItemAge() <= 45)) {
            stop();
            heardItems.add(item.getId());
            lastSound = item.getPos();
            distraction = 63;
            mob.variant(false);
            mob.act("listen");
            mob.playSound(ModSounds.LIMB_RATTLE, .48f, 1.05f);
            break;
        }
    }

    private void walk(Vec3d pos, double pace) {
        var delta = pos.subtract(mob.getPos());
        face(delta, 28);
        if (delta.horizontalLengthSquared() < .5) {
            mob.getNavigation().stop();
            return;
        }
        if (mob.age % 8 == 0 || mob.age % 4 == 0 && mob.getNavigation().isIdle())
            mob.getNavigation().startMovingTo(pos.x, pos.y, pos.z, pace);
    }

    private boolean hears(PlayerEntity p) {
        var state = InitializeComponents.PLAYER.get(p);
        if (p.isSneaking() && !p.isSprinting()) return false;
        double r = p.isSprinting() ? 23 : p.isTouchingWater() ? 17 : 11;
        return mob.squaredDistanceTo(p) < r * r && (state.exploration.moving() || p.handSwinging);
    }

    /** 尸鼠只能贴着真实顶板移动。失去支撑、遇到近处玩家或倒行超时后恢复重力。 */
    private boolean ceiling(ServerWorld world) {
        if (!rat || !mob.hasNoGravity()) return false;
        var roof = mob.getBlockPos().up();
        boolean supported = !world.getBlockState(roof).getCollisionShape(world, roof).isEmpty();
        if (!supported || ++ceilingTime > 340 || closest(world, 8, mob::canSee) != null) {
            mob.setNoGravity(false);
            mob.setVelocity(0, -.08, 0);
            mob.act("alert");
            return false;
        }
        double a = (mob.age + mob.getId()) * .04;
        var step = new Vec3d(Math.cos(a), 0, Math.sin(a));
        mob.act("invert");
        glide(step, .07, .55);
        return true;
    }

    @Override void tick(ServerWorld world) {
        if (cooldown > 0) cooldown--;
        if (retreat > 0) { retreat--; return; }
        if (ceiling(world)) return;
        if (blind) {
            thrownItem(world);
            if (distraction > 0) {
                if (--distraction < 46) {
                    mob.act("creep");
                    walk(lastSound, .91);
                }
                if (distraction == 0) stop();
                return;
            }
        }
        if (!blind && !rat && (mob.isSubmergedInWater() || mob.home().squaredDistanceTo(mob.getPos()) > 18 * 18)) {
            stop();
            mob.act("back");
            walk(mob.home(), 1.14);
            if (mob.isTouchingWater()) mob.addVelocity(0, .045, 0);
            return;
        }

        PlayerEntity prey = mob.getTarget() instanceof PlayerEntity current ? current : null;
        if (prey != null && (!valid(world, prey) || mob.squaredDistanceTo(prey) > 25 * 25
                || !blind && !rat && (prey.isSubmergedInWater() || prey.squaredDistanceTo(mob.home()) > 16 * 16))) {
            stop();
            prey = null;
        }
        if (prey == null && mob.age % 4 == 0) {
            prey = closest(world, blind ? 23 : rat ? 7 : 13, p -> blind ? hears(p)
                    : mob.canSee(p) && (rat || p.squaredDistanceTo(mob.home()) < 15 * 15 && !p.isSubmergedInWater()));
            if (prey != null) {
                mob.setTarget(prey);
                lastSound = prey.getPos();
                memory = blind ? 64 : 48;
                warning = rat ? 10 : 23;
                if (blind) mob.variant(false);
                mob.act(blind ? "listen" : rat ? "alert" : "warn");
                mob.playSound(blind ? ModSounds.LIMB_RATTLE : rat ? SoundEvents.ENTITY_BAT_AMBIENT
                        : SoundEvents.ENTITY_SPIDER_AMBIENT, .66f, rat ? 1.51f : .93f);
            }
        }
        if (prey == null) {
            idle(world);
            return;
        }
        boolean sensed = blind ? hears(prey) : mob.canSee(prey);
        if (sensed) {
            memory = blind ? 64 : 48;
            lastSound = prey.getPos();
        } else if (--memory <= 0 || lastSound == null) {
            stop();
            return;
        }
        face(lastSound.subtract(mob.getPos()), 29);
        if (warning > 0) {
            warning--;
            mob.getNavigation().stop();
            return;
        }

        // 盲眼个体只对最后一声响的位置扑击。静音离开原位后，即使实体仍在调查玩家也不会受伤。
        double reach = blind ? 2.02 : rat ? 1.04 : 1.52;
        if (strike > 0) {
            if (--strike == 9 && prey.squaredDistanceTo(lastSound) < 1.65 && mob.squaredDistanceTo(prey) < reach * reach
                    && mob.canSee(prey) && mob.tryAttack(prey) && !blind && !rat)
                prey.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 75, 0));
            return;
        }
        double distance = mob.squaredDistanceTo(lastSound);
        if (cooldown <= 0 && distance <= reach * reach && mob.canSee(prey) && prey.squaredDistanceTo(lastSound) < 2) {
            mob.getNavigation().stop();
            strike = blind ? 22 : 18;
            cooldown = rat ? 47 : 43;
            mob.act(blind ? "lunge" : rat ? "nip" : "bite");
            if (blind) mob.addVelocity(lastSound.subtract(mob.getPos()).normalize().multiply(.14));
        } else {
            boolean fast = distance > 2 && distance < 100;
            mob.act(blind ? fast ? "scramble" : "creep" : rat ? fast ? "skitter" : "walk" : fast ? "run" : "walk");
            walk(lastSound, fast ? 1.31 : .87);
        }
    }

    private void idle(ServerWorld world) {
        if (blind) {
            // 贴岩静候，听到有效噪声才脱去页岩色。附近没有墙的手动召唤个体也可以伏地。
            if (mob.getNavigation().isIdle()) {
                boolean wall = mob.horizontalCollision;
                for (var face : net.minecraft.util.math.Direction.Type.HORIZONTAL) {
                    if (world.getBlockState(mob.getBlockPos().offset(face)).isSolidBlock(world, mob.getBlockPos().offset(face))) {
                        wall = true;
                        break;
                    }
                }
                boolean flattened = wall || mob.age > 40;
                mob.variant(flattened);
                mob.act(flattened ? "flatten" : "rest");
            }
            return;
        }
        if (mob.age % 100 == 0) {
            var p = mob.home().add(mob.getRandom().nextBetween(-5, 5), 0, mob.getRandom().nextBetween(-5, 5));
            var at = net.minecraft.util.math.BlockPos.ofFloored(p);
            if (world.isChunkLoaded(at) && !CaveMap.protectedArea(world, at)) walk(p, .65);
        }
        mob.act(mob.getNavigation().isIdle() ? rat ? "nose" : "idle" : "walk");
    }
}
