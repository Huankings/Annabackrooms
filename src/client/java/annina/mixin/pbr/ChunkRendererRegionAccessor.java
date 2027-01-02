package annina.mixin.pbr;

import net.minecraft.client.render.chunk.ChunkRendererRegion;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 建网线程只读取任务所属世界的维度键，避免切层后从客户端单例取到另一个世界。 */
@Mixin(ChunkRendererRegion.class)
public interface ChunkRendererRegionAccessor {
    @Accessor("world")
    World annina$getRegionWorld();
}
