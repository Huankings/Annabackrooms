package annina.compat;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/** 加载 Mixin 前只查模组 ID，避免在公共入口加载客户端类或缺失的可选依赖。 */
public final class OptionalMixins implements IMixinConfigPlugin {
    @Override public boolean shouldApplyMixin(String target, String mixin) {
        // 注入目标 Veil 是内嵌依赖，但只有安装 Modern UI 的客户端才需要过滤它的字体。
        if (mixin.startsWith("annina.mixin.modernuicompat.")) {
            return FabricLoader.getInstance().isModLoaded("modernui");
        }
        return !mixin.startsWith("annina.mixin.soundphysicsremasteredcompat.")
                || FabricLoader.getInstance().isModLoaded("sound_physics_remastered");
    }
    @Override public void onLoad(String packageName) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> own, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String name, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String name, ClassNode node, String mixin, IMixinInfo info) {}
}
