package annina.world.generation;

import annina.SPBRevamped;
import annina.world.levels.BackroomsLevel;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.structure.StructureLiquidSettings;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.structure.StructureTemplateManager;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.world.StructureWorldAccess;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 区域布局在内存中组装，不读取周围区块。布局完成后，工作线程只写自己负责的区块。 */
public final class RoomLayout {
    private final StructureTemplateManager templates;
    private final BackroomsLevel level;
    private final Random random;
    private final List<Room> rooms = new ArrayList<>();
    private final Map<Long, BlockState> markers = new HashMap<>();

    public RoomLayout(StructureTemplateManager templates, BackroomsLevel level, long seed, int x, int z) {
        this.templates = templates;
        this.level = level;
        this.random = new CheckedRandom.Splitter(seed).split(x, 0, z);
    }

    public Random random() {
        return random;
    }

    public BackroomsLevel.RoomCount roomCount() {
        return level.getRoomCount().orElseThrow();
    }

    public List<Room> finish() {
        return List.copyOf(rooms);
    }

    public BlockState getBlockState(BlockPos pos) {
        return markers.getOrDefault(pos.asLong(), Blocks.AIR.getDefaultState());
    }

    public void reserve(String name, int x, int y, int z) {
        reserve(name, x, y, z, BlockRotation.NONE);
    }

    public void reserve(String name, int x, int y, int z, BlockRotation rotation) {
        Room room = add(Identifier.of(SPBRevamped.MOD_ID, name), new BlockPos(x, y, z), rotation);
        // NBT 中的羊毛标记了大房间和楼梯的占位及开口。只采样迷宫网格会读取的点。
        StructurePlacementData data = new StructurePlacementData().setRotation(rotation);
        var palette = data.getRandomBlockInfos(room.template.blockInfoLists, room.origin);
        for (var info : palette.getAll()) {
            int height = y + info.pos().getY();
            if (height != 4 && height != 18 && height != 19 && height != 20 && height != 26) continue;
            BlockPos offset = StructureTemplate.transform(data, info.pos());
            int px = x + offset.getX();
            int pz = z + offset.getZ();
            if ((px & 7) == 0 && (pz & 7) == 0) {
                markers.put(BlockPos.asLong(px, height, pz), info.state());
            }
        }
    }

    public Room add(String name, int x, int y, int z) {
        return add(Identifier.of(SPBRevamped.MOD_ID, name), new BlockPos(x, y, z), BlockRotation.NONE);
    }

    public Room add(Identifier id, BlockPos pos, BlockRotation rotation) {
        StructureTemplate template = templates.getTemplate(id).orElseThrow(() ->
                new IllegalStateException("未找到后室结构模板 " + id));
        BlockBox bounds = template.calculateBoundingBox(new StructurePlacementData().setRotation(rotation), pos);
        Room room = new Room(template, pos.toImmutable(), rotation, bounds, random.nextLong());
        rooms.add(room);
        return room;
    }

    public record Room(StructureTemplate template, BlockPos origin, BlockRotation rotation, BlockBox bounds, long seed) {
        public void place(StructureWorldAccess world, BlockBox chunkBox) {
            if (!bounds.intersects(chunkBox)) return;
            // 1.21.1 FEATURES 对区域的写入范围有限。每次独立构造参数与随机数，不共享可变生成状态。
            StructurePlacementData data = new StructurePlacementData()
                    .setRotation(rotation).setIgnoreEntities(true).setUpdateNeighbors(true)
                    .setLiquidSettings(StructureLiquidSettings.IGNORE_WATERLOGGING)
                    .setBoundingBox(chunkBox);
            template.place(world, origin, origin, data, Random.create(seed ^ chunkBox.getMinX() * 31L ^ chunkBox.getMinZ()),
                    Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
        }
    }
}
