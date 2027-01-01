package annina.entity.custom;

import annina.entity.ai.InteriorWildlife;
import annina.init.ModItems;
import annina.init.ModSounds;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 普通死亡飞蛾，雌雄由实体类型确定。分开注册便于追踪、召唤和还原存档，不依赖客户端随机选择模型。
 * 巢的位置属于个体，警戒和安抚只在当前维度生效。飞行改变速度，不瞬移，也不穿越关上的门。
 */
public final class DeathmothEntity extends HostileEntity implements GeoEntity {
    private static final TrackedData<Boolean> RESTING = DataTracker.registerData(DeathmothEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final boolean female;
    private BlockPos nest;
    private Vec3d destination;
    private int refresh;
    private int calm;
    private int alert;
    private int strikeDelay;
    private int strike;
    private int rest;

    public DeathmothEntity(EntityType<? extends DeathmothEntity> type, World world, boolean female) {
        super(type, world);
        this.female = female;
        setNoGravity(true);
        experiencePoints = female ? 2 : 1;
    }

    public boolean female() { return female; }
    public boolean calm() { return calm > 0; }
    public void bindNest(BlockPos pos) { nest = pos.toImmutable(); }

    public static DefaultAttributeContainer.Builder attributes(boolean female) {
        return createHostileAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH, female ? 8 : 4)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 16)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, female ? 2 : 0);
    }

    @Override protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(RESTING, false);
    }

    @Override public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        if (nest != null) nbt.putLong("AnnaNest", nest.asLong());
        nbt.putInt("AnnaCalm", calm);
    }

    @Override public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        nest = nbt.contains("AnnaNest") ? BlockPos.fromLong(nbt.getLong("AnnaNest")) : null;
        calm = Math.clamp(nbt.getInt("AnnaCalm"), 0, 600);
        setNoGravity(true);
    }

    @Override public boolean handleFallDamage(float distance, float multiplier, DamageSource damageSource) { return false; }

    @Override
    protected ActionResult interactMob(PlayerEntity player, Hand hand) {
        var stack = player.getStackInHand(hand);
        if (!stack.isOf(ModItems.ALMOND_WATER)) return super.interactMob(player, hand);
        if (getWorld() instanceof ServerWorld world && !player.isSpectator() && !calm()) {
            // 灰瓶可短时安抚一只普通蛾。雄蛾平时更温顺，持续时间长于护巢雌蛾。
            calm = female ? 300 : 600;
            alert = strike = rest = refresh = 0;
            setTarget(null);
            stack.decrementUnlessCreative(1, player);
            world.spawnParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY(), getZ(), 5, .14, .1, .14, .01);
            world.playSound(null, getBlockPos(), SoundEvents.ITEM_BOTTLE_EMPTY, SoundCategory.NEUTRAL, .65f, 1.2f);
            player.sendMessage(Text.translatable("spb-revamped.moth.calm", calm / 20), true);
        }
        return ActionResult.success(getWorld().isClient);
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        boolean damaged = super.damage(source, amount);
        if (damaged && getWorld() instanceof ServerWorld world && isAlive()) {
            calm = rest = 0;
            triggerAnim("flight", "startle");
            if (source.getAttacker() instanceof PlayerEntity player && InteriorWildlife.validTarget(world, player)) {
                rally(world, player);
            }
        }
        return damaged;
    }

    private void rally(ServerWorld world, PlayerEntity player) {
        // 警报只在同一小群里转发一次。雄蛾侦察、靠拢，不读取或执行雌蛾的撕咬动作。
        for (var moth : world.getEntitiesByClass(DeathmothEntity.class, getBoundingBox().expand(8),
                m -> m.isAlive() && !m.calm() && m.canSee(player))) {
            moth.alert = 100;
            moth.rest = 0;
            moth.setTarget(player);
        }
    }

    @Override
    protected void mobTick() {
        super.mobTick();
        if (!(getWorld() instanceof ServerWorld world)) return;
        if (nest == null) bindNest(getBlockPos());
        if (calm > 0) calm--;
        if (strikeDelay > 0) strikeDelay--;
        if (alert > 0) alert--;
        if (InteriorWildlife.repel(this, world)) {
            setTarget(null);
            dataTracker.set(RESTING, false);
            strike = rest = 0;
            return;
        }
        double leash = female ? 13 : 21;
        boolean far = getPos().squaredDistanceTo(nest.toCenterPos()) > leash * leash;
        if (getTarget() instanceof PlayerEntity target
                && (far || calm() || !InteriorWildlife.validTarget(world, target) || !canSee(target)
                || squaredDistanceTo(target) > 15 * 15 || (!female && alert == 0))) {
            setTarget(null);
            strike = refresh = 0;
        }
        if (!far && !calm() && getTarget() == null && age % 10 == 0) {
            for (PlayerEntity player : world.getPlayers()) {
                if (!InteriorWildlife.validTarget(world, player)) continue;
                boolean nearNest = player.squaredDistanceTo(nest.toCenterPos()) < 7 * 7;
                double range = female ? (nearNest ? 11 : 5.5) : 6;
                if (squaredDistanceTo(player) < range * range && canSee(player)) {
                    if (female) setTarget(player);
                    else if (alert == 0) {
                        triggerAnim("flight", "scout");
                        rally(world, player);
                    }
                    rest = 0;
                    break;
                }
            }
        }
        if (getTarget() instanceof PlayerEntity player) {
            dataTracker.set(RESTING, false);
            Vec3d aim = player.getEyePos().add(0, -.18, 0);
            if (female) {
                if (strike > 0) {
                    if (--strike == 0 && squaredDistanceTo(aim) < 1.45 && canSee(player)) {
                        tryAttack(player);
                        // 雌蛾受惊和近身护巢时才召集同伴，成功咬合后回旋，避免一直贴在玩家头部。
                        rally(world, player);
                        setVelocity(getPos().subtract(aim).normalize().multiply(.32));
                    }
                } else if (strikeDelay == 0 && squaredDistanceTo(aim) < 1.65) {
                    strike = 4;
                    strikeDelay = 32;
                    triggerAnim("flight", "strike");
                }
            }
            double angle = (age + getId() * 41) * .09;
            if (!female || strikeDelay > 17 && strike == 0) {
                aim = aim.add(1.55 * Math.cos(angle), .4 * Math.sin(angle * 2), 1.55 * Math.sin(angle));
            }
            fly(aim, female ? .23 : .16);
        } else if (rest > 0 && !far) {
            rest--;
            dataTracker.set(RESTING, true);
            setVelocity(0, -.05, 0);
        } else {
            dataTracker.set(RESTING, false);
            if (--refresh <= 0 || horizontalCollision || verticalCollision) {
                refresh = random.nextBetween(25, 60);
                double radius = far ? 1 : female ? 3.7 : 6;
                destination = nest.toCenterPos().add(random.nextTriangular(0, radius),
                        random.nextTriangular(-.45, 1.1), random.nextTriangular(0, radius));
                if (!far && random.nextInt(5) == 0) rest = random.nextBetween(30, 75);
            }
            if (destination != null) fly(destination, far ? .15 : .092);
        }
        if (!dataTracker.get(RESTING) && age % 57 == 0) {
            playSound(ModSounds.MOTH_WINGS, .26f, female ? .94f : 1.22f);
        }
    }

    private void fly(Vec3d point, double speed) {
        Vec3d delta = point.subtract(getPos());
        var vel = getVelocity().lerp(delta.normalize().multiply(speed), .27);
        if (horizontalCollision) vel = vel.add(0, .055, 0);
        setVelocity(vel);
        float yaw = (float) Math.toDegrees(Math.atan2(-vel.x, vel.z));
        setYaw(MathHelper.stepUnwrappedAngleTowards(getYaw(), yaw, 22));
        setBodyYaw(getYaw());
        setHeadYaw(getYaw());
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        String prefix = female ? "animation.moth_f." : "animation.moth_m.";
        String action = female ? "strike" : "scout";
        RawAnimation rest = RawAnimation.begin().thenLoop(prefix + "rest");
        RawAnimation hover = RawAnimation.begin().thenLoop(prefix + "hover");
        controllers.add(new AnimationController<>(this, "flight", 2,
                state -> state.setAndContinue(dataTracker.get(RESTING) ? rest : hover))
                .triggerableAnim("startle", RawAnimation.begin().thenPlay(prefix + "startle"))
                .triggerableAnim(action, RawAnimation.begin().thenPlay(prefix + action)));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
