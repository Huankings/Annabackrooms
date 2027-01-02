package annina.mixin.renderlayer;

import annina.render.PoolSurface;
import annina.render.RenderLayers;
import annina.render.ShadowMapRenderer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderPhase.class)
public abstract class RenderPhaseMixin {
    // Veil 在每个图层 startDrawing 时重新绑定主场景的动态缓冲。
    // 必须在图层初始化完成后重新绑定阴影图，避免把俯视图画到玩家屏幕。
    @Inject(method = "startDrawing", at = @At("RETURN"))
    private void backrooms$shadowTarget(CallbackInfo ci) {
        if (ShadowMapRenderer.isRenderingShadowMap() && (Object) this instanceof RenderLayer) {
            ShadowMapRenderer.bindShadowTarget();
        } else if ((Object) this == RenderLayers.POOL_SURFACE) {
            PoolSurface.bindTarget();
        }
    }
}
