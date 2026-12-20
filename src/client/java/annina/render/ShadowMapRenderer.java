package annina.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import annina.SPBRevamped;
import annina.mixin.WorldRendererAccessor;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.framebuffer.AdvancedFbo;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

public class ShadowMapRenderer {
    private static boolean renderingShadowMap;
    private static AdvancedFbo currentTarget;

    public static void bindShadowTarget() {
        if (currentTarget != null) currentTarget.bind(true);
    }


    public static void renderShadowMap(Camera camera, float tickDelta, World world) {
        draw(camera, world, tickDelta, false);
    }

    public static void renderLevel0ShadowMap(Camera camera, World world) {
        draw(camera, world, 0f, true);
    }

    private static void draw(Camera camera, World world, float tickDelta, boolean level0) {
        AdvancedFbo shadowMap = VeilRenderSystem.renderer().getFramebufferManager()
                .getFramebuffer(Identifier.of(SPBRevamped.MOD_ID, "shadowmap"));
        if (shadowMap == null || renderingShadowMap) return;

        MinecraftClient client = MinecraftClient.getInstance();
        WorldRendererAccessor accessor = (WorldRendererAccessor) client.worldRenderer;
        Vec3d pos = camera.getPos();
        MatrixStack shadow = level0 ? createShadowModelView(pos.x, pos.y, pos.z, true)
                : createShadowModelView(pos.x, pos.y, pos.z, world, true);
        Matrix4f view = shadow.peek().getPositionMatrix();
        Matrix4f projection = createProjMat();
        Matrix4f previousProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
        Frustum frustum = new Frustum(view, projection);
        frustum.setPosition(pos.x, pos.y, pos.z);
        // Veil 在这个阶段可能绑定了多个动态附件，必须还原之前的渲染目标。
        int drawTarget = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int readTarget = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int[] viewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        currentTarget = shadowMap;
        renderingShadowMap = true;
        try {
            shadowMap.bind(true);
            shadowMap.clear();
            RenderSystem.setProjectionMatrix(projection, VertexSorter.BY_Z);
            accessor.invokeApplyFrustum(frustum);
            if (level0) GL11.glEnable(GL30.GL_CLIP_DISTANCE0);
            for (RenderLayer layer : new RenderLayer[]{RenderLayer.getCutout(), RenderLayer.getCutoutMipped(), RenderLayer.getSolid()}) {
                accessor.invokeRenderLayer(layer, pos.x, pos.y, pos.z, view, projection);
            }
            if (!level0 && client.world != null) {
                VertexConsumerProvider.Immediate immediate = accessor.getBufferBuilders().getEntityVertexConsumers();
                for (Entity entity : client.world.getEntities()) {
                    if (accessor.getEntityRenderDispatcher().shouldRender(entity, frustum, pos.x, pos.y, pos.z)) {
                        accessor.invokeRenderEntity(entity, pos.x, pos.y, pos.z, tickDelta, shadow, immediate);
                    }
                }
                immediate.draw();
            }
        } finally {
            currentTarget = null;
            renderingShadowMap = false;
            if (level0) GL11.glDisable(GL30.GL_CLIP_DISTANCE0);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawTarget);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readTarget);
            RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            RenderSystem.setProjectionMatrix(previousProjection, VertexSorter.BY_DISTANCE);
            accessor.invokeApplyFrustum(accessor.getFrustum());
        }
    }

    /**
     The "do interval" bit was taken from the Iris Shadow Matrices class in order to keep the Shadows from flashing
     <a href="https://github.com/IrisShaders/Iris/blob/3fc94e8f41535feebce0bcb4235eff4a809f5eea/common/src/main/java/net/irisshaders/iris/shadows/ShadowMatrices.java">HERE</a>
     */
    public static MatrixStack createShadowModelView(double CameraX, double CameraY, double CameraZ, World world, boolean doInterval){
        MatrixStack shadowModelView = new MatrixStack();

        shadowModelView.peek().getNormalMatrix().identity();
        shadowModelView.peek().getPositionMatrix().identity();

        shadowModelView.peek().getPositionMatrix().translate(0.0f, 0.0f, -100.0f);
        rotateShadowModelView(shadowModelView.peek().getPositionMatrix(), world);

        if(doInterval) {
            float offsetX = (float) CameraX % 2.0f;
            float offsetY = (float) CameraY % 2.0f;
            float offsetZ = (float) CameraZ % 2.0f;

            float halfIntervalSize = 1.0f;

            offsetX -= halfIntervalSize;
            offsetY -= halfIntervalSize;
            offsetZ -= halfIntervalSize;
            shadowModelView.peek().getPositionMatrix().translate(offsetX, offsetY, offsetZ);
        }
        return shadowModelView;
    }

    public static MatrixStack createShadowModelView(double CameraX, double CameraY, double CameraZ, boolean doInterval){
        MatrixStack shadowModelView = new MatrixStack();

        shadowModelView.peek().getNormalMatrix().identity();
        shadowModelView.peek().getPositionMatrix().identity();

        shadowModelView.peek().getPositionMatrix().translate(0.0f, 0.0f, -100.0f);
        rotateShadowModelView(shadowModelView.peek().getPositionMatrix());

        if(doInterval) {
            float offsetX = (float) CameraX % 2.0f;
            float offsetY = (float) CameraY % 2.0f;
            float offsetZ = (float) CameraZ % 2.0f;

            float halfIntervalSize = 1.0f;

            offsetX -= halfIntervalSize;
            offsetY -= halfIntervalSize;
            offsetZ -= halfIntervalSize;
            shadowModelView.peek().getPositionMatrix().translate(offsetX, offsetY, offsetZ);
        }
        return shadowModelView;
    }

    public static void rotateShadowModelView(Matrix4f shadowModelView){
        shadowModelView.rotate(RotationAxis.POSITIVE_X.rotationDegrees(90f));
    }

    //Global Light Rotation
    public static void rotateShadowModelView(Matrix4f shadowModelView, World world){
        shadowModelView.rotate(RotationAxis.POSITIVE_X.rotationDegrees(PoolroomsDayCycle.getSunAngle()));
    }

    public static Matrix4f createProjMat(){
        return orthographicMatrix(160, 0.05f, 256.0f);
    }


    /**
     Also taken from Iris lol. Turns out their orthographic Matrix is better
     <a href="https://github.com/IrisShaders/Iris/blob/3fc94e8f41535feebce0bcb4235eff4a809f5eea/common/src/main/java/net/irisshaders/iris/shadows/ShadowMatrices.java">HERE</a>
     */
    public static Matrix4f orthographicMatrix(float halfPlaneLength, float nearPlane, float farPlane) {
        return new Matrix4f(
                1.0f / halfPlaneLength, 0f, 0f, 0f,
                0f, 1.0f / halfPlaneLength, 0f, 0f,
                0f, 0f, 2.0f / (nearPlane - farPlane), 0f,
                0f, 0f, -(farPlane + nearPlane) / (farPlane - nearPlane), 1f
        );
    }

    public static boolean isRenderingShadowMap() {
        return renderingShadowMap;
    }

}
