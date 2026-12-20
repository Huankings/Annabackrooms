package annina.mixin.skinstolen;

import annina.cca_stuff.InitializeComponents;
import annina.cca_stuff.PlayerComponent;
import annina.entity.client.SkinWalkerCapturedFlavorText;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(GameMenuScreen.class)
public abstract class GameMenuScreenMixin extends Screen {

    protected GameMenuScreenMixin(Text title) {
        super(title);
    }

    // 第一次点击保留原版恐怖提示并恢复退出文字，第二次点击执行原版断开操作。
    @org.spongepowered.asm.mixin.Unique
    private boolean annina$leaveConfirmed;

    @Redirect(method = "initWidgets", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/widget/ButtonWidget;builder(Lnet/minecraft/text/Text;Lnet/minecraft/client/gui/widget/ButtonWidget$PressAction;)Lnet/minecraft/client/gui/widget/ButtonWidget$Builder;", ordinal = 1))
    private ButtonWidget.Builder noEscape(Text message, ButtonWidget.PressAction onPress){
        MinecraftClient client1 = MinecraftClient.getInstance();
        if(client1.player != null) {
            PlayerComponent component = InitializeComponents.PLAYER.get(client1.player);

            if (component.hasBeenCaptured()) {
                return new ButtonWidget.Builder(Text.translatable("skinwalker.flavor-text.leave").formatted(Formatting.RED), button -> {
                    if (annina$leaveConfirmed || !component.hasBeenCaptured()) {
                        onPress.onPress(button);
                        return;
                    }
                    SkinWalkerCapturedFlavorText.triedToLeave = true;
                    annina$leaveConfirmed = true;
                    button.setMessage(message);
                });
            }
        }

        return new ButtonWidget.Builder(message, onPress);
    }
}
