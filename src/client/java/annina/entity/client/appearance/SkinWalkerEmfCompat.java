package annina.entity.client.appearance;

import annina.SPBRevamped;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import org.jetbrains.annotations.Nullable;

/** 仅在烘焙玩家模型时探测一次。重载后重新取新模型上的部件，不能缓存上次图集的实例。 */
public record SkinWalkerEmfCompat(boolean customBody, @Nullable ModelPart cape) {
    /** EMF 3.0.7 给原版玩家模型混入的独立披风根部件，FA+Player 的普通 cloak 可能是空占位。 */
    private static final String CAPE_FIELD = "emf$capeModelPart";
    /** 检查当前模型是否实际使用 JEM；仅安装 EMF 并不代表已启用玩家动作包。 */
    private static final String CUSTOM_MODEL_CHECK = "emf$isEMFModel";

    public static SkinWalkerEmfCompat inspect(PlayerEntityModel<?> model) {
        boolean custom = false;
        ModelPart cape = null;
        if (FabricLoader.getInstance().isModLoaded("entity_model_features")) {
            try {
                custom = Boolean.TRUE.equals(model.getClass().getMethod(CUSTOM_MODEL_CHECK).invoke(model));
                var field = PlayerEntityModel.class.getDeclaredField(CAPE_FIELD);
                // 披风根节点自身可以没有盒子，先检查子树再决定是否回退到原版披风。
                if (field.trySetAccessible() && field.get(model) instanceof ModelPart root
                        && root.traverse().anyMatch(part -> !part.isEmpty())) cape = root;
            } catch (ReflectiveOperationException | RuntimeException ex) {
                // EMF 版本变动只影响可选外观。即使访问接口失效也要让客户端正常加载和进档。
                SPBRevamped.LOGGER.warn("无法读取窃皮者的 EMF 玩家模型扩展，披风将使用原版模型", ex);
            }
        }
        return new SkinWalkerEmfCompat(custom, cape);
    }
}
