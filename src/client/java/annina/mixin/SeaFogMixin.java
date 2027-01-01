package annina.mixin;

import annina.render.DeepAtmosphere;
import annina.render.ShadowMapRenderer;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 原版水下雾兼容关闭 VHS 的路径。只覆盖当前相机的水下参数，其他世界继续使用原版计算。 */
@Mixin(BackgroundRenderer.class)
abstract class SeaFogMixin {
    @Shadow private static float red;
    @Shadow private static float green;
    @Shadow private static float blue;

    @Inject(method = "render", at = @At("TAIL"))
    private static void annina$seaColor(Camera camera, float delta, ClientWorld world, int distance, float darkness,
                                        CallbackInfo ci) {
        float depth = DeepAtmosphere.depth(camera);
        if (depth < 0 || ShadowMapRenderer.isRenderingShadowMap()) return;
        float sun = MathHelper.clamp(1 - depth / 63, 0, 1);
        red = .003f + .034f * sun;
        green = .012f + .145f * sun;
        blue = .02f + .218f * sun;
        RenderSystem.clearColor(red, green, blue, 0);
    }

    @Inject(method = "applyFog", at = @At("TAIL"))
    private static void annina$seaRange(Camera camera, BackgroundRenderer.FogType type, float distance,
                                        boolean thickFog, float delta, CallbackInfo ci) {
        float depth = DeepAtmosphere.depth(camera);
        if (depth < 0 || ShadowMapRenderer.isRenderingShadowMap()) return;
        RenderSystem.setShaderFogStart(0);
        RenderSystem.setShaderFogEnd(Math.min(distance, DeepAtmosphere.fogRange(depth)));
    }
}
