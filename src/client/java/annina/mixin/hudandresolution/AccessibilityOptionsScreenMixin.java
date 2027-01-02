package annina.mixin.hudandresolution;

import annina.compat.modmenu.ConfigStuff;
import annina.compat.modmenu.ConfigStuff.MoodWarningMode;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screen.option.GameOptionsScreen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.client.option.GameOptions;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 将本机偏好放进原版辅助功能列表，沿用原版滚动、键盘焦点与叙述，无需安装 Mod Menu。 */
@Mixin(AccessibilityOptionsScreen.class)
public abstract class AccessibilityOptionsScreenMixin extends GameOptionsScreen {
    protected AccessibilityOptionsScreenMixin(Screen parent, GameOptions options, Text title) {
        super(parent, options, title);
    }

    @Inject(method = "addOptions()V", at = @At("TAIL"))
    private void annina$addMoodShake(CallbackInfo ci) {
        // 每次重建界面都以已保存的值初始化，同一按钮绑定提示与选择项，切换不必重载材质。
        var button = CyclingButtonWidget.<MoodWarningMode>builder(mode -> Text.translatable(mode.translationKey()))
                .values(MoodWarningMode.values())
                .initially(ConfigStuff.getMoodWarningMode())
                .tooltip(mode -> Tooltip.of(Text.translatable(mode.translationKey() + ".tooltip")))
                .build(0, 0, body.getRowWidth(), 20, Text.translatable("options.annina.mood_shake"),
                        (widget, mode) -> ConfigStuff.setMoodWarningMode(mode));
        body.addWidgetEntry(button, null);
    }
}
