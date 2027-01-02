package annina.init;

import annina.SPBRevamped;
import annina.world.generation.chunk_generator.InteriorChunkGenerator;
import annina.world.generation.chunk_generator.Level6ChunkGenerator;
import annina.world.generation.chunk_generator.Level7ChunkGenerator;
import annina.world.generation.chunk_generator.Level8ChunkGenerator;
import annina.world.levels.BackroomsLevel;
import annina.world.levels.WorldRepresentingBackroomsLevel;
import annina.world.levels.custom.*;
import annina.world.levels.custom.vanilla_representing.OverworldRepresentingBackroomsLevel;
import annina.world.levels.BackroomsLevelWithLights;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.dimension.DimensionType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class BackroomsLevels {
    public static final RegistryKey<DimensionType> LEVEL0_DIM_TYPE = RegistryKey.of(RegistryKeys.DIMENSION_TYPE, Identifier.of(SPBRevamped.MOD_ID, "level0_type"));
    public static final RegistryKey<World> LEVEL0_WORLD_KEY = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(SPBRevamped.MOD_ID, "level0"));
    public static final RegistryKey<World> LEVEL1_WORLD_KEY = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(SPBRevamped.MOD_ID, "level1"));
    public static final RegistryKey<World> LEVEL2_WORLD_KEY = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(SPBRevamped.MOD_ID, "level2"));
    public static final RegistryKey<World> LEVEL3_WORLD_KEY = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(SPBRevamped.MOD_ID, "level3"));
    public static final RegistryKey<World> LEVEL4_WORLD_KEY = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(SPBRevamped.MOD_ID, "level4"));
    public static final RegistryKey<World> LEVEL5_WORLD_KEY = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(SPBRevamped.MOD_ID, "level5"));
    public static final RegistryKey<World> LEVEL6_WORLD_KEY = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(SPBRevamped.MOD_ID, "level6"));
    public static final RegistryKey<World> LEVEL7_WORLD_KEY = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(SPBRevamped.MOD_ID, "level7"));
    public static final RegistryKey<World> LEVEL8_WORLD_KEY = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(SPBRevamped.MOD_ID, "level8"));
    public static final RegistryKey<World> POOLROOMS_WORLD_KEY = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(SPBRevamped.MOD_ID, "poolrooms"));
    public static final RegistryKey<World> INFINITE_FIELD_WORLD_KEY = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(SPBRevamped.MOD_ID, "infinite_field"));
    public static final RegistryKey<World> LEVEL324_WORLD_KEY = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(SPBRevamped.MOD_ID, "level324"));

    public static final BackroomsLevel LEVEL0_BACKROOMS_LEVEL = new Level0BackroomsLevel();
    public static final BackroomsLevel LEVEL1_BACKROOMS_LEVEL = new Level1BackroomsLevel();
    public static final BackroomsLevel LEVEL2_BACKROOMS_LEVEL = new Level2BackroomsLevel();
    public static final InteriorLevel LEVEL3_BACKROOMS_LEVEL = new InteriorLevel(LEVEL3_WORLD_KEY, InteriorChunkGenerator.STATION);
    public static final InteriorLevel LEVEL4_BACKROOMS_LEVEL = new InteriorLevel(LEVEL4_WORLD_KEY, InteriorChunkGenerator.OFFICE);
    public static final InteriorLevel LEVEL5_BACKROOMS_LEVEL = new InteriorLevel(LEVEL5_WORLD_KEY, InteriorChunkGenerator.HOTEL);
    public static final DeepLevel LEVEL6_BACKROOMS_LEVEL = new DeepLevel(LEVEL6_WORLD_KEY, Level6ChunkGenerator.CODEC, Level6ChunkGenerator.ENTRY);
    public static final DeepLevel LEVEL7_BACKROOMS_LEVEL = new DeepLevel(LEVEL7_WORLD_KEY, Level7ChunkGenerator.CODEC, Level7ChunkGenerator.ENTRY);
    public static final DeepLevel LEVEL8_BACKROOMS_LEVEL = new DeepLevel(LEVEL8_WORLD_KEY, Level8ChunkGenerator.CODEC, Level8ChunkGenerator.ENTRY);
    public static final BackroomsLevel POOLROOMS_BACKROOMS_LEVEL = new PoolroomsBackroomsLevel();
    public static final BackroomsLevel INFINITE_FIELD_BACKROOMS_LEVEL = new InfiniteGrassBackroomsLevel();
    public static final BackroomsLevel OVERWORLD_REPRESENTING_BACKROOMS_LEVEL = new OverworldRepresentingBackroomsLevel();
    public static final BackroomsLevel LEVEL324_BACKROOMS_LEVEL = new Level324Backroomslevel();

    public static List<BackroomsLevel> BACKROOMS_LEVELS = new ArrayList<>();

    public static void init() {
        BACKROOMS_LEVELS.add(LEVEL0_BACKROOMS_LEVEL);
        BACKROOMS_LEVELS.add(LEVEL1_BACKROOMS_LEVEL);
        BACKROOMS_LEVELS.add(LEVEL2_BACKROOMS_LEVEL);
        BACKROOMS_LEVELS.add(LEVEL3_BACKROOMS_LEVEL);
        BACKROOMS_LEVELS.add(LEVEL4_BACKROOMS_LEVEL);
        BACKROOMS_LEVELS.add(LEVEL5_BACKROOMS_LEVEL);
        BACKROOMS_LEVELS.add(POOLROOMS_BACKROOMS_LEVEL);
        BACKROOMS_LEVELS.add(INFINITE_FIELD_BACKROOMS_LEVEL);
        BACKROOMS_LEVELS.add(OVERWORLD_REPRESENTING_BACKROOMS_LEVEL);
        BACKROOMS_LEVELS.add(LEVEL324_BACKROOMS_LEVEL);
        BACKROOMS_LEVELS.add(LEVEL6_BACKROOMS_LEVEL);
        BACKROOMS_LEVELS.add(LEVEL7_BACKROOMS_LEVEL);
        BACKROOMS_LEVELS.add(LEVEL8_BACKROOMS_LEVEL);

        for (BackroomsLevel backroomsLevel : BACKROOMS_LEVELS) {
            backroomsLevel.register();
        }
        PoolroomsBackroomsLevel.registerDiveProtection();
        // 同一客户端可先后打开多个存档。先清空上个存档的计数，再由世界组件读取本次数据。
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            for (BackroomsLevel level : BACKROOMS_LEVELS) {
                level.readFromNbt(new NbtCompound());
                level.shouldSync();
            }
        });
        // 事件倒计时不会跨重启保存，不能留下永久停电、扭曲或日落过渡。
        ServerWorldEvents.LOAD.register((server, world) -> getLevel(world).ifPresent(level -> {
            if (level instanceof BackroomsLevelWithLights lights) {
                lights.setLightState(BackroomsLevelWithLights.LightState.ON);
            } else if (level instanceof Level2BackroomsLevel corridor) {
                corridor.setWarping(false);
            } else if (level instanceof PoolroomsBackroomsLevel pools) {
                pools.setSunsetTransitioning(false);
                if (pools.getTimeOfDay() >= 1.0f) pools.setTimeOfDay(0.0f);
            }
        }));
    }

    public static boolean isInBackroomsLevel(World world, BackroomsLevel level) {
        return getLevel(world).map(backroomsLevel -> backroomsLevel.equals(level)).orElse(false);
    }

    public static Optional<BackroomsLevel> getLevel(World world) {
        for (BackroomsLevel backroomsLevel : BACKROOMS_LEVELS) {
            if (backroomsLevel.getWorldKey().equals(world.getRegistryKey())) {
                return Optional.of(backroomsLevel);
            }
        }

        return Optional.empty();
    }

    public static boolean isInBackrooms(RegistryKey<World> world){
        // 视角读取可能在同一帧内反复调用。直接查已登记层级，避免每次创建流，也不把主世界占位层算入后室。
        for (BackroomsLevel level : BACKROOMS_LEVELS) {
            if (level.getWorldKey().equals(world) && !(level instanceof WorldRepresentingBackroomsLevel)) return true;
        }
        return false;
    }

    public static Vec3d getCurrentLevelsOrigin(RegistryKey<World> world) {
        for (BackroomsLevel backroomsLevel : BACKROOMS_LEVELS) {
            if (backroomsLevel.getWorldKey().equals(world)) {
                return backroomsLevel.getSpawnPos();
            }
        }

        return null;
    }

    public static Map<String, RegistryKey<World>> definitions = Map.ofEntries(
            Map.entry("LEVEL0", LEVEL0_WORLD_KEY),
            Map.entry("LEVEL1", LEVEL1_WORLD_KEY),
            Map.entry("LEVEL2", LEVEL2_WORLD_KEY),
            Map.entry("LEVEL3", LEVEL3_WORLD_KEY),
            Map.entry("LEVEL4", LEVEL4_WORLD_KEY),
            Map.entry("LEVEL5", LEVEL5_WORLD_KEY),
            Map.entry("LEVEL324", LEVEL324_WORLD_KEY),
            Map.entry("POOLROOMS", POOLROOMS_WORLD_KEY),
            Map.entry("INFINITE_FIELD", INFINITE_FIELD_WORLD_KEY),
            Map.entry("LEVEL6", LEVEL6_WORLD_KEY),
            Map.entry("LEVEL7", LEVEL7_WORLD_KEY),
            Map.entry("LEVEL8", LEVEL8_WORLD_KEY)
    );

    public static Optional<BackroomsLevel> getById(String levelId) {
        for (BackroomsLevel backroomsLevel : BACKROOMS_LEVELS) {
            if (backroomsLevel.getLevelId().equals(levelId)) {
                return Optional.of(backroomsLevel);
            }
        }

        return Optional.empty();
    }
}
