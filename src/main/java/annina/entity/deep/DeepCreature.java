package annina.entity.deep;

import annina.entity.ai.InteriorWildlife;
import annina.init.BackroomsLevels;
import annina.world.generation.chunk_generator.CaveMap;
import annina.world.generation.chunk_generator.Level7ChunkGenerator;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.function.Predicate;

/**
 * 深层生物只同步动作编号和变体，客户端不自行选择目标或结算伤害。
 * 每个实例有独立的行为状态，不把玩家引用写进存档、静态容器或渲染缓存。
 */
public final class DeepCreature extends PathAwareEntity implements GeoEntity {
    private static final TrackedData<Byte> ACTION = DataTracker.registerData(DeepCreature.class, TrackedDataHandlerRegistry.BYTE);
    private static final TrackedData<Boolean> ALT = DataTracker.registerData(DeepCreature.class, TrackedDataHandlerRegistry.BOOLEAN);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final DeepSpecies species;
    private final Behavior behavior;
    private Vec3d home;
    private boolean natural;
    private int abandoned;

    DeepCreature(EntityType<? extends DeepCreature> type, World world, DeepSpecies species) {
        super(type, world);
        this.species = species;
        behavior = switch (species) {
            case SHALLOW, DEEP -> new OceanHunt(this);
            case CRAWLER, SPIDER, RAT -> new CaveHunt(this);
            case WRANGLER, TAR -> new Ambush(this);
            case GUIDE -> new Guide(this);
        };
        if (species.marine() || species == DeepSpecies.GUIDE || species == DeepSpecies.WRANGLER
                || species == DeepSpecies.TAR) setNoGravity(true);
        experiencePoints = species == DeepSpecies.GUIDE ? 0 : 3;
    }

    @Override protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(ACTION, (byte) 0);
        builder.add(ALT, false);
    }

    public DeepSpecies species() { return species; }
    public boolean alternate() { return dataTracker.get(ALT); }
    public String action() { return species.label(dataTracker.get(ACTION)); }
    public boolean natural() { return natural; }

    /** 仅维度生态调度器产生的个体使用临时生命周期。命令召唤、命名的个体保留正常存档行为。 */
    public void placeInHabitat(boolean variant) {
        natural = true;
        home = getPos();
        variant(variant);
    }

    void variant(boolean alternate) { dataTracker.set(ALT, alternate); }
    void act(String label) { dataTracker.set(ACTION, (byte) species.index(label)); }
    Vec3d home() { return home == null ? getPos() : home; }

    @Override public boolean shouldSave() {
        return (!natural || hasCustomName()) && super.shouldSave();
    }

    @Override protected boolean isDisallowedInPeaceful() { return species != DeepSpecies.GUIDE; }
    @Override public boolean isPushedByFluids() { return species != null && !species.marine(); }
    @Override public boolean isPushable() { return species != DeepSpecies.TAR && species != DeepSpecies.WRANGLER; }

    @Override public boolean handleFallDamage(float distance, float multiplier, DamageSource source) {
        return species != DeepSpecies.RAT && !hasNoGravity() && super.handleFallDamage(distance, multiplier, source);
    }

    @Override public void writeCustomDataToNbt(NbtCompound tag) {
        super.writeCustomDataToNbt(tag);
        tag.putBoolean("DeepVariant", alternate());
    }

    @Override public void readCustomDataFromNbt(NbtCompound tag) {
        super.readCustomDataFromNbt(tag);
        if (species == DeepSpecies.SPIDER) variant(tag.getBoolean("DeepVariant"));
        if (species == DeepSpecies.RAT) setNoGravity(false);
    }

    @Override protected void mobTick() {
        super.mobTick();
        if (!(getWorld() instanceof ServerWorld world)) return;
        if (home == null) home = getPos();
        if (natural && age % 40 == 0 && !hasCustomName()) {
            boolean wrongWorld = world.getRegistryKey() != (species.marine()
                    ? BackroomsLevels.LEVEL7_WORLD_KEY : BackroomsLevels.LEVEL8_WORLD_KEY);
            if (wrongWorld || getY() < 0) { discard(); return; }
            if (world.getPlayers().stream().anyMatch(p -> !p.isSpectator() && p.isAlive() && squaredDistanceTo(p) < 70 * 70))
                abandoned = 0;
            else if (++abandoned >= 3) { discard(); return; }
        }
        behavior.tick(world);
    }

    @Override public boolean damage(DamageSource source, float amount) {
        boolean hit = super.damage(source, amount);
        if (hit && !getWorld().isClient && isAlive()) behavior.hit();
        return hit;
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "deep", 2,
                event -> event.setAndContinue(species.animation(dataTracker.get(ACTION)))));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    /** 行为共用的服务端感知和朝向处理。canSee 在发动前及命中帧各验证一次，杜绝隔墙伤害。 */
    abstract static class Behavior {
        final DeepCreature mob;
        int cooldown;
        Behavior(DeepCreature mob) { this.mob = mob; }
        abstract void tick(ServerWorld world);
        void hit() {}

        boolean valid(ServerWorld world, PlayerEntity player) {
            if (!InteriorWildlife.validTarget(world, player)) return false;
            if (world.getRegistryKey() == BackroomsLevels.LEVEL7_WORLD_KEY)
                return !Level7ChunkGenerator.shelter(player.getBlockPos());
            return world.getRegistryKey() != BackroomsLevels.LEVEL8_WORLD_KEY
                    || !CaveMap.protectedArea(world, player.getBlockPos());
        }

        PlayerEntity closest(ServerWorld world, double radius, Predicate<PlayerEntity> predicate) {
            double best = radius * radius;
            PlayerEntity chosen = null;
            for (var p : world.getPlayers()) {
                double d = mob.squaredDistanceTo(p);
                if (d < best && valid(world, p) && predicate.test(p)) {
                    best = d;
                    chosen = p;
                }
            }
            return chosen;
        }

        void face(Vec3d delta, float speed) {
            if (delta.horizontalLengthSquared() <= .0001) return;
            float target = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
            float angle = MathHelper.stepUnwrappedAngleTowards(mob.getYaw(), target, speed);
            mob.setYaw(angle);
            mob.setBodyYaw(angle);
            mob.setHeadYaw(angle);
        }

        void glide(Vec3d delta, double speed, double inertia) {
            Vec3d step = delta.normalize().multiply(speed);
            mob.setVelocity(mob.getVelocity().multiply(inertia).add(step.multiply(1 - inertia)));
            face(delta, 18);
        }
    }
}
