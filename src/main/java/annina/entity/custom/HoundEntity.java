package annina.entity.custom;

import annina.entity.ai.InteriorWildlife;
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
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 低姿态猎犬。听见奔跑时只调查声音出现的位置，真正获得目标和咬合都要经过视线校验。
 * 服务器维护攻击前摇、威吓和冷却；客户端只依据同步的步态和一次性动作播放动画。
 */
public final class HoundEntity extends HostileEntity implements GeoEntity {
    private static final TrackedData<Byte> GAIT = DataTracker.registerData(HoundEntity.class, TrackedDataHandlerRegistry.BYTE);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.hound.idle");
    private static final RawAnimation STALK = RawAnimation.begin().thenLoop("animation.hound.stalk");
    private static final RawAnimation TROT = RawAnimation.begin().thenLoop("animation.hound.trot");
    private static final RawAnimation SPRINT = RawAnimation.begin().thenLoop("animation.hound.sprint");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int stare;
    private int intimidated;
    private int courage;
    private int bite;
    private int attackDelay;
    private int warning;
    private int lostSight;
    private Vec3d lastKnown;

    public HoundEntity(EntityType<? extends HoundEntity> type, World world) {
        super(type, world);
        experiencePoints = 4;
    }

    public static DefaultAttributeContainer.Builder attributes() {
        return createHostileAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH, 24)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 5)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, .255)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 24);
    }

    @Override protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(GAIT, (byte) 0);
    }

    private void gait(int value) {
        if (dataTracker.get(GAIT) != value) dataTracker.set(GAIT, (byte) value);
    }

    private void stop() {
        getNavigation().stop();
        gait(0);
    }

    @Override
    protected void mobTick() {
        super.mobTick();
        if (!(getWorld() instanceof ServerWorld world)) return;
        if (courage > 0) courage--;
        if (attackDelay > 0) attackDelay--;
        if (InteriorWildlife.repel(this, world)) {
            forget();
            return;
        }
        if (getTarget() instanceof PlayerEntity prey) {
            if (!InteriorWildlife.validTarget(world, prey) || squaredDistanceTo(prey) > 28 * 28) {
                forget();
                return;
            }
            pursue(prey);
            return;
        }
        if (age % 5 != 0) return;
        // 近距离蹲行只能减少发声，不能在正面视野中隐身。隔墙噪声只触发调查，不允许穿墙攻击。
        PlayerEntity visible = null;
        double best = 19 * 19;
        for (PlayerEntity player : world.getPlayers()) {
            if (!InteriorWildlife.validTarget(world, player)) continue;
            double distance = squaredDistanceTo(player);
            if (distance < best && canSee(player)) {
                visible = player;
                best = distance;
            } else if (distance < 24 * 24 && player.isSprinting() && player.getVelocity().horizontalLengthSquared() > .001) {
                lastKnown = player.getPos();
                lostSight = 65;
            }
        }
        if (visible != null) {
            setTarget(visible);
            warning = 14;
            getLookControl().lookAt(visible, 70, 60);
            stop();
            triggerAnim("motion", "threat");
            playSound(ModSounds.HOUND_GROWL, .8f, .96f);
        } else if (lastKnown != null && lostSight > 0) {
            lostSight -= 5;
            gait(2);
            if (age % 15 == 0) getNavigation().startMovingTo(lastKnown.x, lastKnown.y, lastKnown.z, 1.04);
        } else if (getNavigation().isIdle()) {
            gait(0);
            if (random.nextInt(9) == 0) {
                var p = getBlockPos().add(random.nextBetween(-6, 6), 0, random.nextBetween(-6, 6));
                if (world.isChunkLoaded(p) && !InteriorWildlife.sanctum(world, p)
                        && getNavigation().startMovingTo(p.getX() + .5, p.getY(), p.getZ() + .5, .62)) gait(1);
            }
        }
    }

    private void forget() {
        setTarget(null);
        stop();
        stare = warning = lostSight = intimidated = bite = 0;
        lastKnown = null;
    }

    private void pursue(PlayerEntity prey) {
        boolean visible = canSee(prey);
        double distance = squaredDistanceTo(prey);
        if (!visible) {
            bite = stare = 0;
            if (--lostSight <= 0 || lastKnown == null) {
                forget();
            } else if (age % 12 == 0) {
                gait(2);
                getNavigation().startMovingTo(lastKnown.x, lastKnown.y, lastKnown.z, 1.06);
            }
            return;
        }
        lastKnown = prey.getPos();
        lostSight = 55;
        getLookControl().lookAt(prey, 75, 65);
        // 以服务端已接收的头部方向检查直视，不能让客户端直接上报“已吓退”。
        Vec3d eyes = getEyePos().subtract(prey.getEyePos()).normalize();
        if (distance <= 12 * 12 && courage == 0 && prey.getRotationVec(1).dotProduct(eyes) > .965) {
            if (++stare >= 5) {
                intimidated = 34;
                courage = 135;
                warning = bite = stare = 0;
                stop();
                triggerAnim("motion", "flinch");
                playSound(SoundEvents.ENTITY_WOLF_WHINE, .52f, .6f);
                addVelocity(eyes.x * .19, 0, eyes.z * .19);
            }
        } else stare = 0;
        if (intimidated > 0) {
            intimidated--;
            return;
        }
        if (warning > 0) {
            warning--;
            return;
        }

        // 只有咬合那一帧仍在距离内的当前目标才受伤。前摇期间退开、躲到拐角或进入圣所都有效。
        if (bite > 0) {
            if (--bite == 0 && distance < 2.15 * 2.15) {
                tryAttack(prey);
                playSound(SoundEvents.ENTITY_WOLF_HURT, .65f, .7f);
            }
        } else if (attackDelay == 0 && distance < 1.85 * 1.85) {
            bite = 7;
            attackDelay = 30;
            triggerAnim("motion", "bite");
        }
        if (distance < 1.1) {
            stop();
        } else {
            boolean sprint = distance < 11 * 11 || prey.isSprinting();
            gait(sprint ? 3 : 2);
            if (age % 6 == 0 || getNavigation().isIdle()) getNavigation().startMovingTo(prey, sprint ? 1.36 : 1.08);
        }
    }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_WOLF_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_WOLF_DEATH; }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "motion", 2, state -> state.setAndContinue(switch (dataTracker.get(GAIT)) {
            case 1 -> STALK;
            case 2 -> TROT;
            case 3 -> SPRINT;
            default -> IDLE;
        })).triggerableAnim("threat", RawAnimation.begin().thenPlay("animation.hound.threat"))
                .triggerableAnim("flinch", RawAnimation.begin().thenPlay("animation.hound.flinch"))
                .triggerableAnim("bite", RawAnimation.begin().thenPlay("animation.hound.bite")));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
