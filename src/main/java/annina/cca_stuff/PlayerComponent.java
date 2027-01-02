package annina.cca_stuff;

import annina.SPBRevamped;
import annina.entity.EntityClientHooks;
import annina.entity.custom.SmilerEntity;
import annina.init.*;
import annina.mood.MoodConstants;
import annina.mood.PlayerLifeState;
import annina.mixininterfaces.ServerPlayNetworkSprint;
import annina.sounds.voicechat.BackroomsVoicechatPlugin;
import annina.world.levels.BackroomsLevel;
import annina.world.levels.BranchRoutes;
import annina.world.levels.custom.InteriorLevel;
import org.ladysnake.cca.api.v3.component.ComponentProvider;
import org.ladysnake.cca.api.v3.component.sync.AutoSyncedComponent;
import org.ladysnake.cca.api.v3.component.tick.ClientTickingComponent;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.network.packet.s2c.play.StopSoundS2CPacket;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;

import java.util.List;
import java.util.Optional;
import java.util.Random;

import static annina.SPBRevamped.SLOW_SPEED_MODIFIER;

@SuppressWarnings("DataFlowIssue")
public class PlayerComponent implements AutoSyncedComponent, ClientTickingComponent, ServerTickingComponent {
    public final PlayerEntity player;
    // 使用原版的槽位编号，完整保留主栏、装备、副手及 1.21 数据组件。空背包和没有备份是两种状态。
    private NbtList savedInventory;
    private int savedSelectedSlot;
    // 管理员为单个玩家设置的视角和列表豁免。随玩家存档及死亡重生保留，独立于临时存活授权。
    private boolean viewExempt;
    private int serverGlitchTicks;
    private final Random random = new Random();

    public final InteriorExposure exposure = new InteriorExposure();
    public final DeepExploration exploration = new DeepExploration();
    private boolean poolDive;
    private int smilerSpawnDelay = 80;

    private int stamina;
    private boolean tired;

    private int scrollingInInventoryTime;

    private boolean flashLightOn;
    private boolean shouldRender;
    private boolean isDoingCutscene;
    private boolean playingGlitchSound;
    private boolean shouldNoClip;
    private int teleportingTimer;
    private boolean isTeleporting;

    public int suffocationTimer;
    private boolean shouldDoStatic;

    private boolean isBeingCaptured;
    public boolean hasBeenCaptured;
    private boolean isBeingReleased;
    private Entity targetEntity;
    private int skinWalkerLookDelay;
    private boolean shouldBeMuted;
    private boolean isSpeaking;
    private boolean visibleToEntity;
    private int visibilityTimer;
    private int visibilityTimerCooldown;
    private boolean talkingTooLoud;
    private int talkingTooLoudTimer;
    private GameMode prevGameMode;


    private boolean canSeeActiveSkinWalker;
    private boolean prevFlashLightOn;

    public float glitchTimer;
    private boolean shouldGlitch;
    public int glitchTick;
    private boolean shouldInflictGlitchDamage;

    public BackroomsLevel.LevelTransition currentTransition = null;

    public PlayerComponent(PlayerEntity player){
        this.stamina = 300;
        this.tired = false;
        this.scrollingInInventoryTime = 0;
        this.player = player;
        this.flashLightOn = false;
        this.shouldRender = true;
        this.shouldNoClip = false;
        this.shouldDoStatic = false;

        this.isDoingCutscene = false;

        this.isBeingCaptured = false;
        this.hasBeenCaptured = false;
        this.isBeingReleased = false;
        this.skinWalkerLookDelay = 60;
        this.shouldBeMuted = false;
        this.isSpeaking = false;
        this.visibleToEntity = false;
        this.visibilityTimer = 15;
        this.visibilityTimerCooldown = 0;

        this.talkingTooLoud = false;
        this.talkingTooLoudTimer = 20;

        this.suffocationTimer = 0;

        this.canSeeActiveSkinWalker = false;

        this.glitchTimer = 0.0f;
        this.shouldGlitch = false;
        this.glitchTick = 0;

        this.teleportingTimer = -1;
    }

    public void savePlayerInventory() {
        if (player.getWorld().isClient || savedInventory != null) return;
        savedInventory = player.getInventory().writeNbt(new NbtList());
        savedSelectedSlot = player.getInventory().selectedSlot;
    }

    public boolean isViewExempt() {
        return viewExempt;
    }

    /** 仅由服务端的管理命令写入，立即同步给本人，不能通过客户端的通用布尔包自行开启。 */
    public void setViewExempt(boolean exempt) {
        if (!(player instanceof ServerPlayerEntity server) || viewExempt == exempt) return;
        viewExempt = exempt;
        InitializeComponents.PLAYER.syncWith(server, (ComponentProvider) server);
    }

    public boolean loadPlayerSavedInventory() {
        if (player.getWorld().isClient || savedInventory == null) return false;
        player.getInventory().readNbt(savedInventory);
        player.getInventory().selectedSlot = savedSelectedSlot;
        player.getInventory().markDirty();
        if (player instanceof ServerPlayerEntity serverPlayer) {
            serverPlayer.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.UpdateSelectedSlotS2CPacket(savedSelectedSlot));
            serverPlayer.currentScreenHandler.sendContentUpdates();
        }
        savedInventory = null;
        exploration.newExpedition();
        return true;
    }

    /** 自然出口与主动按门复用相同的快照分发。调试命令保留只移动执行人的路径。 */
    public void beginTransitions(List<BackroomsLevel.LevelTransition> group) {
        if (player.getWorld().isClient) return;
        for (var transition : group) {
            PlayerComponent member = transition.teleport().playerComponent();
            if (member.player.isAlive() && member.player.getWorld() == player.getWorld() && member.currentTransition == null) {
                member.currentTransition = transition;
                member.teleportingTimer = transition.duration();
                member.poolDive = transition.teleport().to() == BackroomsLevels.POOLROOMS_BACKROOMS_LEVEL;
                member.sync();
            }
        }
    }

    public void cancelTransition() {
        exposure.reset();
        exploration.reset();
        poolDive = false;
        if (currentTransition != null) currentTransition.cancel().cancel(currentTransition.teleport(), teleportingTimer);
        currentTransition = null;
        isTeleporting = false;
        shouldNoClip = false;
        teleportingTimer = -1;
        targetEntity = null;
        canSeeActiveSkinWalker = false;
    }

    public int getTeleportingTimer() {
        return teleportingTimer;
    }

    public void setTeleportingTimer(int teleportingTimer) {
        this.teleportingTimer = teleportingTimer;
    }

    public boolean isTeleporting() {
        return isTeleporting;
    }
    public void setTeleporting(boolean teleporting) {
        isTeleporting = teleporting;
    }

    public int getStamina() {
        return stamina;
    }
    public void setStamina(int stamina) {
        this.stamina = stamina;
    }

    public boolean isTired() {
        return tired;
    }
    public void setTired(boolean tired) {
        this.tired = tired;
    }

    public int getScrollingInInventoryTime() {
        return scrollingInInventoryTime;
    }
    public void setScrollingInInventoryTime(int scrollingInInventoryTime) {
        this.scrollingInInventoryTime = scrollingInInventoryTime;
    }

    public boolean isShouldRender() {
        return shouldRender;
    }
    public void setShouldRender(boolean shouldRender) {
        this.shouldRender = shouldRender;
    }

    public void setFlashLightOn(boolean set){
        this.flashLightOn = set;
    }
    public boolean isFlashLightOn() {
        return flashLightOn;
    }

    public boolean isDoingCutscene() {
        return isDoingCutscene;
    }
    public void setDoingCutscene(boolean doingCutscene) {
        isDoingCutscene = doingCutscene;
    }

    public boolean isTeleportingToPoolrooms() {
        // 第 2 层现在也有非坠落出口，仅同步目标是否为池室，不向客户端发送整个传送任务。
        return poolDive && teleportingTimer > 0;
    }

    public boolean shouldNoClip() {
        return shouldNoClip;
    }
    public void setShouldNoClip(boolean shouldNoClip) {
        this.shouldNoClip = shouldNoClip;
    }

    public boolean isShouldDoStatic() {
        return shouldDoStatic;
    }
    public void setShouldDoStatic(boolean shouldDoStatic) {
        this.shouldDoStatic = shouldDoStatic;
    }

    public boolean isBeingCaptured() {return isBeingCaptured;}
    public void setBeingCaptured(boolean beingCaptured) {isBeingCaptured = beingCaptured;}

    public boolean hasBeenCaptured() {return hasBeenCaptured;}
    public void setHasBeenCaptured(boolean hasBeenCaptured) {this.hasBeenCaptured = hasBeenCaptured;}

    public boolean isBeingReleased() {
        return isBeingReleased;
    }
    public void setBeingReleased(boolean beingReleased) {
        isBeingReleased = beingReleased;
    }

    public Entity getTargetEntity() {return targetEntity;}
    public void setTargetEntity(Entity targetEntity) {
        this.targetEntity = targetEntity;
    }

    public int getSkinWalkerLookDelay() {
        return skinWalkerLookDelay;
    }
    public void setSkinWalkerLookDelay(int skinWalkerLookDelay) {
        this.skinWalkerLookDelay = skinWalkerLookDelay;
    }
    public void subtractSkinWalkerLookDelay() {
        this.skinWalkerLookDelay -= 1;
    }

    public boolean shouldBeMuted() {return shouldBeMuted;}
    public void setShouldBeMuted(boolean muted) {
        this.shouldBeMuted = muted;
        if (!player.getWorld().isClient) BackroomsVoicechatPlugin.setMuted(player.getUuid(), muted);
    }

    public boolean isSpeaking() {
        return isSpeaking;
    }
    public void setSpeaking(boolean speaking) {
        isSpeaking = speaking;
    }

    public boolean isVisibleToEntity() {return visibleToEntity;}
    public void setVisibleToEntity(boolean visibleToEntity) {this.visibleToEntity = visibleToEntity;}

    public boolean isTalkingTooLoud() {
        return talkingTooLoud;
    }
    public void setTalkingTooLoud(boolean talkingTooLoud) {
        this.talkingTooLoud = talkingTooLoud;
    }

    public void resetTalkingTooLoudTimer(){
        this.talkingTooLoudTimer = 20;
    }

    public GameMode getPrevGameMode() {
        return prevGameMode;
    }
    public void setPrevGameMode(GameMode prevGameMode) {
        this.prevGameMode = prevGameMode;
    }

    public boolean canSeeActiveSkinWalkerTarget() {return canSeeActiveSkinWalker;}
    public void setCanSeeActiveSkinWalkerTarget(boolean canSeeActiveSkinWalker) {this.canSeeActiveSkinWalker = canSeeActiveSkinWalker;}

    public float getGlitchTimer() {
        return glitchTimer;
    }

    public boolean shouldGlitch() {
        return shouldGlitch;
    }
    public void setShouldGlitch(boolean shouldGlitch) {
        this.shouldGlitch = shouldGlitch;
    }

    @Override
    public void applySyncPacket(RegistryByteBuf buf) {
        var tag = buf.readNbt();
        if (tag != null) readState(tag);
    }

    private void readState(NbtCompound tag) {
        // 旧存档、未授权玩家以及撤销豁免后收到的包都没有该键，必须清掉旧值。
        viewExempt = tag.getBoolean("viewExempt");
        this.stamina = tag.contains("stamina") ? tag.getInt("stamina") : 300;
        this.tired = tag.getBoolean("tired");
        this.flashLightOn = tag.getBoolean("flashLightOn");
        this.shouldRender = tag.getBoolean("shouldRender");
        this.isDoingCutscene = tag.getBoolean("isDoingCutscene");
        this.playingGlitchSound = tag.getBoolean("playingGlitchSound");
        this.shouldNoClip = tag.getBoolean("shouldNoClip");
        this.shouldDoStatic = tag.getBoolean("shouldDoStatic");
        this.isBeingCaptured = tag.getBoolean("isBeingCaptured");
        this.hasBeenCaptured = tag.getBoolean("hasBeenCaptured");
        this.isBeingReleased = tag.getBoolean("isBeingReleased");
        this.shouldBeMuted = tag.getBoolean("shouldBeMuted");
        teleportingTimer = tag.getInt("teleportingTimer");
        poolDive = tag.getBoolean("poolDive");
        exploration.readDisplay(tag);
    }

    @Override
    public void readFromNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        readState(tag);
        // 过场和复活黑屏只有运行中的计时器能结束，重连后不延续这些临时状态。
        shouldRender = true;
        isDoingCutscene = false;
        playingGlitchSound = false;
        shouldDoStatic = false;
        savedInventory = tag.contains("savedInventory", NbtElement.LIST_TYPE)
                ? tag.getList("savedInventory", NbtElement.COMPOUND_TYPE).copy() : null;
        exploration.readPersistent(tag);
        savedSelectedSlot = Math.clamp(tag.getInt("savedSelectedSlot"), 0, 8);
        prevGameMode = tag.contains("prevGameMode") ? GameMode.byId(tag.getInt("prevGameMode")) : null;
        cancelTransition();
    }

    @Override
    public void writeToNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        writeState(tag);
        if (viewExempt) tag.putBoolean("viewExempt", true);
        exploration.writePersistent(tag);
        if (savedInventory != null) {
            tag.put("savedInventory", savedInventory.copy());
            tag.putInt("savedSelectedSlot", savedSelectedSlot);
        }
        if (prevGameMode != null) tag.putInt("prevGameMode", prevGameMode.getId());
    }

    @Override
    public void writeSyncPacket(RegistryByteBuf buf, ServerPlayerEntity recipient) {
        // 不将入场备份投递给其他玩家，也不在每次体力同步时序列化背包。
        NbtCompound tag = new NbtCompound();
        writeState(tag);
        // 其他玩家追踪本实体时也会收到体力和手电状态，不向他们发送本人的管理豁免。
        if (viewExempt && recipient == player) tag.putBoolean("viewExempt", true);
        buf.writeNbt(tag);
    }

    private void writeState(NbtCompound tag) {
        tag.putBoolean("tired", tired);
        tag.putInt("stamina", this.stamina);
        tag.putBoolean("flashLightOn", this.flashLightOn);
        tag.putBoolean("shouldRender", this.shouldRender);
        tag.putBoolean("isDoingCutscene", this.isDoingCutscene);
        tag.putBoolean("playingGlitchSound", this.playingGlitchSound);
        tag.putBoolean("shouldNoClip", this.shouldNoClip);
        tag.putBoolean("shouldDoStatic", this.shouldDoStatic);
        tag.putBoolean("isBeingCaptured", this.isBeingCaptured);
        tag.putBoolean("hasBeenCaptured", this.hasBeenCaptured);
        tag.putBoolean("isBeingReleased", this.isBeingReleased);
        tag.putBoolean("shouldBeMuted", this.shouldBeMuted);
        tag.putInt("teleportingTimer", teleportingTimer);
        tag.putBoolean("poolDive", poolDive);
        exploration.writeDisplay(tag);
    }

    public void sync() {
        if (!player.getWorld().isClient) InitializeComponents.PLAYER.sync(this.player);
    }

    @Override
    public void clientTick() {
        EntityClientHooks.tickPlayer.accept(this);
    }

    @Override
    public void serverTick() {
        getPrevSettings();

        // 体力、笑魇和语音判定均在主线程执行。
        updateStamina();

        // 共用一次附近实体查询。原版故障伤害看的是笑魇能否看见玩家，理智额外消耗还要求玩家正面注视。
        boolean inBackrooms = BackroomsLevels.isInBackrooms(player.getWorld().getRegistryKey());
        boolean staring = false;
        if (inBackrooms || serverGlitchTicks > 0) {
            boolean seen = false;
            boolean checkMood = inBackrooms && PlayerLifeState.participates(player);
            double range = Math.max(15, MoodConstants.SMILER_RANGE);
            if (!player.isSpectator() || checkMood) {
                var glitchBox = player.getBoundingBox().expand(15, 1, 15);
                for (SmilerEntity smiler : player.getWorld().getEntitiesByClass(SmilerEntity.class,
                        player.getBoundingBox().expand(range), SmilerEntity::isAlive)) {
                    if (!seen && !player.isSpectator() && glitchBox.intersects(smiler.getBoundingBox()) && smiler.canSee(player)) seen = true;
                    if (checkMood && !staring && smiler.isWatchedForMood(player)) staring = true;
                    if (seen && (!checkMood || staring)) break;
                }
            }
            serverGlitchTicks = Math.clamp(serverGlitchTicks + (seen ? 1 : -1), 0, 80);
            if (seen && serverGlitchTicks >= 20) shouldInflictGlitchDamage = true;
            if (!seen && serverGlitchTicks <= 60) shouldInflictGlitchDamage = false;
            if (shouldInflictGlitchDamage) player.damage(ModDamageTypes.of(player.getWorld(), ModDamageTypes.SMILER), 1.0f);
        }
        var mood = InitializeComponents.MOOD.get(player);
        mood.tick(inBackrooms, staring);
        // 本刻已耗尽时不再启动过层或自然入口，等服务刻末在当前层完成死亡结算。
        if (mood.value() <= MoodConstants.MIN && PlayerLifeState.participates(player)) return;
        BackroomsVoicechatPlugin.tickPlayer(this);
        if (hasBeenCaptured || isBeingCaptured || shouldBeMuted) {
            WorldEvents events = InitializeComponents.EVENTS.get(player.getWorld());
            if (!events.isCapturedPlayer(player)) WorldEvents.restorePlayer((ServerPlayerEntity) player);
        }


        if (checkBackroomsTeleport()) return;

        Optional<BackroomsLevel> backroomsLevel = BackroomsLevels.getLevel(this.player.getWorld());

        if (backroomsLevel.isPresent()) {
            BackroomsLevel level = backroomsLevel.get();

            // 单人满足出口条件后，只有触发者和当时在同行半径内的队友持有各自的倒计时和回调。
            if (currentTransition == null && player.isAlive() && !hasBeenCaptured) {
                if (level instanceof InteriorLevel) exposure.tick((ServerPlayerEntity) player);
                if (level instanceof annina.world.levels.custom.DeepLevel)
                    exploration.tick((ServerPlayerEntity) player, this);
                beginTransitions(level.checkForTransition(this, player.getWorld()));
            }

            if (level == BackroomsLevels.LEVEL324_BACKROOMS_LEVEL && this.player.getWorld().getBlockState(this.player.getBlockPos().offset(Direction.DOWN, 3)).isOf(Blocks.RED_WOOL)) {
                this.player.requestTeleport(this.player.getX(), this.player.getY() - 64, this.player.getZ());
            }

            if (level == BackroomsLevels.LEVEL324_BACKROOMS_LEVEL && this.player.getWorld().getBlockState(this.player.getBlockPos().offset(Direction.DOWN, 3)).isOf(Blocks.YELLOW_WOOL)) {
                this.player.requestTeleport(this.player.getX(), this.player.getY() + 64, this.player.getZ());
            }
        }

        if (currentTransition != null) {
            BackroomsLevel.CrossDimensionTeleport transfer = currentTransition.teleport();
            ServerWorld destination = player.getServer().getWorld(transfer.to().getWorldKey());
            if (!player.isAlive() || destination == null || player.getWorld().getRegistryKey() != transfer.from().getWorldKey()) {
                cancelTransition();
                sync();
            } else if (teleportingTimer <= 0) {
                InitializeComponents.EVENTS.get(player.getWorld()).releaseIfCaptured((ServerPlayerEntity) player);
                // 池室从竖井上方入场，清除上一层的惯性，避免冲出下方水池。
                Vec3d velocity = transfer.to() == BackroomsLevels.POOLROOMS_BACKROOMS_LEVEL
                        ? Vec3d.ZERO : player.getVelocity();
                Vec3d landing = transfer.pos();
                boolean branch = BranchRoutes.isBranch(transfer);
                if (branch) {
                    // 维修门和电梯没有连续的速度映射。落点被改建时先找附近净空，完全无路则保留原层。
                    velocity = Vec3d.ZERO;
                    landing = BranchRoutes.safeLanding(destination, landing, transfer.to().getSpawnPos());
                    if (landing == null) {
                        cancelTransition();
                        player.sendMessage(net.minecraft.text.Text.translatable("spb-revamped.door.blocked"), true);
                        sync();
                        return;
                    }
                    player.fallDistance = 0;
                } else if (transfer.to() == BackroomsLevels.LEVEL1_BACKROOMS_LEVEL
                        || transfer.to() == BackroomsLevels.LEVEL2_BACKROOMS_LEVEL) {
                    // 同一区块内的玩家可能从楼梯边缘或玩家搭建的平台触发。
                    // 保留可站立的相对位置，映射到墙内或走廊外时退回已验证的本层入口。
                    destination.getChunk(BlockPos.ofFloored(landing));
                    var body = new net.minecraft.util.math.Box(landing.x - .3, landing.y, landing.z - .3,
                            landing.x + .3, landing.y + 1.8, landing.z + .3);
                    if (!destination.isSpaceEmpty(body) || destination.isSpaceEmpty(body.offset(0, -.6, 0))) {
                        landing = transfer.to().getSpawnPos();
                        velocity = Vec3d.ZERO;
                    }
                    player.fallDistance = 0;
                }
                transfer.from().transitionOut(transfer);
                TeleportTarget target = new TeleportTarget(destination, landing, velocity,
                        // 入口室从背后的 06 楼梯进入，抵达时面向海门。主线保留原有朝向。
                        branch ? BranchRoutes.entryYaw(destination) : player.getYaw(), branch ? 0 : player.getPitch(), TeleportTarget.ADD_PORTAL_CHUNK_TICKET);
                currentTransition = null;
                poolDive = false;
                teleportingTimer = -1;
                if (player.teleportTo(target) != null) transfer.to().transitionIn(transfer);
                sync();
                return;
            } else {
                currentTransition.callback().tick(transfer, teleportingTimer--);
            }
        }

        if (BackroomsLevels.isInBackroomsLevel(player.getWorld(), BackroomsLevels.LEVEL324_BACKROOMS_LEVEL) && player.getPos().subtract(0, 64, 0).lengthSquared() > 10000 && player.getPos().y > 60) {
            summonSmilers();
        }


        updateEntityVisibility();

        shouldSync();
    }

    private void summonSmilers() {
        if (this.smilerSpawnDelay < 0) {
            SmilerEntity smiler = ModEntities.SMILER_ENTITY.create(this.player.getWorld());

            if (smiler == null) return;
            BlockPos.Mutable mutable = new BlockPos.Mutable();
            float randomAngle = random.nextFloat() * (float) (Math.PI * 2);
            Vec3d spawnPos = new Vec3d(0, 0, 15).rotateY(randomAngle).add(player.getPos());
            if (!this.player.getWorld().getBlockState(mutable.set(spawnPos.x, spawnPos.y, spawnPos.z)).blocksMovement()) {
                smiler.refreshPositionAndAngles(Math.floor(spawnPos.x) + 0.5f, spawnPos.y, Math.floor(spawnPos.z) + 0.5f, 0.0f, 0.0f);
                this.player.getWorld().spawnEntity(smiler);
                smilerSpawnDelay = 80;
            }
        }

        smilerSpawnDelay--;
    }

    private void updateStamina() {
        EntityAttributeInstance attributeInstance = this.player.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
        if(attributeInstance != null) {
            int prevStamina = this.stamina;
            if(!this.player.isCreative() && !this.player.isSpectator()){
                if(this.player.isSprinting()) {
                    this.stamina--;
                } else {
                    this.stamina = Math.min(this.stamina + 1, 300);
                }
            } else {
                this.stamina = 300;
            }

            if(this.stamina <= 0){
                this.stamina = 0;
                this.setTired(true);
            }

            if(this.isTired()){
                this.player.setSprinting(false);
                this.player.addExhaustion(0.05f);
                if(this.stamina > 200){
                    this.setTired(false);
                }
            } else if(!((ServerPlayNetworkSprint)((ServerPlayerEntity)this.player).networkHandler).getShouldStopSprinting()){
                this.player.setSprinting(true);
            }

            if ((!player.isSneaking() && !player.isSprinting()) || this.isTired()) {
                if(!attributeInstance.hasModifier(SLOW_SPEED_MODIFIER.id())) {
                    attributeInstance.addTemporaryModifier(SLOW_SPEED_MODIFIER);
                }
            } else if(attributeInstance.hasModifier(SLOW_SPEED_MODIFIER.id())) {
                attributeInstance.removeModifier(SLOW_SPEED_MODIFIER.id());
            }
            // 每变化 20 点仅同步给本人。
            if(prevStamina != this.stamina && this.stamina % 20 == 0){
                InitializeComponents.PLAYER.syncWith((ServerPlayerEntity) this.player, (ComponentProvider) this.player);
            }

        }
    }

    public boolean enterBackrooms() {
        if (!(player instanceof ServerPlayerEntity serverPlayer) || !player.isAlive()
                || BackroomsLevels.isInBackrooms(player.getWorld().getRegistryKey())) return false;
        ServerWorld backrooms = serverPlayer.getServer().getWorld(BackroomsLevels.LEVEL0_WORLD_KEY);
        if (backrooms == null) return false;
        cancelTransition();
        savePlayerInventory();
        player.getInventory().clear();
        TeleportTarget target = new TeleportTarget(backrooms, new Vec3d(1.5, 22, 1.5), Vec3d.ZERO,
                player.getYaw(), player.getPitch(), TeleportTarget.ADD_PORTAL_CHUNK_TICKET);
        // 传送失败时原地返还背包，防止世界不可用导致物品丢失。
        if (player.teleportTo(target) == null) {
            loadPlayerSavedInventory();
            return false;
        }
        setDoingCutscene(true);
        sync();
        return true;
    }

    private boolean checkBackroomsTeleport() {
        if (this.player.isInsideWall()) {
            if (this.player.getWorld().getRegistryKey() == World.OVERWORLD && !this.isDoingCutscene()) {
                suffocationTimer++;
                if (suffocationTimer == 1) {
                    SPBRevamped.sendPersonalPlaySoundPacket((ServerPlayerEntity) this.player, ModSounds.GLITCH, 1.0f, 1.0f);
                    this.playingGlitchSound = true;
                }

                if (suffocationTimer == 40) {
                    suffocationTimer = 0;
                    return enterBackrooms();
                }
            }
        } else {
            if (this.playingGlitchSound) {
                StopSoundS2CPacket stopSoundS2CPacket = new StopSoundS2CPacket(Identifier.of(SPBRevamped.MOD_ID, "glitch"), null);
                ((ServerPlayerEntity) this.player).networkHandler.sendPacket(stopSoundS2CPacket);
            }
            this.playingGlitchSound = false;
            suffocationTimer = 0;
        }
        return false;
    }

    private void updateEntityVisibility() {
        if(this.isTalkingTooLoud() && this.talkingTooLoudTimer >= 0){
            this.setVisibleToEntity(true);
            this.talkingTooLoudTimer--;
        } else if(this.talkingTooLoudTimer <= 0){
            this.setVisibleToEntity(false);
            this.setTalkingTooLoud(false);
            this.resetTalkingTooLoudTimer();
        }

        if(!this.isVisibleToEntity()) {
            float speed = this.player.horizontalSpeed - this.player.prevHorizontalSpeed;

            if (!this.player.isSneaking() && speed != 0) {
                this.visibilityTimer--;
            }
            if (this.player.isSprinting()) {
                this.visibilityTimer--;
            }

            //reset timer if the player is not moving
            if(speed == 0){
                this.visibilityTimer = 15;
            }

            if (this.visibilityTimer <= 0) {
                this.visibilityTimerCooldown = 20;
                this.setVisibleToEntity(true);
            }
        } else {
            if(this.visibilityTimerCooldown > 0){
                this.visibilityTimerCooldown--;
            } else {
                this.visibilityTimer = 15;
                if(!this.isTalkingTooLoud()) {
                    this.setVisibleToEntity(false);
                }
            }
        }
    }

    public void justChanged() {
        this.sync();
    }

    private void shouldSync() {
        boolean sync = this.prevFlashLightOn != this.flashLightOn;

        if (sync) {
            this.sync();
        }
    }

    private void getPrevSettings() {
        this.prevFlashLightOn = this.flashLightOn;
    }
}
