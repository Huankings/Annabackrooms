package annina.entity.client.renderer;

import annina.entity.client.appearance.SkinWalkerAppearance;
import annina.entity.client.appearance.SkinWalkerEmfCompat;
import annina.entity.client.appearance.SkinWalkerSkinLayers;
import annina.entity.custom.SkinWalkerEntity;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/** 在窃皮者本身上渲染玩家骨架。不往世界添加玩家，也不二次进入实体调度器破坏 EMF/ETF 上下文。 */
final class SkinWalkerDisguiseRenderer extends LivingEntityRenderer<SkinWalkerEntity, PlayerEntityModel<SkinWalkerEntity>> {
    /** 对齐 1.21.1 PlayerEntityRenderer.scale 的玩家缩放，须在标准 scale 阶段使用。 */
    private static final float PLAYER_SCALE = 0.9375f;
    /** 原版完整蹲姿脚底补偿，模型两像素等于世界中的 2/16 格。 */
    private static final double SNEAK_OFFSET = -2.0 / 16.0;

    private final SkinWalkerEmfCompat emf;
    private final SkinWalkerSkinLayers skinLayers;
    private SkinTextures textures;

    SkinWalkerDisguiseRenderer(EntityRendererFactory.Context context, boolean slim) {
        this(context, slim, context.getPart(slim ? EntityModelLayers.PLAYER_SLIM : EntityModelLayers.PLAYER));
    }

    private SkinWalkerDisguiseRenderer(EntityRendererFactory.Context context, boolean slim, ModelPart root) {
        super(context, new PlayerEntityModel<>(root, slim), 0.5f);
        emf = SkinWalkerEmfCompat.inspect(model);
        addFeature(new HeldItemFeatureRenderer<>(this, context.getHeldItemRenderer()));
        addFeature(new SkinWalkerCapeFeatureRenderer(this, root.getChild("cloak"), emf.cape()));
        // 与粗、细手臂模型分别绑定。只在客户端确实安装了此模组时才解析其接口。
        skinLayers = FabricLoader.getInstance().isModLoaded("skinlayers3d")
                ? SkinWalkerSkinLayers.create(this, slim) : null;
        if (skinLayers != null) addFeature(skinLayers);
    }

    static Vec3d positionOffset(SkinWalkerEntity entity) {
        // 窃皮者的服务端落脚点与玩家一致，不需要录像播放体的额外站立补偿，否则会悬空两模型像素。
        return entity.component.isSneaking() ? new Vec3d(0, entity.getScale() * SNEAK_OFFSET, 0) : Vec3d.ZERO;
    }

    void renderDisguise(SkinWalkerEntity entity, SkinTextures skin, float yaw, float delta, MatrixStack matrices,
                        VertexConsumerProvider buffers, int light) {
        var parts = entity.component;
        // 各观察者看到的是被模仿者的外层快照，不读取本机皮肤设置或已变为旁观的玩家姿态。
        model.setVisible(true);
        model.hat.visible = parts.shows(PlayerModelPart.HAT);
        model.jacket.visible = parts.shows(PlayerModelPart.JACKET);
        model.leftSleeve.visible = parts.shows(PlayerModelPart.LEFT_SLEEVE);
        model.rightSleeve.visible = parts.shows(PlayerModelPart.RIGHT_SLEEVE);
        model.leftPants.visible = parts.shows(PlayerModelPart.LEFT_PANTS_LEG);
        model.rightPants.visible = parts.shows(PlayerModelPart.RIGHT_PANTS_LEG);
        // JEM 根据原版完整蹲姿的身体角和头部位置启用自身平滑。手动改骨骼会让检测延迟一帧。
        model.sneaking = parts.isSneaking();
        boolean left = entity.getMainArm() == Arm.LEFT;
        model.leftArmPose = (left ? entity.getMainHandStack() : entity.getOffHandStack()).isEmpty()
                ? BipedEntityModel.ArmPose.EMPTY : BipedEntityModel.ArmPose.ITEM;
        model.rightArmPose = (left ? entity.getOffHandStack() : entity.getMainHandStack()).isEmpty()
                ? BipedEntityModel.ArmPose.EMPTY : BipedEntityModel.ArmPose.ITEM;
        textures = skin;
        try {
            // 原版外层开关已按本次伪装设置完毕。只有网格就绪时才允许替换相应的平面部件。
            if (skinLayers != null) skinLayers.prepare(entity, skin);
            // 保留原版 limbAnimator、落地、头身转向、挥手及 feature 阶段，让动作包接管整套玩家动作。
            super.render(entity, yaw, delta, matrices, buffers, light);
        } finally {
            textures = null;
            if (skinLayers != null) skinLayers.finish();
        }
    }

    SkinTextures currentTextures() { return textures; }

    @Override public Identifier getTexture(SkinWalkerEntity entity) {
        return (textures != null ? textures : SkinWalkerAppearance.of(entity).resolve(entity)).texture();
    }

    @Override protected void scale(SkinWalkerEntity entity, MatrixStack matrices, float delta) {
        matrices.scale(PLAYER_SCALE, PLAYER_SCALE, PLAYER_SCALE);
    }

    @Override protected boolean hasLabel(SkinWalkerEntity entity) { return false; }
}
