package annina.init;

import annina.SPBRevamped;
import annina.block.SprintBlockSoundGroup;
import annina.block.custom.*;
import annina.block.custom.pipes.*;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.TransparentBlock;
import net.minecraft.block.SlabBlock;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class ModBlocks {

    public static final Block VOID_BLOCK = registerBlock("void_block",
            new Block(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).solid().noBlockBreakParticles()));

    //////Level 1 Stuff//////
    public static final Block WALL_BLOCK = registerBlock("wall_block",
            new WallBlock(AbstractBlock.Settings.copy(Blocks.OAK_PLANKS).hardness(-1f).solid().noBlockBreakParticles().sounds(SprintBlockSoundGroup.WALL)));

    public static final Block WALL_BLOCK_2 = registerBlock("wall_block_2",
            new WallBlock(AbstractBlock.Settings.copy(Blocks.OAK_PLANKS).hardness(-1f).solid().noBlockBreakParticles().sounds(SprintBlockSoundGroup.WALL)));


    public static final Block CARPET_BLOCK = registerBlock("carpet_block",
            new CarpetBlock(AbstractBlock.Settings.copy(Blocks.WHITE_WOOL).hardness(-1f).solid().noBlockBreakParticles().sounds(SprintBlockSoundGroup.CARPET)));

    public static final Block CEILING_TILE = registerBlock("ceiling_tile",
            new Block(AbstractBlock.Settings.copy(Blocks.OAK_PLANKS).hardness(-1f).solid().noBlockBreakParticles().sounds(SprintBlockSoundGroup.CEILING_TILE)));

    public static final Block GHOST_CEILING_TILE = registerBlock("ghost_ceiling_tile",
            new Block(AbstractBlock.Settings.copy(Blocks.OAK_PLANKS).hardness(-1f).solid().noBlockBreakParticles().noCollision()));


    public static final Block FLUORESCENT_LIGHT = registerBlock("fluorescent_light",
            new FluorescentLightBlock(AbstractBlock.Settings.copy(Blocks.GLASS).hardness(-1f).noBlockBreakParticles()));


    public static final Block WALL_ARROW_1 = registerBlock("arrow1",
            new WallText(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().noCollision().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block WALL_ARROW_2 = registerBlock("arrow2",
            new WallText(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().noCollision().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block WALL_ARROW_3 = registerBlock("arrow3",
            new WallText(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().noCollision().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block WALL_ARROW_4 = registerBlock("arrow4",
            new WallText(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().noCollision().sounds(SprintBlockSoundGroup.SILENT)));


    public static final Block WALL_SMALL_1 = registerBlock("wall_small_1",
            new WallText(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().noCollision().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block WALL_SMALL_2 = registerBlock("wall_small_2",
            new WallText(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().noCollision().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block WALL_DRAWING_DOOR = registerBlock("wall_drawing_door",
            new WallText(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().noCollision().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block WALL_DRAWING_WINDOW = registerBlock("wall_drawing_window",
            new WallText(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().noCollision().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block drawingMarker = registerBlock("drawing_marker",
            new DrawingMarker(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles()));


    public static final Block RUG_1 = registerBlock("rug1",
            new Rug(AbstractBlock.Settings.copy(Blocks.WHITE_WOOL).hardness(-1f).noBlockBreakParticles().nonOpaque().noCollision().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block RUG_2 = registerBlock("rug2",
            new Rug(AbstractBlock.Settings.copy(Blocks.WHITE_WOOL).hardness(-1f).noBlockBreakParticles().nonOpaque().noCollision().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block CHAINFENCE = registerBlock("chain_fence",
            new ChainFence(AbstractBlock.Settings.copy(Blocks.IRON_BLOCK).hardness(-1f).noBlockBreakParticles()));

    public static final Block NEWSTAIRS = registerBlock("new_stairs",
            new NewStairs(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().sounds(SprintBlockSoundGroup.CONCRETE)));

    public static final Block BRICKS = registerBlock("bricks",
            new Block(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles()));



    //////Level 2 and 3 Stuff//////
    public static final Block THIN_FLUORESCENT_LIGHT = registerBlock("thin_fluorescent_light",
            new ThinFluorescentLightBlock(AbstractBlock.Settings.copy(Blocks.GLASS).hardness(-1f).noBlockBreakParticles()));

    public static final Block EMERGENCY_LIGHT = registerBlock("emergency_light",
            new EmergencyLightBlock(AbstractBlock.Settings.copy(Blocks.GLASS).hardness(-1f).noBlockBreakParticles()));

    public static final Block BOTTOM_TRIM = registerBlock("bottom_trim",
            new BottomTrim(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noCollision().nonOpaque().noBlockBreakParticles().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block CONCRETE_BLOCK_1 = registerBlock("concrete1",
            new Block(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).solid().noBlockBreakParticles()));

    public static final Block CONCRETE_BLOCK_2 = registerBlock("concrete2",
            new Block(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).solid().noBlockBreakParticles()));

    public static final Block CONCRETE_BLOCK_5 = registerBlock("concrete5",
            new Block(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).solid().noBlockBreakParticles()));

    public static final Block CONCRETE_BLOCK_6 = registerBlock("concrete6",
            new Block(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).solid().noBlockBreakParticles().sounds(SprintBlockSoundGroup.CONCRETE)));

    public static final Block CONCRETE_BLOCK_7 = registerBlock("concrete7",
            new Block(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).solid().noBlockBreakParticles()));

    public static final Block CONCRETE_BLOCK_9 = registerBlock("concrete9",
            new Block(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).solid().noBlockBreakParticles()));

    public static final Block CONCRETE_BLOCK_9_SLAB = registerBlock("concrete9slab",
            new SlabBlock(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).solid().noBlockBreakParticles()));

    public static final Block CONCRETE_BLOCK_10 = registerBlock("concrete10",
            new Block(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).solid().noBlockBreakParticles()));

    public static final Block CONCRETE_BLOCK_11 = registerBlock("concrete11",
            new Block(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).solid().noBlockBreakParticles()));

    public static final Block CONCRETE_BLOCK_12 = registerBlock("concrete12",
            new Block(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).solid().noBlockBreakParticles()));


    public static final Block THIN_PIPE = registerBlock("thin_pipe",
            new ThinPipe(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().noCollision().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block THIN_PIPE_CORNER = registerBlock("thin_pipe_corner",
            new ThinPipeCorner(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().noCollision().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block PIPE = registerBlock("pipe",
            new Pipe(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block PIPE_MIDDLE = registerBlock("pipe_middle",
            new Pipe(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block PIPE_CORNER = registerBlock("pipe_corner",
            new PipeCorner(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block BIG_PIPE = registerBlock("big_pipe",
            new Pipe(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block BIG_PIPE_MIDDLE = registerBlock("big_pipe_middle",
            new Pipe(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block SMALL_PIPE_SET = registerBlock("small_pipe_set",
            new SmallPipeSet(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().noCollision().sounds(SprintBlockSoundGroup.SILENT)));


    public static final Block WALL_TEXT_1 = registerBlock("wall_text_1",
            new WallText(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().noCollision().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block WALL_TEXT_2 = registerBlock("wall_text_2",
            new WallText(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().noCollision().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block WALL_TEXT_3 = registerBlock("wall_text_3",
            new WallText(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().noCollision().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block WALL_TEXT_4 = registerBlock("wall_text_4",
            new WallText(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().noCollision().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block WALL_TEXT_5 = registerBlock("wall_text_5",
            new WallText(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().noCollision().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block WALL_TEXT_6 = registerBlock("wall_text_6",
            new WallText(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().noCollision().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block WALL_TEXT_7 = registerBlock("wall_text_7",
            new WallText(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().noCollision().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block WALL_TEXT_8 = registerBlock("wall_text_8",
            new WallText(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().noCollision().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block WALL_TEXT_99 = registerBlock("wall_text_99",
            new WallText(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().noCollision().sounds(SprintBlockSoundGroup.SILENT)));


    public static final Block WOODEN_CRATE = registerBlock("wooden_crate",
            new WoodenCrate(AbstractBlock.Settings.copy(Blocks.OAK_PLANKS).hardness(-1f).solid().noBlockBreakParticles()));



    //////Poolrooms Stuff//////
    public static final Block POOLROOMS_SKY_BLOCK = registerBlock("pool_sky",
            new TransparentBlock(AbstractBlock.Settings.copy(Blocks.GLASS).hardness(-1f).noBlockBreakParticles().sounds(SprintBlockSoundGroup.SILENT)));

    public static final Block POOL_TILES = registerBlock("pool_tiles",
            new Block(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).solid().noBlockBreakParticles().sounds(SprintBlockSoundGroup.CONCRETE)));

    public static final Block POOL_TILE_WALL = registerBlock("pool_tile_wall",
            new PoolTileWall(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).solid().noBlockBreakParticles()));

    public static final Block POOL_TILE_SLOPE = registerBlock("slope",
            new PoolTileSlopeBlock(AbstractBlock.Settings.copy(Blocks.STONE).hardness(-1f).noBlockBreakParticles().nonOpaque().sounds(SprintBlockSoundGroup.CONCRETE)));

    public static final Block CEILINGLIGHT = registerBlock("ceiling_light",
            new CeilingLight(AbstractBlock.Settings.copy(Blocks.GLASS).hardness(-1f).noBlockBreakParticles()));


    ///////Infinite Fields Stuff//////
    public static final Block POWER_POLE_TOP = registerBlock("power_pole_top",
            new UtilityPole(AbstractBlock.Settings.copy(Blocks.OAK_PLANKS).hardness(-1f).noBlockBreakParticles(), 5));

    public static final Block POWER_POLE = registerBlock("power_pole",
            new UtilityPole(AbstractBlock.Settings.copy(Blocks.OAK_PLANKS).hardness(-1f).noBlockBreakParticles(), 5));

    public static final Block DIRT = registerBlock("dirt",
            new Block(AbstractBlock.Settings.copy(Blocks.GRASS_BLOCK).hardness(-1f).noBlockBreakParticles().sounds(SprintBlockSoundGroup.GRASS2)));


    ///////Level 324 Stuff//////
    public static final Block ROAD = registerBlock("road",
            new Block(AbstractBlock.Settings.copy(ModBlocks.CONCRETE_BLOCK_11).hardness(-1f).noBlockBreakParticles().sounds(SprintBlockSoundGroup.CONCRETE)));

    public static final Block RED_DIRT = registerBlock("red_dirt",
            new Block(AbstractBlock.Settings.copy(Blocks.GRASS_BLOCK).hardness(-1f).noBlockBreakParticles().sounds(SprintBlockSoundGroup.GRASS2)));

    public static final Block PLASTIC = registerBlock("plastic",
            new Block(AbstractBlock.Settings.copy(ModBlocks.CONCRETE_BLOCK_9).hardness(-1f).noBlockBreakParticles().sounds(SprintBlockSoundGroup.SHROOMLIGHT)));

    public static final Block NONE_REFLECTIVE_PLASTIC = registerBlock("none_reflective_plastic",
            new Block(AbstractBlock.Settings.copy(ModBlocks.CONCRETE_BLOCK_9).hardness(-1f).noBlockBreakParticles().sounds(SprintBlockSoundGroup.SHROOMLIGHT)));

    public static final Block RED_METAL_CASING = registerBlock("red_metal_casing",
            new RedMetalCasingBlock(AbstractBlock.Settings.copy(ModBlocks.CONCRETE_BLOCK_9).hardness(-1f).noBlockBreakParticles().sounds(SprintBlockSoundGroup.METAL)));

    public static final Block PILLAR = registerBlock("pillar",
            new PillarBlock(AbstractBlock.Settings.copy(ModBlocks.CONCRETE_BLOCK_9).hardness(-1f).noBlockBreakParticles().sounds(SprintBlockSoundGroup.SHROOMLIGHT)));

    public static final Block POLE = registerBlock("pole",
            new UtilityPole(AbstractBlock.Settings.copy(ModBlocks.CONCRETE_BLOCK_9).hardness(-1f).noBlockBreakParticles().sounds(SprintBlockSoundGroup.SHROOMLIGHT), 6));

    public static final Block LAMP = registerBlock("lamp",
            new LampBlock(AbstractBlock.Settings.copy(ModBlocks.CONCRETE_BLOCK_9).hardness(-1f).noBlockBreakParticles().sounds(SprintBlockSoundGroup.METAL)));

    public static final Block WINDOW = registerBlock("window",
            new WindowBlock(AbstractBlock.Settings.copy(Blocks.GLASS).hardness(-1f).noBlockBreakParticles().sounds(SprintBlockSoundGroup.GLASS)));

    public static final Block TINY_FLUORESCENT_LIGHT = registerBlock("tiny_fluorescent_light",
            new TinyFluorescentLightBlock(AbstractBlock.Settings.copy(Blocks.GLASS).hardness(-1f).noBlockBreakParticles()));

    public static final Block FLOOR_TILING = registerBlock("floor_tiling",
            new Block(AbstractBlock.Settings.copy(ModBlocks.CONCRETE_BLOCK_11).hardness(-1f).noBlockBreakParticles().sounds(SprintBlockSoundGroup.CONCRETE)));

    public static final Block DOUBLE_SIDED_SHELF = registerBlock("double_sided_shelf",
            new DoubleSidedShelfBlock(AbstractBlock.Settings.copy(ModBlocks.CONCRETE_BLOCK_11).hardness(-1f).noBlockBreakParticles().sounds(SprintBlockSoundGroup.CONCRETE)));

    public static final Block ONE_SIDED_SHELF = registerBlock("one_sided_shelf",
            new ShelfBlock(AbstractBlock.Settings.copy(ModBlocks.CONCRETE_BLOCK_11).hardness(-1f).noBlockBreakParticles().sounds(SprintBlockSoundGroup.WOOD)));

    public static final Block PAVEMENT = registerBlock("pavement",
            new Block(AbstractBlock.Settings.copy(ModBlocks.CONCRETE_BLOCK_11).hardness(-1f).noBlockBreakParticles().sounds(SprintBlockSoundGroup.CONCRETE)));


    private static Block registerBlock(String name, Block block) {
        registerBlockItem(name, block);
        return Registry.register(Registries.BLOCK, Identifier.of(SPBRevamped.MOD_ID, name), block);
    }
    private static Item registerBlockItem(String name, Block block) {
        return Registry.register(Registries.ITEM, Identifier.of(SPBRevamped.MOD_ID, name),
                new BlockItem(block, new Item.Settings()));
    }

    // 只归世界事件管理，既不注册方块物品，也不允许玩家把洪水带到别的维度。
    public static final Block CAVE_FLOOD = Registry.register(Registries.BLOCK,
            Identifier.of(SPBRevamped.MOD_ID, "cave_flood"), new annina.block.custom.FloodWaterBlock());

    public static void init() {
        InteriorBlocks.init();
    }

}
