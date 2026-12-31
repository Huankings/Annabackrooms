package annina.mixin;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.render.*;
import net.minecraft.client.render.chunk.ChunkBuilder;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(WorldRenderer.class)
public interface WorldRendererAccessor {

    @Invoker("renderLayer")
    void invokeRenderLayer(RenderLayer renderLayer, double cameraX, double cameraY, double cameraZ, Matrix4f view, Matrix4f projection);

    @Accessor("chunkRenderingDataPreparer")
    ChunkRenderingDataPreparer backrooms$getChunkRenderingDataPreparer();

    @Invoker("renderEntity")
    void invokeRenderEntity(Entity entity, double cameraX, double cameraY, double cameraZ, float tickDelta, MatrixStack matrices, VertexConsumerProvider vertexConsumers);

    @Accessor("builtChunks")
    ObjectArrayList<ChunkBuilder.BuiltChunk> backrooms$getBuiltChunks();

    @Accessor("entityRenderDispatcher")
    EntityRenderDispatcher getEntityRenderDispatcher();

    @Accessor("bufferBuilders")
    BufferBuilderStorage getBufferBuilders();
}
