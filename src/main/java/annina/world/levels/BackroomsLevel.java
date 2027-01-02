package annina.world.levels;

import com.mojang.serialization.MapCodec;
import annina.cca_stuff.InitializeComponents;
import annina.SPBRevamped;
import annina.cca_stuff.PlayerComponent;
import annina.world.events.AbstractEvent;
import annina.world.events.EmptyEvent;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Function;
import java.util.function.Supplier;

public abstract class BackroomsLevel {
    /** 自然出口和主动门的同行半径（格）。以触发玩家为球心，包含边界，与第 2 层出口的生成半径无关。 */
    public static final double GROUP_TRANSITION_RADIUS = 6.0;

    private final String levelId;
    private final String modId;
    private final RoomCount roomCount;
    private final MapCodec<? extends ChunkGenerator> chunkGeneratorCodec;
    private final RegistryKey<World> worldKey;
    private final Vec3d spawnPos;
    public Random random = new Random();
    private boolean shouldSync = false;
    private final HashMap<String, Supplier<AbstractEvent>> events = new HashMap<>();
    private final Map<String, LevelTransitionCriteriaCallback> transitions = new LinkedHashMap<>();

    public BackroomsLevel(String levelId, MapCodec<? extends ChunkGenerator> chunkGenerator, Vec3d spawnPos, RegistryKey<World> worldKey) {
        this(levelId, chunkGenerator, null, spawnPos, worldKey, SPBRevamped.MOD_ID);
    }

    public BackroomsLevel(String levelId, MapCodec<? extends ChunkGenerator> chunkGenerator, RoomCount roomCount, Vec3d spawnPos, RegistryKey<World> worldKey) {
        this(levelId, chunkGenerator, roomCount, spawnPos, worldKey, SPBRevamped.MOD_ID);
    }

    public BackroomsLevel(String levelId, MapCodec<? extends ChunkGenerator> chunkGenerator, Vec3d spawnPos, RegistryKey<World> worldKey, String modId) {
        this(levelId, chunkGenerator, null, spawnPos, worldKey, modId);
    }

    public BackroomsLevel(String levelId, MapCodec<? extends ChunkGenerator> chunkGenerator, @Nullable RoomCount roomCount, Vec3d spawnPos, RegistryKey<World> worldKey, String modId) {
        this.levelId = levelId;
        this.chunkGeneratorCodec = chunkGenerator;
        this.spawnPos = spawnPos;
        this.worldKey = worldKey;
        this.modId = modId;

        this.roomCount = roomCount;
    }

    public void register() {
        Registry.register(Registries.CHUNK_GENERATOR, Identifier.of(modId, levelId + "_chunk_generator"), chunkGeneratorCodec);
    }

    public String getLevelId() {
        return levelId;
    }

    public String getModId() {
        return modId;
    }

    public RegistryKey<World> getWorldKey() {
        return worldKey;
    }

    public Vec3d getSpawnPos() {
        return spawnPos;
    }

    public Optional<RoomCount> getRoomCount() {
        return Optional.ofNullable(roomCount);
    }

    /**
     * If the level allows the torch to be used.
     * @return a BoolTextPair containing the value and a message to display to the player.
     */
    public BoolTextPair allowsTorch() {
        return new BoolTextPair(true, Text.translatable("spb-revamped.flashlight.allowed"));
    }

    /**
     * If the level renders the sky.
     * Also look at {@link #rendersClouds()}.
     * @return if the sky renders.
     */
    public boolean rendersSky() {
        return true;
    }

    /**
     * If the level renders the sky.
     * Also look at {@link #rendersSky()}.
     * @return if the sky renders.
     */
    public boolean rendersClouds() {
        return true;
    }

    /**
     * @return If the level has vanilla lighting.
     * Without vanilla lighting, the level will be completely dark without light sources like the torch.
     */
    public boolean hasVanillaLighting() {
        return false;
    }

    public record BoolTextPair(boolean value, MutableText string) {}

    public AbstractEvent getRandomEvent(World world) {
        if (this.events.isEmpty()) {
            return new EmptyEvent();
        }

        var choices = List.copyOf(events.values());
        return choices.get(random.nextInt(choices.size())).get();
    }

    public List<LevelTransition> checkForTransition(PlayerComponent playerComponent, World world) {
        // 跨维度只由服务器判定。每条规则只求值一次，防止重复创建同行玩家的传送任务。
        if (world.isClient() || !playerComponent.player.isAlive()) return List.of();
        for (LevelTransitionCriteriaCallback rule : transitions.values()) {
            List<LevelTransition> group = rule.predicate(world, playerComponent, this);
            if (!group.isEmpty()) return group;
        }
        return List.of();
    }

    static boolean withinTransitionRange(Vec3d origin, Vec3d position) {
        // 按脚底的真实三维坐标比较，楼上、楼下也要计入高度差，不取整到方块或区块。
        return origin.squaredDistanceTo(position) <= GROUP_TRANSITION_RADIUS * GROUP_TRANSITION_RADIUS;
    }

    protected List<LevelTransition> groupTransition(PlayerComponent trigger, Function<PlayerComponent, LevelTransition> factory) {
        // 触发时只以本人为中心选一次人，不沿队友接力扩散，也不在黑屏或坠落时重新增减成员。
        Vec3d origin = trigger.player.getPos();
        List<LevelTransition> result = new ArrayList<>();
        for (var player : trigger.player.getWorld().getPlayers()) {
            if (!player.isAlive() || !withinTransitionRange(origin, player.getPos())) continue;
            PlayerComponent component = InitializeComponents.PLAYER.get(player);
            if (component.currentTransition == null) result.add(factory.apply(component));
        }
        return result;
    }

    public void justChanged() {
        this.shouldSync = true;
    }

    public abstract int nextEventDelay();

    /**
     * Called when the level needs to be synced or saved to disk.
     * Here you can put anything you want to save to the NBT.
     * You do <b>not</b> needing to make a NbtCompound first. That is handled by the WorldEvents class.
     * <b>NOTE</b>: You should not only save data here which you want to <b>save</b> to disk but also which you want to <b>sync</b>.
     * @param nbt the NbtCompound to save in, assigned by the WorldEvents class.
     */
    public abstract void writeToNbt(NbtCompound nbt);

    /**
     * Called when the level is loaded from disk.
     * Here you can read anything you want to load from the NBT into your level.
     * You do <b>not</b> needing to step down into an NbtCompound first. That is handled by the WorldEvents class.
     * @param nbt the NbtCompound to load in, assigned by the WorldEvents class.
     */
    public abstract void readFromNbt(NbtCompound nbt);

    public boolean shouldSync() {
        boolean shouldSync = this.shouldSync;
        this.shouldSync = false;
        return shouldSync;
    }

    // 服务端在实际传送之前退出源层，传送成功之后进入目标层。
    public abstract void transitionOut(CrossDimensionTeleport crossDimensionTeleport);
    public abstract void transitionIn(CrossDimensionTeleport crossDimensionTeleport);

    public void registerTransition(LevelTransitionCriteriaCallback transition, String name) {
        this.transitions.put(name, transition);
    }

    public void unregisterTransition(String name) {
        this.transitions.remove(name);
    }


    public void registerEvent(String name, Supplier<AbstractEvent> event) {
        this.events.put(name, event);
    }

    public void unregisterEvents(String name) {
        this.events.remove(name);
    }

    /**
     * @param duration How many ticks the transition should take.
     * @param callback The callback to call every tick during the transition. <b>Note:</b> The last tick which is called is 1. Not 0. The teleport happens on 0.
     * @param teleport The teleport to perform when the transition is done.
     * @param cancel The callback to call when the transition is cancelled. <b>Note:</b> This is currently not used as canceling transitions has proven very buggy.
     */
    public record LevelTransition(int duration, TransitionTickCallback callback, CrossDimensionTeleport teleport, TransitionCancelCallback cancel) {}

    public interface TransitionTickCallback {
        void tick(CrossDimensionTeleport teleport, int tick);
    }

    public interface TransitionCancelCallback {
        void cancel(CrossDimensionTeleport teleport, int tick);
    }

    public record CrossDimensionTeleport(PlayerComponent playerComponent, Vec3d pos, BackroomsLevel from, BackroomsLevel to) {}

    public interface LevelTransitionCriteriaCallback {
        List<LevelTransition> predicate(World world, PlayerComponent playerComponent, BackroomsLevel from);
    }

    public record RoomCount(int aRoomCount, int bRoomCount, int cRoomCount, int dRoomCount, int eRoomCount) {
        public RoomCount(int i) {
            this(i, i, i, i, i);
        }
    }
}
