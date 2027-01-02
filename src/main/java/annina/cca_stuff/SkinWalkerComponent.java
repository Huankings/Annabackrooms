package annina.cca_stuff;

import annina.entity.EntityClientHooks;
import annina.entity.custom.SkinWalkerEntity;
import annina.entity.ik.components.IKAnimatable;
import annina.entity.ik.components.IKLegComponent;
import annina.entity.ik.parts.Segment;
import annina.entity.ik.parts.ik_chains.IKChain;
import annina.entity.ik.parts.ik_chains.TargetReachingIKChain;
import annina.entity.ik.parts.sever_limbs.ServerLimb;
import org.ladysnake.cca.api.v3.component.sync.AutoSyncedComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.util.Arm;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.UUID;

public class SkinWalkerComponent implements AutoSyncedComponent {
    private final SkinWalkerEntity entity;
    private PlayerEntity followTarget;
    private boolean isChasing;
    private UUID targetPlayerUUID;
    /** 玩家皮肤的七个外层开关。旧档没有快照时默认允许显示全部已取得的外层。 */
    private static final int ALL_PARTS = 0x7f;
    private String disguiseName = "";
    private int disguiseParts = ALL_PARTS;
    private boolean leftHanded;
    private boolean shouldLookAtTarget;
    private boolean active;
    private boolean trueForm;
    private boolean idle;
    private boolean shouldActNatural;
    private boolean currentlyActingNatural;
    private boolean isSneaking;
    private boolean beginReveal;
    private boolean beginRelease;
    private boolean isNoticing;
    private int suspicion;
    private BlockPos lastKnownTargetLocation;

    private final IKLegComponent<? extends IKChain, ? extends IKAnimatable<?>> IKComponent = new IKLegComponent<>(
            new IKLegComponent.LegSetting.Builder()
                    .maxDistance(1.5)
                    .stepInFront(1)
                    .movementSpeed(0.7)
                    .maxStandingStillDistance(0.1)
                    .standStillCounter(20).build(),
            List.of(new ServerLimb(1.5, 0, 2, (limb, legComponent, i, movementSpeed) -> EntityClientHooks.skinStep.accept(limb)),
                    new ServerLimb(-1.5, 0, 2, (limb, legComponent, i, movementSpeed) -> EntityClientHooks.skinStep.accept(limb)),
                    new ServerLimb(1.5, 0, -2, (limb, legComponent, i, movementSpeed) -> EntityClientHooks.skinStep.accept(limb)),
                    new ServerLimb(-1.5, 0, -2, (limb, legComponent, i, movementSpeed) -> EntityClientHooks.skinStep.accept(limb))),
            new TargetReachingIKChain(new Segment.Builder().length(0.65).build(), new Segment.Builder().length(0.9).build(), new Segment.Builder().length(1.1).build(), new Segment.Builder().length(0.9).build()),
            new TargetReachingIKChain(new Segment.Builder().length(0.65).build(), new Segment.Builder().length(0.9).build(), new Segment.Builder().length(1.1).build(), new Segment.Builder().length(0.9).build()),
            new TargetReachingIKChain(new Segment.Builder().length(0.65).build(), new Segment.Builder().length(0.9).build(), new Segment.Builder().length(1.1).build(), new Segment.Builder().length(0.9).build()),
            new TargetReachingIKChain(new Segment.Builder().length(0.65).build(), new Segment.Builder().length(0.9).build(), new Segment.Builder().length(1.1).build(), new Segment.Builder().length(0.9).build())
    );

    public SkinWalkerComponent(SkinWalkerEntity entity){
        this.entity = entity;
        this.isSneaking = false;
        this.active = false;
        this.trueForm = false;
        this.shouldActNatural = false;
        this.currentlyActingNatural = false;
        this.shouldLookAtTarget = true;
        this.beginReveal = false;
        this.beginRelease = false;
        this.isNoticing = false;
        this.followTarget = null;
        this.isChasing = false;
        this.suspicion = 0;
    }

    public boolean isChasing() {return isChasing;}
    public void setChasing(boolean chasing) {
        isChasing = chasing;
        this.sync();
    }

    public BlockPos getLastKnownTargetLocation() {return lastKnownTargetLocation;}
    public void setLastKnownTargetLocation(BlockPos lastKnownTargetLocation) {this.lastKnownTargetLocation = lastKnownTargetLocation;}

    public IKLegComponent getIKComponent() {
        return IKComponent;
    }

    public int getSuspicion() {return suspicion;}
    public void addSuspicion(int suspicion) {this.suspicion += suspicion;}
    public void addSuspicion() {this.suspicion += 1;}

    public boolean shouldLookAtTarget() {return shouldLookAtTarget;}
    public void setShouldLookAtTarget(boolean shouldLookAtTarget) {this.shouldLookAtTarget = shouldLookAtTarget;}

    public PlayerEntity getFollowTarget() {return this.followTarget;}
    public void setFollowTarget(PlayerEntity followTarget) {this.followTarget = followTarget;}

    public boolean shouldActNatural() {return this.shouldActNatural;}
    public void setShouldActNatural(boolean shouldActNatural) {this.shouldActNatural = shouldActNatural;}

    public boolean isCurrentlyActingNatural() {return currentlyActingNatural;}
    public void setCurrentlyActingNatural(boolean currentlyActingNatural) {this.currentlyActingNatural = currentlyActingNatural;}

    public boolean isInTrueForm() {return this.trueForm;}
    public void setTrueForm(boolean trueForm) {this.trueForm = trueForm; this.sync();}

    public boolean isActive() {return this.active;}
    public void setActive(boolean active) {this.active = active;}

    public boolean isIdle() {
        return idle;
    }
    public void setIdle(boolean idle) {
        this.idle = idle;
    }

    public boolean isSneaking() {return this.isSneaking;}
    public void setSneaking(boolean sneaking) {this.isSneaking = sneaking; sync();}

    public boolean isNoticing() {return isNoticing;}
    public void setNoticing(boolean noticing) {isNoticing = noticing;}

    public boolean shouldBeginReveal() {return beginReveal;}
    public void setBeginReveal(boolean beginReveal) {this.beginReveal = beginReveal; this.sync();}

    public boolean shouldBeginRelease() {return beginRelease;}
    public void setShouldBeginRelease(boolean beginRelease) {this.beginRelease = beginRelease; this.sync();}

    public UUID getTargetPlayerUUID() {return this.targetPlayerUUID;}
    /** 暴露动画从 beginReveal 就开始，不能等到 trueForm 才交还 GeckoLib。 */
    public boolean disguised() { return !trueForm && !beginReveal; }
    public String disguiseName() { return disguiseName; }
    public Arm disguiseArm() { return leftHanded ? Arm.LEFT : Arm.RIGHT; }
    public boolean shows(PlayerModelPart part) { return (disguiseParts & part.getBitFlag()) != 0; }

    public void snapshotAppearance(PlayerEntity target) {
        if (target == null || entity.getWorld().isClient) return;
        // 存最少的外观信息。目标进入旁观或离开追踪范围后仍可确定皮肤、披风开关和主手，
        // 不把实体引用、背包、账号属性或材质下载地址放进组件包。
        int parts = 0;
        for (PlayerModelPart part : PlayerModelPart.values()) {
            if (target.isPartVisible(part)) parts |= part.getBitFlag();
        }
        boolean left = target.getMainArm() == Arm.LEFT;
        String name = java.util.Objects.requireNonNullElse(target.getGameProfile().getName(), "");
        if (target.getUuid().equals(targetPlayerUUID) && disguiseName.equals(name)
                && disguiseParts == parts && leftHanded == left) return;
        targetPlayerUUID = target.getUuid();
        disguiseName = name;
        disguiseParts = parts;
        leftHanded = left;
        sync();
    }

    public void sync(){if (!entity.getWorld().isClient) InitializeComponents.SKIN_WALKER.sync(this.entity);}


    @Override
    public void readFromNbt(NbtCompound tag, net.minecraft.registry.RegistryWrapper.WrapperLookup registries) {
        this.isSneaking = tag.getBoolean("isSneaking");
        this.targetPlayerUUID = tag.containsUuid("targetPlayerUUID") ? tag.getUuid("targetPlayerUUID") : null;
        disguiseName = tag.getString("disguiseName");
        disguiseParts = tag.contains("disguiseParts") ? tag.getByte("disguiseParts") & ALL_PARTS : ALL_PARTS;
        leftHanded = tag.getBoolean("disguiseLeft");
        this.isChasing = tag.getBoolean("isChasing");
        this.trueForm = tag.getBoolean("trueForm");
        this.beginReveal = tag.getBoolean("beginReveal");
    }

    @Override
    public void writeToNbt(NbtCompound tag, net.minecraft.registry.RegistryWrapper.WrapperLookup registries) {
        tag.putBoolean("isSneaking", this.isSneaking);
        if (targetPlayerUUID != null) tag.putUuid("targetPlayerUUID", this.targetPlayerUUID);
        tag.putString("disguiseName", disguiseName);
        tag.putByte("disguiseParts", (byte) disguiseParts);
        tag.putBoolean("disguiseLeft", leftHanded);
        tag.putBoolean("isChasing", this.isChasing);
        tag.putBoolean("trueForm", this.trueForm);
        tag.putBoolean("beginReveal", this.beginReveal);
    }


}
