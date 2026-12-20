package annina.world.generation.maze_generator;

import annina.world.generation.maze_generator.cells.MazeCell;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import annina.world.generation.RoomLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Stack;

public class Level1MazeGenerator extends MazeGenerator {
    int cols;
    int rows;
    int size;

    MazeCell[][] grid;
    MazeCell currentCell;
    Stack<MazeCell> cellStack = new Stack<>();

    int originX;
    int originY;

    String levelDirectory;

    public Level1MazeGenerator(int size, int rows, int cols, int originX, int originY, String levelDirectory) {
        this.size = size;
        this.rows = rows;
        this.cols = cols;
        this.grid = new MazeCell[rows][cols];

        this.originX = originX - 32;
        this.originY = originY - 32;

        this.levelDirectory = levelDirectory;
    }

    @Override
    public void setup(RoomLayout world, boolean sky, boolean megaRooms, boolean spawnRandomRooms) {
        BlockPos.Mutable mutable = new BlockPos.Mutable();

        if(spawnRandomRooms) {
            this.spawnRandomRooms(world, this.originX, this.originY);
        }

        for (int y = 0; y < this.rows; y++) {
            for (int x = 0; x < this.cols; x++) {
                BlockState blockState1 = world.getBlockState(mutable.set(x + ((this.size - 1) * x) + this.originX, 20, y + ((this.size - 1) * y) + this.originY));
                BlockState blockState2 = world.getBlockState(mutable.set(x + ((this.size - 1) * x) + this.originX, 26, y + ((this.size - 1) * y) + this.originY));

                if(this.isAirOrNull(blockState1) && this.isAirOrNull(blockState2)) {
                    grid[x][y] = new MazeCell(y + ((this.size - 1) * y) + this.originY, x + ((this.size - 1) * x) + this.originX, this.size, y, x);
                }
            }
        }

        // 入口格可能被大房间占据。对所有尚未访问的连通区域各自执行回溯。
        for (MazeCell[] row : grid) {
            for (MazeCell start : row) {
                if (start == null || start.isVisited()) continue;
                start.setVisited(true);
                cellStack.push(start);
                while (!cellStack.isEmpty()) {
                    currentCell = cellStack.peek();
                    MazeCell next = checkNeighbors(grid, currentCell.getGridPosY(), currentCell.getGridPosX(), world);
                    if (next == null) {
                        cellStack.pop();
                    } else {
                        next.setVisited(true);
                        removeWalls(currentCell, next, world);
                        cellStack.push(next);
                    }
                }
            }
        }

        for(int i = 0; i < this.cols; i += 2) {
            MazeCell cell = this.grid[i][0];
            if(cell != null) {
                cell.removeSouthWall();
            }
        }

        for(int i = 1; i < this.cols; i += 2) {
            MazeCell cell = this.grid[this.cols - 1][i];
            if(cell != null) {
                cell.removeWestWall();
            }
        }

        for(int i = this.cols - 2; i >= 0; i -= 2) {
            MazeCell cell = this.grid[i][this.cols - 1];
            if(cell != null) {
                cell.removeNorthWall();
            }
        }

        for(int i = this.cols - 1; i >= 0; i -= 2) {
            MazeCell cell = this.grid[0][i];
            if(cell != null) {
                cell.removeEastWall();
            }
        }

        for (MazeCell[] cell : grid){
            for(MazeCell cells: cell){
                if(cells != null) {
                    cells.drawWalls(world, this.levelDirectory);
                }
            }
        }




    }



    public MazeCell checkNeighbors(MazeCell[][] grid, int y, int x, RoomLayout world){
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        MazeCell North = null;
        MazeCell West = null;
        MazeCell South = null;
        MazeCell East = null;

        List<MazeCell> neighbors = new ArrayList<>();


        if (y + 1 < this.rows) North = grid[x][y + 1];
        if (x + 1 < this.cols) West = grid[x + 1][y];
        if(y - 1 >= 0) South = grid[x][y - 1];
        if(x - 1 >= 0) East = grid[x - 1][y];


        if (North != null && !North.isVisited()) {
            neighbors.add(North);
        }
        if (West != null && !West.isVisited()) {
            neighbors.add(West);
        }
        if (South != null && !South.isVisited()) {
            neighbors.add(South);
        }
        if (East != null && !East.isVisited()) {
            neighbors.add(East);
        }

        if (world.getBlockState(mutable.set(currentCell.getWorldXPos(), 19, currentCell.getWorldYPos() + this.size)) == Blocks.LIME_WOOL.getDefaultState()) {
            currentCell.removeNorthWall();
        }
        if (world.getBlockState(mutable.set(currentCell.getWorldXPos(), 19, currentCell.getWorldYPos() - this.size)) == Blocks.LIME_WOOL.getDefaultState()) {
            currentCell.removeSouthWall();
        }
        if (world.getBlockState(mutable.set(currentCell.getWorldXPos() + this.size, 19, currentCell.getWorldYPos())) == Blocks.LIME_WOOL.getDefaultState()) {
            currentCell.removeWestWall();
        }
        if (world.getBlockState(mutable.set(currentCell.getWorldXPos() - this.size, 19, currentCell.getWorldYPos())) == Blocks.LIME_WOOL.getDefaultState() ||
                world.getBlockState(mutable.set(currentCell.getWorldXPos() - this.size, 26, currentCell.getWorldYPos())) == Blocks.YELLOW_WOOL.getDefaultState()) {
            currentCell.removeEastWall();
        }

        if (!neighbors.isEmpty()) {
            Random random = world.random();
            int r = random.nextBetween(0, neighbors.size() - 1);
            return neighbors.get(r);
        }
        else{
            return null;
        }
    }

    public void removeWalls(MazeCell currentCell, MazeCell neighbor, RoomLayout world) {
        if (currentCell.getGridPosX() - neighbor.getGridPosX() != 0) {
            int x = currentCell.getGridPosX() - neighbor.getGridPosX();

            if (x > 0) {
                currentCell.removeEastWall();
                neighbor.removeWestWall();
            } else {
                currentCell.removeWestWall();
                neighbor.removeEastWall();
            }
        }

        if (currentCell.getGridPosY() - neighbor.getGridPosY() != 0) {
            int y = currentCell.getGridPosY() - neighbor.getGridPosY();

            if (y > 0) {
                currentCell.removeSouthWall();
                neighbor.removeNorthWall();
            } else {
                currentCell.removeNorthWall();
                neighbor.removeSouthWall();
            }
        }
    }

    public void spawnRandomRooms(RoomLayout world, int x, int z) {
        Random random = world.random();
        String name = random.nextBetween(0, 8) == 0 ? "level1/storage" : "level1/pillars";
        int startX = x + random.nextBetween(1, 6) * size;
        int startZ = z + random.nextBetween(1, 6) * size;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int dx = 0; dx < 3; dx++) {
            for (int dz = 0; dz < 3; dz++) {
                pos.set(startX + dx * size, 20, startZ + dz * size);
                if (!world.getBlockState(pos).isAir() || world.getBlockState(pos.up(6)).isOf(Blocks.YELLOW_WOOL)) return;
            }
        }
        world.reserve(name, startX, 19, startZ);
    }
}
