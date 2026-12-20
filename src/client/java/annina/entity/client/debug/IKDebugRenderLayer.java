package annina.entity.client.debug;

import annina.entity.ik.components.IKAnimatable;
import annina.entity.ik.components.IKWalkerComponent;
import annina.entity.ik.components.IKLegComponent;
import annina.entity.ik.components.debug_renderers.LegDebugRenderer;
import annina.entity.ik.components.debug_renderers.WalkerLegDebugRenderer;
import annina.entity.ik.util.PrAnCommonClass;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

public class IKDebugRenderLayer<T extends GeoAnimatable> extends GeoRenderLayer<T> {
    ///summon projectnublar:tyrannosaurus_rex ~ ~ ~ {NoAI:1b}

    public static int getArgb(int alpha, int red, int green, int blue) {
        return alpha << 24 | red << 16 | green << 8 | blue;
    }

    public IKDebugRenderLayer(GeoRenderer<T> entityRendererIn) {
        super(entityRendererIn);
    }

    @Override
    public void render(MatrixStack poseStack, T animatable, BakedGeoModel bakedModel, RenderLayer renderType, VertexConsumerProvider bufferSource, VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
        if (!PrAnCommonClass.shouldRenderDebugLegs || !(animatable instanceof IKAnimatable ikAnimatable)) {
            return;
        }

        // 调试绘制仅在客户端分派，公共 IK 接口不依赖显卡或渲染器。
        for (Object component : ikAnimatable.getComponents()) {
            if (component instanceof IKLegComponent legs) {
                annina.entity.ik.components.debug_renderers.IKChainDebugRenderer renderer = legs instanceof IKWalkerComponent ? new WalkerLegDebugRenderer() : new LegDebugRenderer();
                renderer.renderDebug(legs, ikAnimatable, poseStack, renderType, bufferSource, buffer, partialTick, packedLight, packedOverlay);
            }
        }
    }

}
