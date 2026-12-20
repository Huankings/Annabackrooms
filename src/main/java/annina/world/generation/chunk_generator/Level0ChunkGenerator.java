package annina.world.generation.chunk_generator;

import annina.world.generation.RoomLayout;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import annina.SPBRevamped;
import annina.init.ModBlocks;
import annina.world.generation.maze_generator.Level0MazeGenerator;
import net.minecraft.block.Blocks;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.chunk.Chunk;

public final class Level0ChunkGenerator extends BackroomsChunkGenerator {
    public static final MapCodec<Level0ChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    BiomeSource.CODEC.fieldOf("biome_source").forGetter(generator -> generator.biomeSource)
            ).apply(instance, instance.stable(Level0ChunkGenerator::new)));

    public Level0ChunkGenerator(BiomeSource biomeSource) {
        super(biomeSource, annina.SPBRevamped.FINAL_MAZE_SIZE);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> getCodec() {
        return CODEC;
    }

    @Override
    protected void plan(RoomLayout layout, int x, int z, long seed, int radius) {
        boolean start = x == 0 && z == 0;
        int mega = start ? 1 : 0;
        if (!start && layout.random().nextBoolean()) {
            if (isMegaRoomCenter(x, z, seed)) mega = layout.random().nextBetween(1, 6);
        } else if (!start && canHaveExit(x, z, radius)) {
            layout.reserve("level0/stairwell_0", x + 15, 4, z + 15);
        }
        if (mega == 1 || mega == 2) {
            for (int dx : new int[]{-32, 0}) {
                for (int dz : new int[]{-32, 0}) {
                    layout.add("level0/megaroom" + mega, x + dx, 18, z + dz);
                }
            }
            return;
        }
        if (mega != 0) layout.reserve("level0/megaroom" + mega, x - 16, 18, z - 16);
        new Level0MazeGenerator(16, 5, 5, x, z, "level0").setup(layout, false, false, false);
    }

    // 对相邻区域的随机优先级做比较，避免检查尚未生成的邻区块，避免连续出现整片大厅。
    private static boolean isMegaRoomCenter(int x, int z, long seed) {
        long rank = new CheckedRandom.Splitter(seed).split(x, 1, z).nextLong();
        for (int dx = -80; dx <= 80; dx += 80) {
            for (int dz = -80; dz <= 80; dz += 80) {
                if (dx == 0 && dz == 0) continue;
                if (x + dx == 0 && z + dz == 0) return false;
                if (new CheckedRandom.Splitter(seed).split(x + dx, 0, z + dz).nextBoolean()
                        && new CheckedRandom.Splitter(seed).split(x + dx, 1, z + dz).nextLong() > rank) return false;
            }
        }
        return true;
    }

    @Override
    protected void finishChunk(StructureWorldAccess world, Chunk chunk, BlockBox bounds) {
        int x = chunk.getPos().getStartX();
        int z = chunk.getPos().getStartZ();
        if (x == 0 && z == 0) {
            for (int dx = 0; dx < 16; dx++) {
                for (int dz = 0; dz < 16; dz++) {
                    var tile = dx == 0 && dz == 0 ? ModBlocks.GHOST_CEILING_TILE : ModBlocks.CEILING_TILE;
                    world.setBlockState(new BlockPos(dx, 25, dz), tile.getDefaultState(), 16);
                }
            }
            return;
        }
        var templates = world.toServerWorld().getStructureTemplateManager();
        Random random = new CheckedRandom.Splitter(world.getSeed()).split(x, 25, z);
        for (int dx = 0; dx < 16; dx += 8) {
            for (int dz = 0; dz < 16; dz += 8) {
                BlockPos pos = new BlockPos(x + dx, 25, z + dz);
                if (world.getBlockState(pos.down(7)).isOf(Blocks.CYAN_WOOL) || !world.getBlockState(pos).isAir()) continue;
                String name = random.nextInt(5) == 0 ? "level0/roof2" : "level0/roof1";
                boolean rotate = random.nextBoolean();
                var data = new StructurePlacementData().setBoundingBox(bounds).setIgnoreEntities(true)
                        .setUpdateNeighbors(true).setRotation(rotate ? BlockRotation.CLOCKWISE_90 : BlockRotation.NONE);
                BlockPos origin = rotate ? pos.east(7) : pos;
                templates.getTemplate(Identifier.of(SPBRevamped.MOD_ID, name)).orElseThrow()
                        .place(world, origin, origin, data, random, 16);
            }
        }
    }
}
