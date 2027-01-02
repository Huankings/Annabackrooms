package annina.mixin;

import annina.SPBRevampedClient;
import annina.init.BackroomsLevels;
import annina.render.PoolSurface;
import annina.render.pbr.BlockIdMap;
import annina.world.levels.BackroomsLevel;
import net.minecraft.client.render.*;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import annina.render.RenderLayers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {
    @Inject(method = "renderSky", at = @At("HEAD"), cancellable = true)
    private void backrooms$sky(CallbackInfo ci) {
        if (!SPBRevampedClient.getCurrentBackroomsLevel().map(BackroomsLevel::rendersSky).orElse(true)) ci.cancel();
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void backrooms$begin(CallbackInfo ci) {
        PoolSurface.invalidate();
        if (!BlockIdMap.init) BlockIdMap.init();
        SPBRevampedClient.shouldRenderWarp = SPBRevampedClient.shouldRenderCameraEffect()
                && SPBRevampedClient.isInLevel(BackroomsLevels.LEVEL2_BACKROOMS_LEVEL);
    }

    // 仅拦截原版半透明区块层的入口。补绘的水面标记使用独立图层，不会再次进入 capture。
    @Inject(method = "renderLayer", at = @At("HEAD"))
    private void annina$beforeWater(RenderLayer layer, double x, double y, double z, Matrix4f view,
                                    Matrix4f projection, CallbackInfo ci) {
        if (layer == RenderLayer.getTranslucent()) {
            PoolSurface.capture((WorldRendererAccessor) this, x, y, z, view, projection);
        }
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void backrooms$end(CallbackInfo ci) {
        SPBRevampedClient.shouldRenderWarp = false;
    }

    @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
    private void backrooms$clouds(CallbackInfo ci) {
        if (!SPBRevampedClient.getCurrentBackroomsLevel().map(BackroomsLevel::rendersClouds).orElse(true)) ci.cancel();
    }

    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/WorldRenderer;renderLayer(Lnet/minecraft/client/render/RenderLayer;DDDLorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V",
            ordinal = 0))
    private void backrooms$extraTerrain(RenderTickCounter counter, boolean outlines, Camera camera, GameRenderer renderer,
                                         LightmapTextureManager lightmap, Matrix4f view, Matrix4f projection, CallbackInfo ci) {
        Vec3d pos = camera.getPos();
        WorldRendererAccessor world = (WorldRendererAccessor) this;
        world.invokeRenderLayer(RenderLayers.getPoolroomsSky(), pos.x, pos.y, pos.z, view, projection);
        world.invokeRenderLayer(RenderLayers.getPbrLayer(), pos.x, pos.y, pos.z, view, projection);
    }
}
