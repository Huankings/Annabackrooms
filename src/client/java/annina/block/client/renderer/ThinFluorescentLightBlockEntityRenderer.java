package annina.block.client.renderer;

import annina.SPBRevamped;
import annina.SPBRevampedClient;
import annina.block.custom.ThinFluorescentLightBlock;
import annina.block.entity.ThinFluorescentLightBlockEntity;
import annina.compat.modmenu.ConfigStuff;
import annina.render.RenderLayers;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.shader.program.ShaderProgram;
import net.minecraft.block.enums.BlockFace;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

import static net.minecraft.util.math.Direction.WEST;

public class ThinFluorescentLightBlockEntityRenderer implements BlockEntityRenderer<ThinFluorescentLightBlockEntity> {
    private static final Identifier SHADER = Identifier.of(SPBRevamped.MOD_ID, "light/fluorescent_light");


    public ThinFluorescentLightBlockEntityRenderer(BlockEntityRendererFactory.Context context){

    }


    @Override
    public void render(ThinFluorescentLightBlockEntity entity, float tickDelta, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, int overlay) {
        MinecraftClient client = MinecraftClient.getInstance();
        boolean blackout = entity.getCurrentState().get(ThinFluorescentLightBlock.BLACKOUT);
        boolean on = entity.getCurrentState().get(ThinFluorescentLightBlock.ON);

        ShaderProgram shader = VeilRenderSystem.setShader(SHADER);
        if(shader == null){
            return;
        }

        if(client.world != null) {
            shader.setFloat("warAngle", SPBRevampedClient.getWarpTimer(client.world));
        }

        //don't render if blackout is active
        if(blackout || !on) return;

        Direction facing = entity.getCurrentState().get(ThinFluorescentLightBlock.FACING);
        BlockFace wall = entity.getCurrentState().get(ThinFluorescentLightBlock.FACE);

        matrices.translate(0.5, 0.5, 0.5);
        if(wall == BlockFace.CEILING) {
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(facing.getOpposite().asRotation()));
        }
        if(wall == BlockFace.WALL){
            matrices.multiply(facing.getOpposite().getRotationQuaternion());
        }
        if(wall == BlockFace.FLOOR){
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(180));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(facing.asRotation()));
        }
        matrices.translate(-0.5, -0.5, -0.5);
        Matrix4f matrix4f = matrices.peek().getPositionMatrix();

        shader.bind();
        this.renderCube(entity, matrix4f, vertexConsumers.getBuffer(this.getLayer()));
        ShaderProgram.unbind();
    }

    private void renderCube(ThinFluorescentLightBlockEntity entity, Matrix4f matrix, VertexConsumer buffer) {
            renderFace(entity, matrix, buffer, 0.375f, 0.625f, 0.875f, 1.0f, 1.0f, 1.0f, 1.0f, 1.0f, Direction.SOUTH);
            renderFace(entity, matrix, buffer, 0.375f, 0.625f, 1.0f, 0.875f, 0.0f, 0.0f, 0.0f, 0.0f, Direction.NORTH);
            renderFace(entity, matrix, buffer, 0.625f, 0.625f, 1.0f, 0.875f, 0.0f, 1.0f, 1.0f, 0.0f, Direction.EAST);
            renderFace(entity, matrix, buffer, 0.375f, 0.375f, 0.875f, 1.0f, 0.0f, 1.0f, 1.0f, 0.0f, WEST);
            renderFace(entity, matrix, buffer, 0.375f, 0.625f, 0.875f, 0.875f, 0.0f, 0.0f, 1.0f, 1.0f, Direction.DOWN);
            renderFace(entity, matrix, buffer, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, Direction.UP);

    }

    private void renderFace(ThinFluorescentLightBlockEntity entity, Matrix4f matrix, VertexConsumer buffer, float f, float g, float h, float i, float j, float k, float l, float m, Direction direction) {
            buffer.vertex(matrix, f, h, j);
            buffer.vertex(matrix, g, h, k);
            buffer.vertex(matrix, g, i, l);
            buffer.vertex(matrix, f, i, m);
    }

    protected RenderLayer getLayer() {
        return RenderLayers.FLUORESCENT_LIGHT;
    }

    @Override
    public int getRenderDistance() {
        return (int) ConfigStuff.getLightRenderDistance();
    }
}
