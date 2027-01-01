package annina.world.levels.custom;

import annina.init.BackroomsLevels;
import annina.world.levels.BackroomsLevel;
import com.mojang.serialization.MapCodec;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.gen.chunk.ChunkGenerator;

/**
 * 深层环境只共用入场规则。地形、氧气及黑暗中的导航都由各自的维度判定，
 * 不在静态层级实例中保存玩家或服务器引用，防止连续打开不同存档时相互污染。
 */
public final class DeepLevel extends BackroomsLevel {
    public DeepLevel(RegistryKey<World> world, MapCodec<? extends ChunkGenerator> codec, Vec3d entry) {
        super(world.getValue().getPath(), codec, entry, world);
    }

    private boolean dark() { return getWorldKey() == BackroomsLevels.LEVEL6_WORLD_KEY; }

    @Override public BoolTextPair allowsTorch() {
        return dark() ? new BoolTextPair(false, Text.translatable("spb-revamped.deep.lost_light")) : super.allowsTorch();
    }

    @Override public boolean rendersSky() { return false; }
    @Override public boolean rendersClouds() { return false; }
    @Override public boolean hasVanillaLighting() { return !dark(); }
    @Override public int nextEventDelay() { return 1800; }
    @Override public void readFromNbt(NbtCompound tag) {}
    @Override public void writeToNbt(NbtCompound tag) {}
    @Override public void transitionOut(CrossDimensionTeleport transfer) {}

    @Override public void transitionIn(CrossDimensionTeleport transfer) {
        if (dark()) transfer.playerComponent().setFlashLightOn(false);
        transfer.playerComponent().player.sendMessage(Text.translatable("spb-revamped.arrived." + getLevelId()), true);
    }
}
