package annina.mixin.modernuicompat;

import foundry.veil.api.client.editor.ImGuiFontManager;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Veil 1.0.0.150 扫描所有命名空间的 font/*.ttf，按第一个连字符拆分字体族和样式。
 * Modern UI 3.12.0.2 的 jetbrains-mono-medium.ttf 会被拆成 jetbrains 和不支持的 mono-medium。
 * Veil 在检查样式前就创建了字体族，重建图集时该族缺少必需的 regular，导致下一帧 ImGui 断言失败。
 */
@Mixin(value = ImGuiFontManager.class, remap = false)
public abstract class VeilImGuiFontManagerMixin {
    // ResourceFinder.toResourceId 已去掉 font/ 和 .ttf。精确匹配，保留 Veil 自带的 jetbrains_mono 和其他字体。
    @Unique
    private static final Identifier BACKROOMS_MODERN_UI_MONO = Identifier.of("modernui", "jetbrains-mono-medium");

    // 首次启动和 F3+T 都会把异步读取结果交给客户端应用阶段。此时尚未创建字体族，也未清空图集。
    // 升级 Veil 时需复核 reload 中接收 fontData 的 lambda 名称及其唯一的 Map 参数。
    @ModifyVariable(method = "lambda$reload$3(Ljava/util/Map;)V", at = @At("HEAD"), argsOnly = true)
    private Map<Identifier, ?> backrooms$filterImGuiFonts(Map<Identifier, ?> fontData) {
        if (!fontData.containsKey(BACKROOMS_MODERN_UI_MONO)) {
            return fontData;
        }

        // 只替换 Veil 本次调用的输入，保留其余条目的迭代顺序。Modern UI 仍可从资源管理器读取原字体。
        Map<Identifier, ?> filtered = new LinkedHashMap<>(fontData);
        filtered.remove(BACKROOMS_MODERN_UI_MONO);
        return filtered;
    }
}
