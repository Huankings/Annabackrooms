package annina.block.entity;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import java.util.function.Consumer;

/** 只传递通用对象。客户端注册光源，独立服无需加载显卡和声音类。 */
public final class LightHooks {
    public interface Tick {
        void update(World world, BlockPos pos, BlockState state, BlockEntity lamp);
    }
    public static Tick tick = (world, pos, state, lamp) -> {};
    public static Consumer<BlockEntity> remove = lamp -> {};
    private LightHooks() {}
}
