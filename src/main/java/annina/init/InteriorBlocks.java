package annina.init;

import annina.SPBRevamped;
import annina.block.custom.FixtureBlock;
import annina.block.custom.InteriorLampBlock;
import com.google.gson.Gson;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * 三个室内层共用的建筑材料表。尺寸与碰撞框来自同一批 Blockbench 导出数据，单位为 1/16 格。
 * 放在公共类路径，服务端和客户端在注册表冻结前按同一顺序读取一次。
 * 此处只声明数值，不读取 PNG、渲染层或客户端资源包。重载资源不能改变已存档的方块状态。
 */
public final class InteriorBlocks {
    private InteriorBlocks() {}

    public enum Kind {
        DECOR, LAMP, BELT, CABLE, SLUDGE, SANCTUM, STAIRS, SUITE, PHONE, MAHJONG,
        WINDOW, FURNACE, STEAM, NEST, COOLER, FOUNTAIN, VENDING,
        TO_PIPES, TO_STATION, TO_OFFICE, TO_HOTEL, TO_DARK, TO_SEA, TO_CAVE,
        SWITCH_PLATE, DIVING_KIT, CAMP_KIT, RADIO, CLIMB, LINE, DROWNED, VENT_BUBBLE,
        SPIKES, XENON_VEIN, MARKER;

        public boolean submerged() {
            // 导线和遗骨要保留海水，不能让玩家在一段细绳里凭空换气。
            return this == LINE || this == DROWNED || this == VENT_BUBBLE || this == TO_CAVE || this == CLIMB;
        }

        public boolean interactive() {
            return this == SWITCH_PLATE || this == DIVING_KIT || this == CAMP_KIT || this == RADIO
                    || this == XENON_VEIN || this == MARKER;
        }

        public boolean isExit() {
            return this == TO_PIPES || this == TO_STATION || this == TO_OFFICE || this == TO_HOTEL
                    || this == TO_DARK || this == TO_SEA || this == TO_CAVE;
        }

        public boolean isSupply() {
            return this == COOLER || this == FOUNTAIN || this == VENDING;
        }
    }

    public record Surface(String sound, int resolution, float zoom, float depth) {}
    public record Fixture(String kind, int width, int height, int depth, String sound, int light,
                          boolean passable, List<Double> bounds, List<Integer> empty) {
        public Kind behavior() {
            return Kind.valueOf(kind.toUpperCase(Locale.ROOT));
        }

        public int size() {
            return width * height * depth;
        }

        public boolean present(int part) {
            return part >= 0 && part < size() && (empty == null || !empty.contains(part));
        }
    }

    private record Catalogue(Map<String, Surface> surfaces, Map<String, Fixture> fixtures) {}
    private static final Map<Block, Surface> materials = new LinkedHashMap<>();
    private static final Map<String, FixtureBlock> fittings = new LinkedHashMap<>();
    private static final Map<String, Block> byName = new LinkedHashMap<>();
    public static Block surface(String id) {
        return Objects.requireNonNull(byName.get(id), id);
    }

    public static Block hotelRunner;
    public static Block boilerFloor;
    private static final List<Block> all = new ArrayList<>();

    public static Map<Block, Surface> surfaces() {
        return Collections.unmodifiableMap(materials);
    }

    public static Collection<FixtureBlock> fixtures() {
        return Collections.unmodifiableCollection(fittings.values());
    }

    public static FixtureBlock fixture(String id) {
        return Objects.requireNonNull(fittings.get(id), id);
    }

    public static List<Block> blocks() {
        return Collections.unmodifiableList(all);
    }

    public static Block[] lamps() {
        return fittings.values().stream().filter(InteriorLampBlock.class::isInstance).toArray(Block[]::new);
    }

    private static void register(String name, Block block) {
        var id = Identifier.of(SPBRevamped.MOD_ID, name);
        Registry.register(Registries.BLOCK, id, block);
        Registry.register(Registries.ITEM, id, new BlockItem(block, new Item.Settings()));
        all.add(block);
    }

    private static AbstractBlock.Settings settings(String sound) {
        var group = switch (sound) {
            case "wood" -> BlockSoundGroup.WOOD;
            case "stone" -> BlockSoundGroup.STONE;
            case "metal" -> BlockSoundGroup.METAL;
            case "wool" -> BlockSoundGroup.WOOL;
            case "glass" -> BlockSoundGroup.GLASS;
            default -> throw new IllegalArgumentException("未定义的室内声音材质 " + sound);
        };
        // 和原版后室墙体一致，生存模式无法拆走出口、用爆炸拆墙或绕开机关挖穿地板。
        return AbstractBlock.Settings.copy(Blocks.STONE).strength(-1, 3600000).sounds(group).noBlockBreakParticles();
    }

    static void init() {
        if (!all.isEmpty()) return;
        // 分文件追加登记，避免插入旧清单改变已存在的方块顺序。两张表共享同一个命名空间。
        load("interiors");
        load("deep");
    }

    private static void load(String collection) {
        Catalogue catalogue;
        try (var input = InteriorBlocks.class.getResourceAsStream("/annina/" + collection + ".json")) {
            if (input == null) throw new IllegalStateException("缺少建筑清单 " + collection);
            catalogue = new Gson().fromJson(new InputStreamReader(input, StandardCharsets.UTF_8), Catalogue.class);
        } catch (java.io.IOException error) {
            throw new IllegalStateException("无法读取室内方块清单", error);
        }
        catalogue.surfaces.forEach((id, spec) -> {
            // 地毯宽两格，轴向随结构一起旋转，避免横向走廊把金边铺在路中间。
            Block block;
            if (id.equals("hotel_runner")) {
                block = new net.minecraft.block.PillarBlock(settings(spec.sound));
                hotelRunner = block;
            } else {
                block = new Block(settings(spec.sound));
            }
            register(id, block);
            if (id.equals("boiler_quarry")) boilerFloor = block;
            materials.put(block, spec);
            byName.put(id, block);
        });
        catalogue.fixtures.forEach((id, spec) -> {
            if (spec.bounds.size() != 6 || spec.width < 1 || spec.height < 1 || spec.depth < 1
                    || !spec.present(0) || spec.light < 0 || spec.light > 15) {
                throw new IllegalArgumentException("室内模型尺寸或光照参数无效 " + id);
            }
            var settings = settings(spec.sound).nonOpaque().suffocates((s, w, p) -> false)
                    .blockVision((s, w, p) -> false).luminance(s -> spec.behavior() == Kind.LAMP
                            && !s.get(InteriorLampBlock.LIT) ? 0 : spec.light);
            var block = FixtureBlock.create(settings, spec);
            register(id, block);
            fittings.put(id, block);
        });
    }
}
