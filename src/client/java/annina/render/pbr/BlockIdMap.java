package annina.render.pbr;

import annina.SPBRevamped;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.block.Block;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.registry.Registries;

import java.util.ArrayList;
import java.util.List;

/**
 * In case I need a certain block to be bound to a certain ID. Kinda like how iris does it.<br>
 * Also keeps me from making a new render layer every time I need to access only a specific block. <br>
 * Lets me easily access certain blocks when running the shaders.
 */
public class BlockIdMap {
    private static volatile Object2IntMap<Block> BlockIDs = new Object2IntOpenHashMap<>();
    private static List<BlockIDCallback> BlockIDCallbacks = new ArrayList<>();
    public static volatile boolean init = false;
    private static int numOfBlocks;

    public static void init() {
        Object2IntMap<Block> updated = new Object2IntOpenHashMap<>();
        numOfBlocks = 0;

        //For every block, assign an ID
        for(Block block : Registries.BLOCK){
            RenderLayer renderLayer = RenderLayers.getBlockLayer(block.getDefaultState());
            if(renderLayer == RenderLayer.getSolid()){
                updated.put(block, 0);
            } else if(renderLayer == RenderLayer.getCutout()){
                updated.put(block, 1);
            } else if(renderLayer == RenderLayer.getCutoutMipped()){
                updated.put(block, 2);
            } else if(renderLayer == RenderLayer.getTranslucent()){
                updated.put(block, 3);
            }
            numOfBlocks++;
        }

        SPBRevamped.LOGGER.info("Loaded {} Default Block IDs", numOfBlocks);

        for (BlockIDCallback blockIDCallback : BlockIDCallbacks) {
            blockIDCallback.apply(updated);
        }
        BlockIDs = updated;
        init = true;
    }

    public static int getBlockID(Block block) {
        if (BlockIDs.isEmpty() || !init) {
            return -1;
        }

        return BlockIDs.getOrDefault(block, -1);
    }

    /**
     * Register a callback that will be called when the block IDs are initialized or updated.
     * Anything under 23 is already taken by either another modded block or a vanilla rendering layers <i>like the world border for example.</i>
     *
     * @param function The callback function to register.
     */
    public static void registerBlockID(BlockIDCallback function) {
        if (!BlockIDCallbacks.contains(function)) BlockIDCallbacks.add(function);
    }

    @FunctionalInterface
    public interface BlockIDCallback {
        void apply(Object2IntMap<Block> blockIDs);
    }
}
