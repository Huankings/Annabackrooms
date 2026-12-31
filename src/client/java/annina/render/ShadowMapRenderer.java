package annina.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import annina.SPBRevamped;
import annina.mixin.WorldRendererAccessor;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.framebuffer.AdvancedFbo;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.chunk.ChunkBuilder;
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
    private static final Identifier SHADOW_MAP = Identifier.of(SPBRevamped.MOD_ID, "shadowmap");
    private static boolean renderingShadowMap;
    private static AdvancedFbo currentTarget;

    // 只在渲染线程使用。临时列表在本次绘制结束时释放区段引用，缓存只保存已发布的网格数据。
    private static final ObjectArrayList<ChunkBuilder.BuiltChunk> shadowChunks = new ObjectArrayList<>();
    private static final ObjectArrayList<ChunkBuilder.BuiltChunk> mainChunks = new ObjectArrayList<>();
    private static final ObjectArrayList<ChunkBuilder.ChunkData> cachedMeshes = new ObjectArrayList<>();
    private static World cachedWorld;
    private static AdvancedFbo cachedTarget;
    private static Vec3d cachedPosition;
    private static boolean poolShadow;

    // 退出、换层、资源重载和停用时只丢弃引用，FBO 的所有权属于 Veil。
    public static void invalidate() {
        cachedWorld = null;
        cachedTarget = null;
        cachedPosition = null;
        cachedMeshes.clear();
        poolShadow = false;
    }

    public static boolean hasPoolShadow() {
        return poolShadow && cachedTarget != null && cachedWorld == MinecraftClient.getInstance().world
                && cachedTarget == VeilRenderSystem.renderer().getFramebufferManager().getFramebuffer(SHADOW_MAP);
    }

    public static boolean hasLevel0Shadow() {
        return !poolShadow && cachedTarget != null && cachedWorld == MinecraftClient.getInstance().world
                && cachedTarget == VeilRenderSystem.renderer().getFramebufferManager().getFramebuffer(SHADOW_MAP);
    }

    private static int interval(double coordinate) {
        // 与 createShadowModelView 的 (float) 坐标 % 2 对齐，负坐标也应向零截断。
        return (int) ((float) coordinate / 2.0f);
    }

    private static boolean canReuse(World world, AdvancedFbo target, Vec3d pos) {
        if (cachedTarget != target || cachedWorld != world || cachedPosition == null
                || interval(pos.x) != interval(cachedPosition.x)
                || interval(pos.y) != interval(cachedPosition.y)
                || interval(pos.z) != interval(cachedPosition.z)
                || cachedMeshes.size() != shadowChunks.size()) return false;

        // 区段对象会被原版循环复用。异步建网完成后 getData() 才会换成新对象，
        // 因此同数量区段的遮挡变化、延迟上传、方块重建都需要重新绘制。
        for (int i = 0; i < shadowChunks.size(); i++) {
            if (shadowChunks.get(i).getData() != cachedMeshes.get(i)) return false;
        }
        return true;
    }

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
        if (renderingShadowMap) return;
        AdvancedFbo shadowMap = VeilRenderSystem.renderer().getFramebufferManager().getFramebuffer(SHADOW_MAP);
        if (shadowMap == null) {
            invalidate();
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        WorldRendererAccessor accessor = (WorldRendererAccessor) client.worldRenderer;
        Vec3d pos = camera.getPos();
        MatrixStack shadow = level0 ? createShadowModelView(pos.x, pos.y, pos.z, true)
                : createShadowModelView(pos.x, pos.y, pos.z, world, true);
        Matrix4f view = shadow.peek().getPositionMatrix();
        Matrix4f projection = createProjMat();
        Frustum frustum = new Frustum(view, projection);
        frustum.setPosition(pos.x, pos.y, pos.z);
        try {
            // 与 1.21.1 WorldRenderer.applyFrustum 使用同一张遮挡图，单独收集阴影视锥，
            // 缓存命中时不改主相机的可见区段，也不绑定、清空或读取任何 GL 状态。
            accessor.backrooms$getChunkRenderingDataPreparer().method_52828(frustum, shadowChunks);
            if (level0 && canReuse(world, shadowMap, pos)) return;

            // 池室共用这张深度图，太阳和实体会移动，仍需逐帧更新。
            invalidate();
            if (level0) {
                for (int i = 0; i < shadowChunks.size(); i++) {
                    cachedMeshes.add(shadowChunks.get(i).getData());
                }
            }
            renderDepth(accessor, shadowMap, pos, tickDelta, shadow, projection, frustum, level0);
            poolShadow = !level0;
            cachedPosition = level0 ? pos : null;
            cachedWorld = world;
            cachedTarget = shadowMap;
        } finally {
            shadowChunks.clear();
        }
    }

    private static void renderDepth(WorldRendererAccessor accessor, AdvancedFbo shadowMap, Vec3d pos,
                                    float tickDelta, MatrixStack shadow, Matrix4f projection, Frustum frustum, boolean level0) {
        MinecraftClient client = MinecraftClient.getInstance();
        Matrix4f view = shadow.peek().getPositionMatrix();
        Matrix4f previousProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorter previousSorter = RenderSystem.getVertexSorting();
        boolean clipEnabled = level0 && GL11.glIsEnabled(GL30.GL_CLIP_DISTANCE0);
        // Veil 在这个阶段可能绑定了多个动态附件，必须还原之前的渲染目标。
        int drawTarget = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int readTarget = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int[] viewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        var visibleChunks = accessor.backrooms$getBuiltChunks();
        mainChunks.addAll(visibleChunks);
        currentTarget = shadowMap;
        renderingShadowMap = true;
        try {
            visibleChunks.clear();
            visibleChunks.addAll(shadowChunks);
            shadowMap.bind(true);
            // 关闭 Veil 帧末自动清理，只有确认重绘且绑定了阴影目标后才清除上帧内容。
            shadowMap.clear();
            RenderSystem.setProjectionMatrix(projection, VertexSorter.BY_Z);
            if (level0 && !clipEnabled) GL11.glEnable(GL30.GL_CLIP_DISTANCE0);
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
            // 精确还原原版已准备的主视图，不重新剔除，避免误改其本帧可见集合。
            visibleChunks.clear();
            visibleChunks.addAll(mainChunks);
            mainChunks.clear();
            if (level0 && !clipEnabled) GL11.glDisable(GL30.GL_CLIP_DISTANCE0);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawTarget);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readTarget);
            RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            RenderSystem.setProjectionMatrix(previousProjection, previousSorter);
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
