package annina.world.generation.chunk_generator;

import annina.SPBRevamped;
import annina.init.BackroomsLevels;
import annina.init.ModBlocks;
import annina.init.ModItems;
import annina.world.generation.RoomLayout;
import annina.world.levels.BackroomsLevel;
import annina.world.levels.custom.PoolroomsBackroomsLevel;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.Vec3d;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.Lifecycle;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.datafixer.Schemas;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.loot.LootTable;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.registry.*;
import net.minecraft.resource.LifecycledResourceManagerImpl;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.structure.StructureTemplateManager;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.dimension.DimensionOptions;
import net.minecraft.world.dimension.DimensionType;
import net.minecraft.world.gen.chunk.ChunkGeneratorSettings;
import net.minecraft.world.level.storage.LevelStorage;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

/** 使用实际的 1.21.1 Codec、数据修复器、NBT 模板和区域算法，单独验证十二层世界生成。 */
public final class CheckLayouts {
    private static final long SEED = 983481452L;
    private static long checkedWrites;
    private static List<BackroomsLevel> levels() {
        return List.of(
                BackroomsLevels.LEVEL0_BACKROOMS_LEVEL, BackroomsLevels.LEVEL1_BACKROOMS_LEVEL,
                BackroomsLevels.POOLROOMS_BACKROOMS_LEVEL, BackroomsLevels.LEVEL2_BACKROOMS_LEVEL,
                BackroomsLevels.LEVEL3_BACKROOMS_LEVEL, BackroomsLevels.LEVEL4_BACKROOMS_LEVEL,
                BackroomsLevels.LEVEL5_BACKROOMS_LEVEL, BackroomsLevels.LEVEL6_BACKROOMS_LEVEL,
                BackroomsLevels.LEVEL7_BACKROOMS_LEVEL, BackroomsLevels.LEVEL8_BACKROOMS_LEVEL,
                BackroomsLevels.INFINITE_FIELD_BACKROOMS_LEVEL, BackroomsLevels.LEVEL324_BACKROOMS_LEVEL);
    }

    // 由 LayoutBootstrap 在原版注册表冻结之前调用。
    public static void register() {
        ModBlocks.init();
        // 独立 JVM 没有 Fabric 在追加 Block 时执行的状态缓存初始化。
        // 与正式游戏一样构建形状和含水状态，否则 waterlogged=true 的导绳会被误判为空气。
        for (var block : annina.init.InteriorBlocks.blocks()) block.getStateManager().getStates().forEach(BlockState::initShapeCache);
        ModBlocks.CAVE_FLOOD.getDefaultState().initShapeCache();
        ModItems.registerModItems();
        levels().forEach(BackroomsLevel::register);
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args.length == 1 ? args[0] : "src/main/resources/data/" + SPBRevamped.MOD_ID);
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
        var ops = BuiltinRegistries.createWrapperLookup().getOps(JsonOps.INSTANCE);
        var dimensions = RegistryWrapper.WrapperLookup.of(Stream.of(
                registry(root.resolve("dimension_type"), RegistryKeys.DIMENSION_TYPE, DimensionType.CODEC, ops),
                registry(root.resolve("worldgen/biome"), RegistryKeys.BIOME, Biome.CODEC, ops),
                registry(root.resolve("worldgen/noise_settings"), RegistryKeys.CHUNK_GENERATOR_SETTINGS, ChunkGeneratorSettings.CODEC, ops)
        )).getOps(JsonOps.INSTANCE);
        read(root.resolve("damage_type/acid_water.json"), DamageType.CODEC, ops);
        read(root.resolve("damage_type/smiler.json"), DamageType.CODEC, ops);
        for (String damage : List.of("black_sludge", "occupied_window", "exposed_wire", "boiler_steam",
                "hypothermia", "foul_air", "sharp_rock", "cave_heat", "rockfall", "tar_pool")) {
            read(root.resolve("damage_type/" + damage + ".json"), DamageType.CODEC, ops);
        }
        for (String table : List.of("crate_loot_table", "station_cache", "hotel_luggage", "wet_bag", "field_cache", "spore_cache")) {
            read(root.resolve("loot_table/" + table + ".json"), LootTable.CODEC, ops);
        }

        // 临时会话只满足游戏模板管理器的初始化要求，不会打开玩家存档。
        var storage = LevelStorage.create(Path.of("layout_scratch"));
        try (var session = storage.createSession("test");
             var resources = new LifecycledResourceManagerImpl(ResourceType.SERVER_DATA, List.of())) {
            var manager = new Templates(resources, session, root.resolve("structure"));
            int layouts = 0;
            for (var level : levels()) {
                var file = root.resolve("dimension/" + level.getWorldKey().getValue().getPath() + ".json");
                var dimension = read(file, DimensionOptions.CODEC, dimensions);
                if (!(dimension.chunkGenerator() instanceof BackroomsChunkGenerator generator)) {
                    throw new AssertionError("错误的生成器 " + file);
                }
                if (generator instanceof DeepChunkGenerator deep) {
                    layouts += CheckDeep.verify(deep, manager, level);
                } else layouts += checkLevel(generator, manager, level);
            }
            CheckInteriors.verify(manager, manager.templates);
            if (checkedWrites == 0) throw new AssertionError("未执行模板放置");
            System.out.printf("通过检查，共 %d 个模板、%d 份区域布局、%d 次模拟方块写入。%n",
                    manager.templates.size(), layouts, checkedWrites);
        }
    }

    private static <T> T read(Path path, Codec<T> codec, RegistryOps<JsonElement> ops) throws IOException {
        return codec.parse(ops, JsonParser.parseString(Files.readString(path)))
                .getOrThrow(message -> new IllegalStateException(path + " " + message));
    }

    private static <T> RegistryWrapper.Impl<T> registry(Path dir, RegistryKey<Registry<T>> key,
                                                        Codec<T> codec, RegistryOps<JsonElement> ops) throws IOException {
        var registry = new SimpleRegistry<>(key, Lifecycle.stable());
        try (var paths = Files.list(dir)) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                String id = path.getFileName().toString().replace(".json", "");
                Registry.register(registry, Identifier.of(SPBRevamped.MOD_ID, id), read(path, codec, ops));
            }
        }
        return registry.freeze().getReadOnlyWrapper();
    }

    private static final class Templates extends StructureTemplateManager {
        private final Map<Identifier, StructureTemplate> templates = new HashMap<>();
        private final Set<String> used = new HashSet<>();

        Templates(ResourceManager resources, LevelStorage.Session session, Path directory) throws IOException {
            super(resources, session, Schemas.getFixer(), Registries.BLOCK.getReadOnlyWrapper());
            try (var files = Files.walk(directory)) {
                for (Path path : files.filter(file -> file.toString().endsWith(".nbt")).toList()) {
                    var nbt = NbtIo.readCompressed(path, NbtSizeTracker.of(64L << 20));
                    var palette = nbt.getList("palette", NbtElement.COMPOUND_TYPE);
                    for (int i = 0; i < palette.size(); i++) {
                        var block = Identifier.of(palette.getCompound(i).getString("Name"));
                        if (!Registries.BLOCK.containsId(block)) throw new AssertionError("模板引用未知方块 " + block + " " + path);
                    }
                    String id = directory.relativize(path).toString().replace('\\', '/').replace(".nbt", "");
                    templates.put(Identifier.of(SPBRevamped.MOD_ID, id), createTemplate(nbt));
                }
            }
            if (templates.size() < 347) throw new AssertionError("模板缺失，找到 " + templates.size());
        }

        @Override
        public Optional<StructureTemplate> getTemplate(Identifier id) {
            used.add(id.getPath());
            return Optional.ofNullable(templates.get(id));
        }
    }

    private static int checkLevel(BackroomsChunkGenerator generator, Templates manager, BackroomsLevel level) {
        manager.used.clear();
        int count = 0;
        Map<BlockPos, BlockState> entrance = new HashMap<>();
        boolean maze = generator instanceof Level0ChunkGenerator || generator instanceof Level1ChunkGenerator
                || generator instanceof PoolroomsChunkGenerator;
        boolean indoor = generator instanceof InteriorChunkGenerator;
        int stride = maze || indoor ? 80 : 16;
        int limit = (generator instanceof InfGrassChunkGenerator ? 70 : 8) * stride;
        for (int x = -limit; x <= limit; x += stride) {
            for (int z = -limit; z <= limit; z += stride) {
                var rooms = plan(generator, manager, level, x, z);
                if (maze || indoor) checkGrid(level, rooms, x, z);
                if ((maze || indoor) && x >= -80 && x <= 0 && z >= -80 && z <= 0) {
                    checkPlacement(rooms, x - 32, z - 32, 80, entrance);
                } else if (!maze && !indoor && x >= -16 && x <= 48 && z >= -16 && z < 32) {
                    checkPlacement(rooms, x, z, 16, entrance);
                }
                if (Math.abs(x) <= stride && Math.abs(z) <= stride && !rooms.equals(plan(generator, manager, level, x, z))) {
                    throw new AssertionError("相同种子和坐标的布局不一致 " + level.getLevelId() + " " + x + "/" + z);
                }
                count++;
            }
        }
        checkSpawn(level, entrance);
        if (generator instanceof Level2ChunkGenerator) CheckInteriors.doors(generator, manager, level);
        List<String> required = switch (level.getLevelId()) {
            case "level0" -> List.of("level0/stairwell_0");
            case "level1" -> List.of("level1/stairwell_1", "level1/stairwell2_1");
            case "level2" -> List.of("level2/stairwell2_2");
            case "level3" -> List.of("level3/distribution", "level3/generator_lift", "level3/hotel_lift", "level3/sanctum");
            case "level4" -> List.of("level4/reception", "level4/transfer", "level4/stairwell", "level4/maintenance");
            case "level5" -> List.of("level5/promenade", "level5/lift_lobby", "level5/stairwell", "level5/beverly", "level5/hive");
            case "poolrooms" -> List.of("poolrooms/entrance", "poolrooms/poolrooms_exit", "poolrooms/poolrooms_exit2");
            case "inf_grass" -> List.of("inf_grass/exit");
            case "level324" -> List.of("level324/gas_station");
            default -> throw new AssertionError(level.getLevelId());
        };
        if (!manager.used.containsAll(required)) throw new AssertionError("未生成入口或出口 " + required);
        if (manager.used.contains("level1/stairwell324_1")) throw new AssertionError("隐藏入口意外启用");
        System.out.printf("%s 通过 %d 份区域布局检查，使用 %d 种模板。%n", level.getLevelId(), count, manager.used.size());
        return count;
    }

    private static List<RoomLayout.Room> plan(BackroomsChunkGenerator generator, Templates manager,
                                               BackroomsLevel level, int x, int z) {
        RoomLayout layout = new RoomLayout(manager, level, SEED, x, z);
        generator.plan(layout, x, z, SEED, 300);
        return layout.finish();
    }

    private static void checkGrid(BackroomsLevel level, List<RoomLayout.Room> rooms, int x, int z) {
        for (var room : rooms) {
            var box = room.bounds();
            if (box.getMinX() < x - 32 || box.getMaxX() >= x + 48 || box.getMinZ() < z - 32 || box.getMaxZ() >= z + 48) {
                throw new AssertionError("房间越过区域边界 " + box + " " + x + "/" + z);
            }
        }
        for (int px = x - 32; px < x + 48; px += 8) {
            for (int pz = z - 32; pz < z + 48; pz += 8) {
                boolean covered = false;
                for (var room : rooms) {
                    if (room.bounds().intersectsXZ(px, pz, px, pz)) {
                        covered = true;
                        break;
                    }
                }
                if (!covered) throw new AssertionError("网格未被模板覆盖 " + level.getLevelId() + " " + px + "/" + pz);
            }
        }
    }

    private static void checkSpawn(BackroomsLevel level, Map<BlockPos, BlockState> entrance) {
        Vec3d feet = level.getSpawnPos();
        // 玩家宽 0.6 格，整数坐标处需要同时检查相邻方块，不能只查中心点。
        for (double x : new double[]{feet.x - 0.3, feet.x + 0.3}) {
            for (double z : new double[]{feet.z - 0.3, feet.z + 0.3}) {
                var pos = BlockPos.ofFloored(x, feet.y, z);
                var air = Blocks.AIR.getDefaultState();
                // 草地由 populateNoise 铺设，模板测试只验证其上方没有障碍物。
                if (level != BackroomsLevels.INFINITE_FIELD_BACKROOMS_LEVEL && entrance.getOrDefault(pos.down(), air).isAir()) {
                    throw new AssertionError(level.getLevelId() + " 出生点脚下悬空 " + pos);
                }
                if (!entrance.getOrDefault(pos, air).isAir() || !entrance.getOrDefault(pos.up(), air).isAir()) {
                    throw new AssertionError(level.getLevelId() + " 出生点与模板相交 " + pos);
                }
            }
        }
        if (level == BackroomsLevels.POOLROOMS_BACKROOMS_LEVEL) {
            var dive = PoolroomsBackroomsLevel.DIVE_START;
            for (int x = -4; x < 4; x++) {
                for (int z = -4; z < 4; z++) {
                    var water = BlockPos.ofFloored(dive.x + x, 21, dive.z + z);
                    if (!entrance.getOrDefault(water, Blocks.AIR.getDefaultState()).isOf(Blocks.WATER)) {
                        throw new AssertionError("竖井下方水池缺水 " + water);
                    }
                }
            }
        }
    }

    // 只模拟方块写入边界。方块实体的读写、照明和碰撞仍需在真实世界中测试。
    static void checkPlacement(List<RoomLayout.Room> rooms, int x, int z, int size, Map<BlockPos, BlockState> entrance) {
        for (int dx = 0; dx < size; dx += 16) {
            for (int dz = 0; dz < size; dz += 16) {
                BlockBox box = new BlockBox(x + dx, -64, z + dz, x + dx + 15, 319, z + dz + 15);
                var world = (StructureWorldAccess) Proxy.newProxyInstance(CheckLayouts.class.getClassLoader(),
                        new Class<?>[]{StructureWorldAccess.class}, (proxy, method, args) -> {
                            if (method.getName().equals("getBlockEntity")) return null;
                            if (method.getName().equals("setBlockState")) {
                                if (!box.contains((BlockPos) args[0])) throw new AssertionError("区块外写入 " + args[0] + " " + box);
                                BlockPos pos = (BlockPos) args[0];
                                if (size == 16 || pos.getX() >= -1 && pos.getZ() >= -1 && pos.getY() <= 67) {
                                    entrance.put(pos.toImmutable(), (BlockState) args[1]);
                                }
                                checkedWrites++;
                                return true;
                            }
                            throw new AssertionError("模板读取了未模拟的世界数据 " + method);
                        });
                for (var room : rooms) room.place(world, box);
            }
        }
    }
}
