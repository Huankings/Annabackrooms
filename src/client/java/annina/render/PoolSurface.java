package annina.render;

import annina.SPBRevamped;
import annina.SPBRevampedClient;
import annina.init.BackroomsLevels;
import annina.mixin.WorldRendererAccessor;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.framebuffer.AdvancedFbo;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/** 池室主相机一帧内的背景与水面。所有 GL 操作在渲染线程完成，附件由 Veil 创建和释放。 */
public final class PoolSurface {
    public static final Identifier ID = Identifier.of(SPBRevamped.MOD_ID, "pool_surface");
    private static final Identifier BACKGROUND = Identifier.of(SPBRevamped.MOD_ID, "opaque_scene");
    private static AdvancedFbo drawing;
    private static AdvancedFbo surface;
    private static AdvancedFbo background;
    private static World capturedWorld;

    private PoolSurface() {}

    // 开始新的世界视图、重载、换层或退出时立即失效。某一帧跳过半透明层时不能沿用旧镜头。
    public static void invalidate() {
        surface = null;
        background = null;
        capturedWorld = null;
    }

    private static boolean matches(AdvancedFbo fbo, AdvancedFbo main) {
        return fbo != null && fbo.getWidth() == main.getWidth() && fbo.getHeight() == main.getHeight();
    }

    public static boolean ready(World world) {
        if (capturedWorld == null || capturedWorld != world) return false;
        // 调整窗口时 Veil 可能在同一帧重建附件。检查对象身份后再访问尺寸，避免读已释放的深度图。
        var manager = VeilRenderSystem.renderer().getFramebufferManager();
        var main = AdvancedFbo.getMainFramebuffer();
        return surface == manager.getFramebuffer(ID) && background == manager.getFramebuffer(BACKGROUND)
                && matches(surface, main) && matches(background, main);
    }

    public static void bindTarget() {
        // Veil 在图层开始时可能重新选择动态附件，只在本次专用图层绘制期间恢复目标。
        if (drawing != null) drawing.bind(false);
    }

    public static void capture(WorldRendererAccessor renderer, double x, double y, double z,
                               Matrix4f view, Matrix4f projection) {
        World world = MinecraftClient.getInstance().world;
        if (world == null || world.getRegistryKey() != BackroomsLevels.POOLROOMS_WORLD_KEY
                || ShadowMapRenderer.isRenderingShadowMap() || !SPBRevampedClient.shouldRenderCameraEffect()) return;
        var veil = VeilRenderSystem.renderer();
        var main = AdvancedFbo.getMainFramebuffer();
        var opaque = veil.getFramebufferManager().getFramebuffer(BACKGROUND);
        var mask = veil.getFramebufferManager().getFramebuffer(ID);
        if (!matches(opaque, main) || !matches(mask, main) || veil.getShaderManager().getShader(ID) == null) return;

        int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        try {
            // 此时原版已经提交装备、灯具、选框等批次，透明地形还未覆盖它们。背景用于水下折射。
            main.resolveToAdvancedFbo(opaque, GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
            // 标记图独立写深度，记录这条视线上最近的真实水面。与主场景同尺寸，沿用当前视口。
            // 不能将标记深度写回主场景，否则原版玻璃、粒子和水本身的深度测试会被改变。
            drawing = mask;
            mask.bind(false);
            mask.clear();
            renderer.invokeRenderLayer(RenderLayers.POOL_SURFACE, x, y, z, view, projection);
            surface = mask;
            background = opaque;
            capturedWorld = world;
        } finally {
            drawing = null;
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
        }
    }
}
