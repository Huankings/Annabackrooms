package annina.world.levels.custom;

import annina.SPBRevamped;
import annina.cca_stuff.PlayerComponent;
import annina.init.BackroomsLevels;
import annina.init.ModBlocks;
import annina.world.events.generic.lights.LightLevelFlicker;
import annina.world.events.level324.ScreechSoundEvent;
import annina.world.generation.chunk_generator.Level324ChunkGenerator;
import annina.world.levels.BackroomsLevel;
import annina.world.levels.BackroomsLevelWithLights;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.List;

public class Level324Backroomslevel extends BackroomsLevel implements BackroomsLevelWithLights {
    private Level0BackroomsLevel.LightState lightState = BackroomsLevelWithLights.LightState.ON;

    private static final Vec2f[] PUDDLES = new Vec2f[]{
            new Vec2f(300.0f, 0.0f),
            new Vec2f(-300.0f, 0.0f),
            new Vec2f(0.0f, 300.0f),
            new Vec2f(0.0f, -300.0f),
            new Vec2f(150.0f, 150.0f),
            new Vec2f(150.0f, -150.0f),
            new Vec2f(-150.0f, 150.0f),
            new Vec2f(-150.0f, -150.0f),
            new Vec2f(100.0f, 200.0f),
            new Vec2f(100.0f, -200.0f),
            new Vec2f(-100.0f, 200.0f),
            new Vec2f(-100.0f, -200.0f),
            new Vec2f(200.0f, 100.0f),
            new Vec2f(-200.0f, 100.0f),
            new Vec2f(200.0f, -100.0f),
            new Vec2f(-200.0f, -100.0f)
    };

    public Level324Backroomslevel() {
        super("level324", Level324ChunkGenerator.CODEC, new Vec3d(48.5, 65, 21.5), BackroomsLevels.LEVEL324_WORLD_KEY);

        this.registerEvent("flicker", LightLevelFlicker::new);
        this.registerEvent("ambience", ScreechSoundEvent::new);

        this.registerTransition((world, playerComponent, from) -> {
            int exitRadius = SPBRevamped.getExitSpawnRadius(world);

            if (from instanceof Level324Backroomslevel &&
                    hasGrassBeneath(playerComponent) &&
                    playerComponent.player.getPos().squaredDistanceTo(new Vec3d(0, 65, 0)) >= (long) (exitRadius / 3) * (exitRadius / 3) ) {
                return groupTransition(playerComponent, this::getInfiniteFieldsTransition);
            }

            return List.of();
        }, this.getLevelId() + " -> " + BackroomsLevels.INFINITE_FIELD_BACKROOMS_LEVEL.getLevelId());

        this.registerTransition((world, playerComponent, from) -> {
            if (from instanceof Level324Backroomslevel && playerComponent.player.getY() < 20) {
                Vec2f position = new Vec2f((float) playerComponent.player.getX(), (float) playerComponent.player.getZ());
                for (Vec2f vec2f : PUDDLES) {
                    if (vec2f.distanceSquared(position) < 4) {
                        return groupTransition(playerComponent, this::getPoolRoomsTransition);
                    }
                }
            }

            return List.of();
        }, this.getLevelId() + " -> " + BackroomsLevels.POOLROOMS_BACKROOMS_LEVEL.getLevelId());
    }

    private static boolean hasGrassBeneath(PlayerComponent playerComponent) {
        return playerComponent.player.getWorld().getBlockState(playerComponent.player.getBlockPos().down()).isOf(ModBlocks.RED_DIRT);
    }

    private LevelTransition getInfiniteFieldsTransition(PlayerComponent playerComponent) {
        return new LevelTransition(
                40,
                (teleport, tick) -> {
                    World world = teleport.playerComponent().player.getWorld();

                    if (world.isClient()) return;

                    if (tick == 20) {
                        teleport.playerComponent().setShouldNoClip(true);
                        teleport.playerComponent().sync();
                    }

                    if (tick == 14) {
                        SPBRevamped.sendBlackScreenPacket((ServerPlayerEntity) teleport.playerComponent().player, 20, true, false);
                    }

                    //After the screen turns black THEN teleport
                    if (tick == 1) {
                        teleport.playerComponent().setShouldNoClip(false);
                        teleport.playerComponent().sync();
                    }
                }, // Tick
                new CrossDimensionTeleport(
                        playerComponent,
                        BackroomsLevels.INFINITE_FIELD_BACKROOMS_LEVEL.getSpawnPos(),
                        this,
                        BackroomsLevels.INFINITE_FIELD_BACKROOMS_LEVEL
                ),
                (teleport, tick) -> {
                    teleport.playerComponent().setShouldNoClip(false);
                    teleport.playerComponent().sync();
                }); // Cancel
    }

    private LevelTransition getPoolRoomsTransition(PlayerComponent playerComponent) {
        return new LevelTransition(
                10,
                (teleport, tick) -> {
                    World world = teleport.playerComponent().player.getWorld();
                    if (tick == 9) {
                        teleport.playerComponent().setShouldNoClip(true);
                        teleport.playerComponent().sync();
                    }

                    if (world.isClient()) return;

                    if (tick == 4) {
                        SPBRevamped.sendBlackScreenPacket((ServerPlayerEntity) teleport.playerComponent().player, 20, true, false);
                    }

                    //After the screen turns black THEN teleport
                    if (tick == 1) {
                        teleport.playerComponent().setShouldNoClip(false);
                        teleport.playerComponent().sync();
                    }
                }, // Tick
                new CrossDimensionTeleport(
                        playerComponent,
                        PoolroomsBackroomsLevel.DIVE_START,
                        this,
                        BackroomsLevels.POOLROOMS_BACKROOMS_LEVEL
                ),
                (teleport, tick) -> {
                    teleport.playerComponent().setShouldNoClip(false);
                    teleport.playerComponent().sync();
                }); // Cancel
    }

    @Override
    public boolean rendersClouds() {
        return false;
    }

    @Override
    public boolean rendersSky() {
        return false;
    }

    public int nextEventDelay() {
        return random.nextInt(1000, 1200);
    }

    @Override
    public void writeToNbt(NbtCompound nbt) {
        nbt.putString("lightState", lightState.name());
    }

    @Override
    public void readFromNbt(NbtCompound nbt) {
        this.lightState = BackroomsLevelWithLights.LightState.read(nbt.getString("lightState"));

    }

    @Override
    public void transitionOut(CrossDimensionTeleport crossDimensionTeleport) {

    }

    @Override
    public void transitionIn(CrossDimensionTeleport crossDimensionTeleport) {

    }

    public void setLightState(Level0BackroomsLevel.LightState lightState) {
        this.justChanged();
        this.lightState = lightState;
    }

    public Level0BackroomsLevel.LightState getLightState() {
        return this.lightState;
    }
}
