package annina.world.generation.maze_generator;

import annina.world.generation.maze_generator.cells.MazeCell;
import net.minecraft.block.BlockState;
import annina.world.generation.RoomLayout;

public abstract class MazeGenerator {
    public abstract void setup(RoomLayout world, boolean sky, boolean megaRooms, boolean spawnRandomRooms);

    public abstract void removeWalls(MazeCell currentCell, MazeCell neighbor, RoomLayout world);

    protected boolean isAirOrNull(BlockState blockState) {
        return blockState == null || blockState.isAir();  // Might fix some people randomly crashing bc of null cells
    }
}
