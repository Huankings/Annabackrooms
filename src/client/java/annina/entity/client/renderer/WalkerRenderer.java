package annina.entity.client.renderer;

import annina.SPBRevamped;
import annina.entity.client.debug.IKDebugRenderLayer;
import annina.entity.client.model.WalkerModel;
import annina.entity.custom.WalkerEntity;
import annina.entity.ik.model.GeckoLib.GeoModelAccessor;
import annina.entity.ik.model.GeckoLib.MowzieGeoBone;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.specialty.DynamicGeoEntityRenderer;
import software.bernie.geckolib.util.RenderUtil;

public class WalkerRenderer extends DynamicGeoEntityRenderer<WalkerEntity> {
    private final Identifier EYES_TEXTURE = Identifier.of(SPBRevamped.MOD_ID, "textures/entity/walker/walker.png");

    public WalkerRenderer(EntityRendererFactory.Context renderManager) {
        super(renderManager, new WalkerModel());
        this.addRenderLayer(new IKDebugRenderLayer<>(this));
    }

    @Override
    public void render(WalkerEntity entity, float entityYaw, float partialTick, MatrixStack poseStack, VertexConsumerProvider bufferSource, int packedLight) {
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);

        entity.getModelPositions(entity, new GeoModelAccessor(this.model));
    }

    @Override
    public void renderRecursively(MatrixStack poseStack, WalkerEntity animatable, GeoBone bone, RenderLayer renderType, VertexConsumerProvider bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, int color) {
        if (bone == null) return;
        poseStack.push();
        /*
        if (Objects.equals(bone.getName(), "root") && bone instanceof MowzieGeoBone mowzieGeoBone) {
            mowzieGeoBone.setForceMatrixTransform(true);
            bone.updateRotation((float) -Math.toRadians(animatable.getPitch() + 90), (float) -Math.toRadians(animatable.getYaw()), 0);
        }

         */

        if (bone instanceof MowzieGeoBone mowzieGeoBone && mowzieGeoBone.isForceMatrixTransform() && animatable != null) {
            MatrixStack.Entry last = poseStack.peek();
            double d0 = animatable.getX();
            double d1 = animatable.getY();
            double d2 = animatable.getZ();
            Matrix4f matrix4f = new Matrix4f();
            matrix4f = matrix4f.translate(0, -0.01f, 0);
            matrix4f = matrix4f.translate((float) -d0, (float) -d1, (float) -d2);
            matrix4f = matrix4f.mul(bone.getWorldSpaceMatrix());
            last.getPositionMatrix().mul(matrix4f);
            last.getNormalMatrix().mul(bone.getWorldSpaceNormal());

            RenderUtil.translateAwayFromPivotPoint(poseStack, bone);
        } else {
            boolean rotOverride = false;
            if (bone instanceof MowzieGeoBone mowzieGeoBone) {
                rotOverride = mowzieGeoBone.rotationOverride != null;
            }

            RenderUtil.translateMatrixToBone(poseStack, bone);
            RenderUtil.translateToPivotPoint(poseStack, bone);

            if (bone instanceof MowzieGeoBone mowzieGeoBone) {
                if (!mowzieGeoBone.inheritRotation && !mowzieGeoBone.inheritTranslation) {
                    poseStack.peek().getPositionMatrix().identity();
                    poseStack.peek().getPositionMatrix().mul(this.entityRenderTranslations);
                } else if (!mowzieGeoBone.inheritRotation) {
                    Vector4f t = new Vector4f().mul(poseStack.peek().getPositionMatrix());
                    poseStack.peek().getPositionMatrix().identity();
                    poseStack.translate(t.x, t.y, t.z);
                } else if (!mowzieGeoBone.inheritTranslation) {
                    MowzieGeoBone.removeMatrixTranslation(poseStack.peek().getPositionMatrix());
                    poseStack.peek().getPositionMatrix().mul(this.entityRenderTranslations);
                }
            }

            if (rotOverride) {
                MowzieGeoBone mowzieGeoBone = (MowzieGeoBone) bone;
                poseStack.peek().getPositionMatrix().mul(mowzieGeoBone.rotationOverride);
                poseStack.peek().getNormalMatrix().mul(new Matrix3f(mowzieGeoBone.rotationOverride));
            } else {
                RenderUtil.rotateMatrixAroundBone(poseStack, bone);
            }

            RenderUtil.scaleMatrixForBone(poseStack, bone);

            if (bone.isTrackingMatrices()) {
                Matrix4f poseState = new Matrix4f(poseStack.peek().getPositionMatrix());
                Matrix4f localMatrix = RenderUtil.invertAndMultiplyMatrices(poseState, this.entityRenderTranslations);

                bone.setModelSpaceMatrix(RenderUtil.invertAndMultiplyMatrices(poseState, this.modelRenderTranslations));
                bone.setLocalSpaceMatrix(RenderUtil.translateMatrix(localMatrix, getPositionOffset(this.animatable, 1).toVector3f()));
                bone.setWorldSpaceMatrix(RenderUtil.translateMatrix(new Matrix4f(localMatrix), this.animatable.getPos().toVector3f()));
            }

            RenderUtil.translateAwayFromPivotPoint(poseStack, bone);
        }


        // 1.21.1 的 Immediate 切换到眼睛渲染层时会结束上一层的 BufferBuilder。
        // 同级骨骼不得沿用父级传入的旧缓冲区，每次绘制前向 provider 获取当前层。
        boolean eyes = "eyes".equals(bone.getName());
        RenderLayer layer = eyes ? RenderLayer.getEyes(EYES_TEXTURE) : renderType;
        if (!bone.isHidden() && !bone.getCubes().isEmpty() && layer != null) {
            super.renderCubesOfBone(poseStack, bone, bufferSource.getBuffer(layer),
                    eyes ? 0xF000F0 : packedLight, eyes ? OverlayTexture.DEFAULT_UV : packedOverlay,
                    eyes ? 0xFFFFFFFF : color);
        }
        if (!isReRender && renderType != null) {
            applyRenderLayersForBone(poseStack, animatable, bone, renderType, bufferSource,
                    bufferSource.getBuffer(renderType), partialTick, packedLight, packedOverlay);
        }
        renderChildBones(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender,
                partialTick, packedLight, packedOverlay, color);

        poseStack.pop();
    }

    @Override
    public void renderChildBones(MatrixStack poseStack, WalkerEntity animatable, GeoBone bone, RenderLayer renderType, VertexConsumerProvider bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, int color) {
        for (GeoBone childBone : bone.getChildBones()) {
            if (!bone.isHidingChildren() || (childBone instanceof MowzieGeoBone mowzieGeoBone && mowzieGeoBone.isDynamicJoint())) {
                renderRecursively(poseStack, animatable, childBone, renderType, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, color);
            }
        }
    }

}
