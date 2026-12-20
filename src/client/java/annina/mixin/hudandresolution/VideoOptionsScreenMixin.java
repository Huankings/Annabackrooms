package annina.mixin.hudandresolution;

import com.llamalad7.mixinextras.sugar.Local;
import annina.compat.modmenu.ConfigStuff;

import net.minecraft.client.gui.screen.option.VideoOptionsScreen;
import net.minecraft.client.gui.widget.OptionListWidget;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.client.util.Monitor;
import net.minecraft.client.util.VideoMode;
import net.minecraft.client.util.Window;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Optional;
import java.util.function.Consumer;

@Mixin(VideoOptionsScreen.class)
public class VideoOptionsScreenMixin {
    // 仅在显示器支持 4:3 时替换原窗口选项，保留窗口模式与其他视频设置。
    @ModifyArg(method = "addOptions", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/widget/OptionListWidget;addSingleOptionEntry(Lnet/minecraft/client/option/SimpleOption;)V", ordinal = 0))
    private SimpleOption<?> annina$cameraResolution(SimpleOption<?> original) {
        Window window = net.minecraft.client.MinecraftClient.getInstance().getWindow();
        Monitor monitor = window.getMonitor();
        if (!ConfigStuff.enableVHSAspectRatio || monitor == null) return original;
        var modes = java.util.stream.IntStream.range(0, monitor.getVideoModeCount()).mapToObj(monitor::getVideoMode)
                .filter(mode -> mode.getWidth() * 3 == mode.getHeight() * 4).toList();
        if (modes.isEmpty()) return original;
        int index = window.getFullscreenVideoMode().map(modes::indexOf).orElse(-1);
        return new SimpleOption<>("spb-revamped.options.fullscreen.resolution", SimpleOption.emptyTooltip(),
                (prefix, i) -> GameOptions.getGenericValueText(prefix, i == -1
                        ? Text.translatable("options.fullscreen.current")
                        : Text.literal(modes.get(i).asString()).formatted(Formatting.GREEN)),
                new SimpleOption.ValidatingIntSliderCallbacks(-1, modes.size() - 1), index,
                i -> window.setFullscreenVideoMode(i == -1 ? Optional.empty() : Optional.of(modes.get(i))));
    }
}
