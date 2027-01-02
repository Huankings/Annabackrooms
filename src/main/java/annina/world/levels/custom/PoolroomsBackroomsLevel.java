package annina.world.levels.custom;

import annina.SPBRevamped;
import annina.cca_stuff.PlayerComponent;
import annina.init.BackroomsLevels;
import annina.world.events.poolrooms.PoolroomsAmbience;
import annina.world.events.poolrooms.PoolroomsSunset;
import annina.world.generation.chunk_generator.PoolroomsChunkGenerator;
import annina.world.levels.BackroomsLevel;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public class PoolroomsBackroomsLevel extends BackroomsLevel {
    // 自然进入时从竖井坠入中心水池。命令和重生使用干燥的池边，避免重生时再次坠落。
    public static final Vec3d DIVE_START = new Vec3d(16, 106, 16);
    private static final Map<ServerPlayerEntity, Integer> DIVING = new IdentityHashMap<>();

    public static void registerDiveProtection() {
        // 只防首次落地的摔伤，入水或落地后立即撤销，不影响酸水、实体等伤害。
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (!(entity instanceof ServerPlayerEntity player) || !source.isOf(DamageTypes.FALL)
                    || player.getWorld().getRegistryKey() != BackroomsLevels.POOLROOMS_WORLD_KEY) return true;
            return DIVING.remove(player) == null;
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> DIVING.entrySet().removeIf(entry -> {
            ServerPlayerEntity player = entry.getKey();
            if (player.isRemoved() || player.isDisconnected() || !player.isAlive()
                    || player.getWorld().getRegistryKey() != BackroomsLevels.POOLROOMS_WORLD_KEY) return true;
            // 刚传送的一帧可能仍带有上一层的 onGround 标记。
            if (player.isTouchingWater() || (player.getY() < DIVE_START.y && player.isOnGround())) {
                player.fallDistance = 0;
                return true;
            }
            int ticksLeft = entry.getValue() - 1;
            entry.setValue(ticksLeft);
            return ticksLeft <= 0;
        }));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> DIVING.clear());
    }

    public float timeOfDay = 0;
    public boolean sunsetTransitioning = false;

    public PoolroomsBackroomsLevel() {
        super("poolrooms", PoolroomsChunkGenerator.CODEC, new RoomCount(1), new Vec3d(16.5, 22, 10.5), BackroomsLevels.POOLROOMS_WORLD_KEY);
    }

    @Override
    public boolean rendersClouds() {
        return false;
    }

    @Override
    public boolean rendersSky() {
        return false;
    }

    @Override
    public void register() {
        super.register();

        this.registerEvent("sunset", PoolroomsSunset::new);
        this.registerEvent("abience", PoolroomsAmbience::new);

        this.registerTransition((world, playerComponent, from) -> {
            if (from instanceof PoolroomsBackroomsLevel && playerComponent.player.getWorld().getLightLevel(playerComponent.player.getBlockPos()) == 0 && playerComponent.player.getPos().y < 60 && playerComponent.player.getPos().y > 52) {
                return groupTransition(playerComponent, this::getInfiniteFieldTransition);
            }

            return List.of();

        }, this.getLevelId() + "->" + BackroomsLevels.INFINITE_FIELD_BACKROOMS_LEVEL.getLevelId());
    }

    private LevelTransition getInfiniteFieldTransition(PlayerComponent playerComponent) {
        return new LevelTransition(
                1,
                (teleport, tick) -> {
                    if (!teleport.playerComponent().player.getWorld().isClient()) {
                        SPBRevamped.sendBlackScreenPacket((ServerPlayerEntity) teleport.playerComponent().player, 60, true, false);
                    }
                },
                new CrossDimensionTeleport(
                        playerComponent,
                        BackroomsLevels.INFINITE_FIELD_BACKROOMS_LEVEL.getSpawnPos(),
                        this,
                        BackroomsLevels.INFINITE_FIELD_BACKROOMS_LEVEL
                ),
                (teleport, tick) -> {});
    }

    @Override
    public int nextEventDelay() {
        return random.nextInt(800, 1000);
    }

    public boolean isNoon() {
        return timeOfDay != 0.25 && timeOfDay != 0.75;
    }

    public float getTimeOfDay() {
        return timeOfDay;
    }

    @Override
    public BoolTextPair allowsTorch() {
        return new BoolTextPair(false, Text.translatable("spb-revamped.flashlight.wet1").append(Text.translatable("spb-revamped.flashlight.wet2").formatted(Formatting.RED)));
    }

    @Override
    public boolean hasVanillaLighting() {
        return true;
    }

    public void setTimeOfDay(float timeOfDay) {
        this.justChanged();
        this.timeOfDay = timeOfDay;
    }

    public boolean isSunsetTransitioning() {
        return sunsetTransitioning;
    }

    public void setSunsetTransitioning(boolean sunsetTransitioning) {
        this.justChanged();
        this.sunsetTransitioning = sunsetTransitioning;
    }

    @Override
    public void writeToNbt(NbtCompound nbt) {
        nbt.putFloat("timeOfDay", timeOfDay);
        nbt.putBoolean("sunsetTransitioning", sunsetTransitioning);
    }

    @Override
    public void readFromNbt(NbtCompound nbt) {
        this.timeOfDay = nbt.getFloat("timeOfDay");
        this.sunsetTransitioning = nbt.getBoolean("sunsetTransitioning");
    }

    @Override
    public void transitionOut(CrossDimensionTeleport crossDimensionTeleport) {
        crossDimensionTeleport.playerComponent().player.fallDistance = 0;
    }

    @Override
    public void transitionIn(CrossDimensionTeleport crossDimensionTeleport) {
        if (crossDimensionTeleport.playerComponent().player instanceof ServerPlayerEntity player
                && crossDimensionTeleport.pos().equals(DIVE_START)) {
            player.fallDistance = 0;
            DIVING.put(player, 200);
        }
    }
}
