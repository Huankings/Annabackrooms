package annina.cca_stuff;

import annina.SPBRevamped;
import annina.entity.custom.SkinWalkerEntity;
import annina.init.BackroomsLevels;
import annina.init.ModEntities;
import annina.init.ModSounds;
import annina.sounds.voicechat.BackroomsVoicechatPlugin;
import annina.world.events.AbstractEvent;
import annina.world.levels.BackroomsLevel;
import annina.world.levels.BackroomsLevelWithLights;
import annina.world.levels.custom.Level0BackroomsLevel;
import org.ladysnake.cca.api.v3.component.sync.AutoSyncedComponent;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.predicate.entity.EntityPredicates;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.GameMode;
import net.minecraft.world.World;

import java.util.List;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;

public class WorldEvents implements AutoSyncedComponent, ServerTickingComponent {
    private final World world;

    private AbstractEvent activeEvent;
    public int ticks;
    private int delay;

    private static final UUID nullUUID = new UUID(0, 0);
    private int observationTicks;
    private UUID activeSkinwalkerTarget;
    public SkinWalkerEntity activeSkinWalkerEntity;

    public boolean done;
    private int tick;

    public WorldEvents(World world) {
        this.world = world;
        this.ticks = 0;
        this.delay = 1800;
        this.activeSkinwalkerTarget = nullUUID;

        this.done = false;
    }

    public void setActiveEvent(AbstractEvent activeEvent) {
        this.activeEvent = activeEvent;
    }
    public AbstractEvent getActiveEvent() {
        return this.activeEvent;
    }

    public PlayerEntity getActiveSkinwalkerTarget() {
        if(this.activeSkinwalkerTarget == null || this.activeSkinwalkerTarget.equals(nullUUID)){
            return null;
        }
        return this.world.getPlayerByUuid(this.activeSkinwalkerTarget);
    }
    public void setActiveSkinwalkerTarget(UUID uuid) {
        if (uuid.equals(activeSkinwalkerTarget)) return;
        activeSkinwalkerTarget = uuid;
        observationTicks = 0;
        sync();
    }

    public void sync() {
        InitializeComponents.EVENTS.sync(this.world);
    }

    @Override
    public void readFromNbt(NbtCompound tag, net.minecraft.registry.RegistryWrapper.WrapperLookup registries) {
        for (BackroomsLevel level: BackroomsLevels.BACKROOMS_LEVELS) {
            if (this.world.getRegistryKey() == level.getWorldKey()) {
                level.readFromNbt(tag);
            }
        }

        this.activeSkinwalkerTarget = world.isClient && tag.containsUuid("activeSkinwalkerTarget")
                ? tag.getUuid("activeSkinwalkerTarget") : nullUUID;
        this.done = tag.getBoolean("skinwalkerDone");
    }

    @Override
    public void writeToNbt(NbtCompound tag, net.minecraft.registry.RegistryWrapper.WrapperLookup registries) {
        for (BackroomsLevel level: BackroomsLevels.BACKROOMS_LEVELS) {
            if (this.world.getRegistryKey() == level.getWorldKey()) {
                level.writeToNbt(tag);
            }
        }

        tag.putUuid("activeSkinwalkerTarget", this.activeSkinwalkerTarget);
        tag.putBoolean("skinwalkerDone", this.done);
    }

    @Override
    public void serverTick() {
        if (activeSkinWalkerEntity != null) tickCapture();
        if (!world.getPlayers().isEmpty() && BackroomsLevels.isInBackrooms(world.getRegistryKey())) {
            ticks++;
            tickWorldEvents();
            if (world instanceof net.minecraft.server.world.ServerWorld serverWorld) {
                annina.entity.ai.InteriorWildlife.tick(serverWorld);
                CaveFlood.tick(serverWorld);
                annina.entity.deep.DeepWildlife.tick(serverWorld);
            }
            if (activeSkinWalkerEntity == null) tickSkinWalkerCapturing();
        }
        BackroomsLevels.getLevel(world).ifPresent(level -> {
            if (level.shouldSync()) sync();
        });
    }

    public boolean isCapturedPlayer(PlayerEntity player) {
        return activeSkinWalkerEntity != null && player.getUuid().equals(activeSkinwalkerTarget);
    }

    public static void restorePlayer(ServerPlayerEntity player) {
        PlayerComponent state = InitializeComponents.PLAYER.get(player);
        if (!state.hasBeenCaptured() && !state.isBeingCaptured() && !state.shouldBeMuted() && !state.isBeingReleased()) return;
        state.setBeingReleased(false);
        state.setBeingCaptured(false);
        state.setHasBeenCaptured(false);
        state.setShouldBeMuted(false);
        player.changeGameMode(state.getPrevGameMode() == null ? GameMode.SURVIVAL : state.getPrevGameMode());
        state.setPrevGameMode(null);
        player.setCameraEntity(player);
        state.sync();
    }

    public boolean releaseIfCaptured(ServerPlayerEntity player) {
        if (!isCapturedPlayer(player)) return false;
        endCapture(player);
        return true;
    }

    private void endCapture(ServerPlayerEntity target) {
        if (target != null) restorePlayer(target);
        if (activeSkinWalkerEntity != null) {
            if (tick > 0 || activeSkinWalkerEntity.component.shouldBeginReveal()) {
                setLights(BackroomsLevelWithLights.LightState.ON);
            }
            activeSkinWalkerEntity.discard();
        }
        activeSkinWalkerEntity = null;
        tick = 0;
        setActiveSkinwalkerTarget(nullUUID);
        // 先撤销世界中的捕获关系再同步；调试授权与实际捕获分别判定，互不代替。
        if (target != null) InitializeComponents.MOOD.get(target).sync();
    }

    private void setLights(BackroomsLevelWithLights.LightState state) {
        if (BackroomsLevels.getLevel(world).orElse(null) instanceof Level0BackroomsLevel level) {
            level.setLightState(state);
        }
    }

    private void tickCapture() {
        // 强制结束路径涵盖断线、换层、死亡和实体被移除，正常释放在第 80 tick 主动丢弃实体。
        ServerPlayerEntity target = (ServerPlayerEntity) getActiveSkinwalkerTarget();
        if (target == null || !target.isAlive() || (tick < 80 && !activeSkinWalkerEntity.isAlive())) {
            endCapture(target);
            return;
        }
        if (!activeSkinWalkerEntity.component.shouldBeginRelease()) {
            if (!target.isSpectator()) target.changeGameMode(GameMode.SPECTATOR);
            if (target.getCameraEntity() != activeSkinWalkerEntity) target.setCameraEntity(activeSkinWalkerEntity);
            return;
        }
        tick++;
        if (tick == 1) setLights(BackroomsLevelWithLights.LightState.FLICKER);
        if (tick == 80) {
            setLights(BackroomsLevelWithLights.LightState.OFF);
            PlayerComponent state = InitializeComponents.PLAYER.get(target);
            state.setBeingReleased(true);
            state.sync();
            SPBRevamped.sendPersonalPlaySoundPacket(target, ModSounds.SKINWALKER_RELEASE, 1.0f, 1.0f);
            target.changeGameMode(state.getPrevGameMode() == null ? GameMode.SURVIVAL : state.getPrevGameMode());
            target.setCameraEntity(target);
            for (PlayerEntity player : world.getPlayers()) {
                PlayerComponent component = InitializeComponents.PLAYER.get(player);
                component.setFlashLightOn(false);
                component.sync();
            }
            activeSkinWalkerEntity.discard();
        }
        if (tick >= 105) endCapture(target);
    }

    private void tickSkinWalkerCapturing() {
        if (done || world.getRegistryKey() != BackroomsLevels.LEVEL0_WORLD_KEY
                || !(BackroomsLevels.getLevel(world).orElse(null) instanceof Level0BackroomsLevel level)
                || level.getIntercomCount() < 2) return;

        // 仅在当前层选择参与者，并让客户端先获得观察对象，避免同一 tick 发出目标就立即抓捕。
        List<? extends PlayerEntity> players = world.getPlayers().stream()
                .filter(EntityPredicates.EXCEPT_CREATIVE_OR_SPECTATOR)
                .filter(p -> p.isAlive() && InitializeComponents.PLAYER.get(p).currentTransition == null).toList();
        if (players.size() < 2) {
            setActiveSkinwalkerTarget(nullUUID);
            return;
        }
        PlayerEntity target = players.stream().filter(p -> BackroomsVoicechatPlugin.isConnected(p.getUuid()))
                .min(Comparator.comparingInt(p -> BackroomsVoicechatPlugin.speakingTime(p.getUuid()))).orElse(null);
        if (target == null) {
            setActiveSkinwalkerTarget(nullUUID);
            return;
        }
        setActiveSkinwalkerTarget(target.getUuid());
        if (++observationTicks < 20 || InitializeComponents.PLAYER.get(target).isSpeaking()) return;
        for (PlayerEntity observer : players) {
            if (observer != target && observer.squaredDistanceTo(target) <= 2500 && observer.canSee(target)
                    && InitializeComponents.PLAYER.get(observer).canSeeActiveSkinWalkerTarget()) return;
        }
        if (capture((ServerPlayerEntity) target)) {
            done = true;
            sync();
        }
    }

    public boolean capture(ServerPlayerEntity target) {
        if (activeSkinWalkerEntity != null || !target.isAlive() || target.getWorld() != world) return false;
        PlayerComponent state = InitializeComponents.PLAYER.get(target);
        if (state.hasBeenCaptured()) return false;
        setActiveSkinwalkerTarget(target.getUuid());
        SkinWalkerEntity walker = ModEntities.SKIN_WALKER_ENTITY.create(world);
        if (walker == null) return false;
        walker.refreshPositionAndAngles(target.getX(), target.getY(), target.getZ(), target.getYaw(), target.getPitch());
        walker.setVelocity(target.getVelocity());
        if (!world.spawnEntity(walker)) {
            setActiveSkinwalkerTarget(nullUUID);
            return false;
        }
        activeSkinWalkerEntity = walker;
        tick = 0;
        state.setPrevGameMode(target.interactionManager.getGameMode());
        state.setBeingCaptured(true);
        state.setHasBeenCaptured(true);
        state.setShouldBeMuted(true);
        state.sync();
        // 此时世界已持有真实替身。先把特殊存活授权发给本人，避免切到旁观的瞬间放开列表和视角。
        InitializeComponents.MOOD.get(target).sync();
        target.changeGameMode(GameMode.SPECTATOR);
        target.setCameraEntity(walker);
        return true;
    }

    private void tickWorldEvents() {
        if (activeEvent == null) {
            this.delay--;
            if (this.delay > 0) {
                return;
            }

            this.delay = 0;

            Optional<BackroomsLevel> currentDimension = BackroomsLevels.getLevel(world);

            if (currentDimension.isEmpty()) {
                return;
            }

            this.activeEvent = currentDimension.get().getRandomEvent(world);
            activeEvent.init(this.world);
            ticks = 0;
            this.delay = currentDimension.get().nextEventDelay();

            return;
        }

        if (activeEvent.duration() <= ticks) {
            activeEvent.finish(this.world);
            if (activeEvent.isDone()) activeEvent = null;
        } else {
            activeEvent.ticks(ticks, this.world);
        }
    }

}
