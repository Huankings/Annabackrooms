package annina.entity.client.appearance;

import annina.SPBRevamped;
import annina.entity.custom.SkinWalkerEntity;
import com.mojang.authlib.GameProfile;
import dev.tr7zw.skinlayers.SkinLayersModBase;
import dev.tr7zw.skinlayers.SkinUtil;
import dev.tr7zw.skinlayers.accessor.ModelPartInjector;
import dev.tr7zw.skinlayers.accessor.PlayerSettings;
import dev.tr7zw.skinlayers.api.Mesh;
import dev.tr7zw.skinlayers.api.OffsetProvider;
import dev.tr7zw.skinlayers.renderlayers.CustomLayerFeatureRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * 仅供窃皮者的玩家模型使用。和魔术师皮套一样，由 3D 皮肤层生成网格，替身当前的骨架负责动作。
 * 该模组在兼容模式下直接替换 ModelPart，关闭兼容模式后才通过独立的特性层绘制，二者不能叠画。
 */
public final class SkinWalkerSkinLayers extends FeatureRenderer<SkinWalkerEntity, PlayerEntityModel<SkinWalkerEntity>> {
    /** 纹理尚未上传时的重试间隔，单位毫秒。避免每帧重新解码未就绪或不支持的皮肤。 */
    private static final long RETRY_MS = 2_000L;

    private final boolean slim;
    private final CustomLayerFeatureRenderer nativeFeature;
    private final List<ModelPart> replaced = new ArrayList<>();
    private SkinView featurePlayer;
    private boolean disabled;

    @Nullable
    public static SkinWalkerSkinLayers create(FeatureRendererContext<SkinWalkerEntity, PlayerEntityModel<SkinWalkerEntity>> owner,
                                              boolean slim) {
        try {
            return new SkinWalkerSkinLayers(owner, slim);
        } catch (LinkageError | RuntimeException error) {
            SPBRevamped.LOGGER.warn("无法初始化窃皮者的 3D 皮肤层，将保留原版外层", error);
            return null;
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private SkinWalkerSkinLayers(FeatureRendererContext<SkinWalkerEntity, PlayerEntityModel<SkinWalkerEntity>> owner,
                                 boolean slim) {
        super(owner);
        this.slim = slim;
        // 原生特性只从上下文取 PlayerEntityModel 的关节和手臂宽度。泛型适配限于这里，
        // 绝不把窃皮者强转成玩家，也不让原生特性调用玩家渲染器来重新计算姿态。
        nativeFeature = new CustomLayerFeatureRenderer((FeatureRendererContext) owner);
    }

    public void prepare(SkinWalkerEntity walker, SkinTextures skin) {
        if (disabled || walker.isInvisible()) return;
        try {
            var config = SkinLayersModBase.config;
            if (config == null) return;
            // 被抓者会转为旁观，距离必须从实际相机量到替身。远处和网格未就绪时原样绘制平面外层。
            var camera = MinecraftClient.getInstance().gameRenderer.getCamera();
            double range = config.renderDistanceLOD;
            if (walker.squaredDistanceTo(camera.getPos()) > range * range) return;

            SkinView view = SkinWalkerAppearance.skinView(walker);
            if (!view.ready(skin, slim)) return;
            PlayerSettings meshes = view.settings();
            if (!config.compatibilityMode) featurePlayer = view;

            var model = getContextModel();
            boolean hat = config.enableHat && !SkinLayersModBase.hideHeadLayers.contains(
                    walker.getEquippedStack(EquipmentSlot.HEAD).getItem());
            replace(model.hat, hat, meshes.getHeadMesh(), OffsetProvider.HEAD);
            replace(model.jacket, config.enableJacket, meshes.getTorsoMesh(), OffsetProvider.BODY);
            replace(model.leftSleeve, config.enableLeftSleeve, meshes.getLeftArmMesh(),
                    slim ? OffsetProvider.LEFT_ARM_SLIM : OffsetProvider.LEFT_ARM);
            replace(model.rightSleeve, config.enableRightSleeve, meshes.getRightArmMesh(),
                    slim ? OffsetProvider.RIGHT_ARM_SLIM : OffsetProvider.RIGHT_ARM);
            replace(model.leftPants, config.enableLeftPants, meshes.getLeftLegMesh(), OffsetProvider.LEFT_LEG);
            replace(model.rightPants, config.enableRightPants, meshes.getRightLegMesh(), OffsetProvider.RIGHT_LEG);
        } catch (LinkageError | RuntimeException error) {
            // 可选接口不匹配时必须在主模型绘制前撤回所有部分替换，不能丢掉半件衣服。
            finish();
            disable(error);
        }
    }

    private void replace(ModelPart part, boolean enabled, Mesh mesh, OffsetProvider offset) {
        // 服务端同步的部位开关优先。客户端只关掉某个部位的 3D 效果时仍保留原版平面。
        if (!part.visible || !enabled || mesh == null) return;
        if (featurePlayer == null) {
            ((ModelPartInjector) (Object) part).setInjectedMesh(mesh, offset);
        } else {
            part.visible = false;
        }
        replaced.add(part);
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider buffers, int light, SkinWalkerEntity walker,
                       float limb, float speed, float delta, float age, float yaw, float pitch) {
        if (featurePlayer == null || replaced.isEmpty()) return;
        var parent = matrices.peek();
        try {
            // 此时原版和 EMF 已更新本帧骨架。只画外层，使用和主模型完全相同的皮肤、光照和受伤叠色。
            var layer = RenderLayer.getEntityTranslucent(featurePlayer.getSkinTextures().texture(), true);
            nativeFeature.renderLayers(featurePlayer, featurePlayer.settings(), matrices,
                    buffers.getBuffer(layer), light, LivingEntityRenderer.getOverlay(walker, 0));
        } catch (LinkageError | RuntimeException error) {
            // 原生特性在每个部位内部 push，第三方网格变换抛错时可能来不及 pop。
            // 只撤销它新增的层级，避免后续实体继承错误的关节矩阵。
            while (!matrices.isEmpty() && matrices.peek() != parent) matrices.pop();
            disable(error);
        }
    }

    /** 同臂型的所有替身会共用这套模型，含阴影视图在内的每次绘制都必须在 finally 中恢复。 */
    public void finish() {
        for (ModelPart part : replaced) {
            if (featurePlayer == null) ((ModelPartInjector) (Object) part).setInjectedMesh(null, null);
            else part.visible = true;
        }
        replaced.clear();
        featurePlayer = null;
    }

    private void disable(Throwable error) {
        disabled = true;
        SPBRevamped.LOGGER.warn("窃皮者的 3D 皮肤层不可用，当前模型回退到原版外层", error);
    }

    /**
     * SkinUtil 要求客户端玩家作为皮肤来源，其 PlayerSettings 也存放在玩家身上。
     * 每只替身只持有一份本地视图，不加入世界、玩家列表或渲染调度，不读写原玩家的网格缓存。
     * 即使本人进入旁观或离开追踪范围，仍使用已经解析好的同一份万用皮肤补丁纹理和部位快照。
     */
    static final class SkinView extends OtherClientPlayerEntity {
        private final SkinWalkerEntity walker;
        private SkinTextures textures;
        private long retryAfter;

        SkinView(SkinWalkerEntity walker) {
            super((ClientWorld) walker.getWorld(), new GameProfile(walker.getUuid(), walker.component.disguiseName()));
            this.walker = walker;
        }

        private PlayerSettings settings() {
            // 接口由 3D 皮肤层在运行时混入 PlayerEntity，编译期的原版玩家不声明该接口。
            return (PlayerSettings) (Object) this;
        }

        private boolean ready(SkinTextures skin, boolean slim) {
            if (retryAfter != 0 && Util.getMeasuringTimeMs() < retryAfter
                    && textures.texture().equals(skin.texture()) && textures.model() == skin.model()) return false;
            textures = skin;
            PlayerSettings settings = settings();
            if (SkinUtil.setup3dLayers(this, settings, slim)) {
                retryAfter = 0;
                return true;
            }
            // 1.10.1 会把读取失败的纹理 ID 也缓存下来。只清本视图的失败标记，稍后允许同 ID 再试。
            settings.setCurrentSkin(null);
            retryAfter = Util.getMeasuringTimeMs() + RETRY_MS;
            return false;
        }

        @Override public SkinTextures getSkinTextures() { return textures; }
        @Override public boolean isPartVisible(PlayerModelPart part) { return walker.component.shows(part); }
        @Override public ItemStack getEquippedStack(EquipmentSlot slot) { return walker.getEquippedStack(slot); }
    }
}
