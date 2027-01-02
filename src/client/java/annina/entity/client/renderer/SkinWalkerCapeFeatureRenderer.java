package annina.entity.client.renderer;

import annina.entity.client.appearance.SkinWalkerAppearance;
import annina.entity.custom.SkinWalkerEntity;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.item.Items;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

/** EMF 的玩家披风钩子会检查 PlayerEntity，而替身是 HostileEntity，需要独立的披风特性层。 */
final class SkinWalkerCapeFeatureRenderer extends FeatureRenderer<SkinWalkerEntity, PlayerEntityModel<SkinWalkerEntity>> {
    /** 披风相对背部的基础后移量，单位格。 */
    private static final float BACK_OFFSET = 0.125f;
    /** 静止时的基础后仰角，单位度。 */
    private static final float REST_ANGLE = 6f;
    /** 原版蹲姿上扬的附加角度。 */
    private static final float SNEAK_LIFT = 25f;
    /** 走动时的步幅角度系数，越大会让披风上下起伏更明显。 */
    private static final float WALK_SWING = 32f;
    /** 原版步态对披风摆动频率的倍率。 */
    private static final float WALK_FREQUENCY = 6f;
    /** 每格水平滞后转换为摆动角度的比例。 */
    private static final float HORIZONTAL_FACTOR = 100f;
    /** 每格垂直滞后转换为摆动角度的比例。 */
    private static final float VERTICAL_FACTOR = 10f;
    /** 向前奔跑时可达到的最大后扬角度，实际绕 X 轴旋转取其一半。 */
    private static final float MAX_FORWARD = 150f;
    /** 横向惯性角的绝对值上限，避免急转弯卷进身体。 */
    private static final float MAX_SIDE = 20f;
    /** 原版垂直惯性角的上限，单位度。 */
    private static final float MAX_LIFT = 32f;

    private final SkinWalkerDisguiseRenderer owner;
    private final ModelPart pivot;
    private final ModelPart cape;
    private final boolean animated;

    SkinWalkerCapeFeatureRenderer(SkinWalkerDisguiseRenderer owner, ModelPart pivot, @Nullable ModelPart customCape) {
        super(owner);
        this.owner = owner;
        this.pivot = pivot;
        animated = customCape != null;
        // EMF 可能清空普通玩家骨架的 cloak。回退几何直接从原版数据工厂烘焙，避免对空部件调用 renderCape。
        cape = animated ? customCape : TexturedModelData.of(PlayerEntityModel.getTexturedModelData(Dilation.NONE, false), 64, 64)
                .createModel().getChild("cloak");
    }

    @Override public void render(MatrixStack matrices, VertexConsumerProvider buffers, int light, SkinWalkerEntity walker,
                                 float limb, float speed, float delta, float age, float yaw, float pitch) {
        if (walker.isInvisible() || !walker.component.shows(PlayerModelPart.CAPE)
                || walker.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) return;
        var texture = owner.currentTextures().capeTexture();
        if (texture == null) return;
        matrices.push();
        try {
            matrices.translate(0, 0, BACK_OFFSET);
            if (animated) {
                // EMF 3.0.7 先还原原版披风矩阵，再后移并翻面。JEM 自带后仰角，不能额外叠加原版 6 度。
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180));
            } else {
                // 原版 PlayerEntityModel.setAngles 会按蹲姿和胸甲改变 cloak 的 Y/Z 挂点。
                // 即便原部件只有空几何，它仍记录着当前玩家模型的准确挂点，每帧都要取，站起时也要复位。
                cape.copyTransform(pivot);
                applyVanillaMotion(matrices, walker, delta);
            }
            cape.render(matrices, buffers.getBuffer(RenderLayer.getEntitySolid(texture)), light, OverlayTexture.DEFAULT_UV);
        } finally {
            matrices.pop();
        }
    }

    private static void applyVanillaMotion(MatrixStack matrices, SkinWalkerEntity walker, float delta) {
        SkinWalkerAppearance state = SkinWalkerAppearance.of(walker);
        Vec3d offset = state.cape(delta).subtract(walker.getLerpedPos(delta));
        double yaw = Math.toRadians(MathHelper.lerpAngleDegrees(delta, walker.prevBodyYaw, walker.bodyYaw));
        double sin = Math.sin(yaw), cos = Math.cos(yaw);
        float lift = MathHelper.clamp((float) offset.y * VERTICAL_FACTOR, -REST_ANGLE, MAX_LIFT);
        float forward = MathHelper.clamp((float) (offset.x * sin - offset.z * cos) * HORIZONTAL_FACTOR, 0, MAX_FORWARD);
        float side = MathHelper.clamp((float) (-offset.x * cos - offset.z * sin) * HORIZONTAL_FACTOR, -MAX_SIDE, MAX_SIDE);
        float step = MathHelper.lerp(delta, walker.prevHorizontalSpeed, walker.horizontalSpeed);
        lift += MathHelper.sin(step * WALK_FREQUENCY) * WALK_SWING * state.stride(delta);
        if (walker.component.isSneaking()) lift += SNEAK_LIFT;
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(REST_ANGLE + forward / 2 + lift));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side / 2));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180 - side / 2));
    }
}
