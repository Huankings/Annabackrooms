package annina.block.client.renderer;

import annina.block.custom.TinyFluorescentLightBlock;
import annina.block.entity.TinyFluorescentLightBlockEntity;
import annina.compat.modmenu.ConfigStuff;
import annina.render.RenderLayers;
import net.minecraft.block.enums.BlockFace;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

import static net.minecraft.util.math.Direction.WEST;

public class TinyFluorescentLightBlockEntityRenderer implements BlockEntityRenderer<TinyFluorescentLightBlockEntity> {


    public TinyFluorescentLightBlockEntityRenderer(BlockEntityRendererFactory.Context context){

    }


    @Override
    public void render(TinyFluorescentLightBlockEntity entity, float tickDelta, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, int overlay) {
        boolean blackout = entity.getCurrentState().get(TinyFluorescentLightBlock.BLACKOUT);
        boolean on = entity.getCurrentState().get(TinyFluorescentLightBlock.ON);

        // 扭曲角度由主渲染阶段统一设置，图层批量提交时再绑定着色器。
        if(blackout || !on) return;



        Matrix4f matrix4f = matrices.peek().getPositionMatrix();

        this.renderCube(entity, matrix4f, vertexConsumers.getBuffer(this.getLayer()));
    }

    private void renderCube(TinyFluorescentLightBlockEntity entity, Matrix4f matrix, VertexConsumer buffer) {
            renderFace(entity, matrix, buffer, 0.375f, 0.625f, 0.875f, 1, 0.625f, 0.625f, 0.625f, 0.625f, Direction.SOUTH);
            renderFace(entity, matrix, buffer, 0.375f, 0.625f, 1.0f, 0.875f, 0.375f, 0.375f, 0.375f, 0.375f, Direction.NORTH);
            renderFace(entity, matrix, buffer, 0.625f, 0.625f, 1.0f, 0.875f, 0.375f, 0.625f, 0.625f, 0.375f, Direction.EAST);
            renderFace(entity, matrix, buffer, 0.375f, 0.375f, 0.875f, 1.0f, 0.375f, 0.625f, 0.625f, 0.375f, WEST);
            renderFace(entity, matrix, buffer, 0.375f, 0.625f, 0.875f, 0.875f, 0.375f, 0.375f, 0.625f, 0.625f, Direction.DOWN);
            renderFace(entity, matrix, buffer, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.375f, 0.375f, 0.375f, Direction.UP);
    }

    private void renderFace(TinyFluorescentLightBlockEntity entity, Matrix4f matrix, VertexConsumer buffer, float x, float x2, float y, float y2, float z, float z2, float z3, float z4, Direction direction) {
            buffer.vertex(matrix, x, y, z);
            buffer.vertex(matrix, x2, y, z2);
            buffer.vertex(matrix, x2, y2, z3);
            buffer.vertex(matrix, x, y2, z4);
    }

    protected RenderLayer getLayer() {
        return RenderLayers.FLUORESCENT_LIGHT;
    }

    @Override
    public int getRenderDistance() {
        return (int) ConfigStuff.getLightRenderDistance();
    }
}
