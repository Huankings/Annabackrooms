package annina.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import annina.SPBRevampedClient;
import annina.compat.modmenu.ConfigStuff;
import annina.mood.PlayerLifeState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.GraphicsMode;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.option.SimpleOption;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameOptions.class)
public class GameOptionsMixin {
    @Unique
    private Double prevFovEffectScale;

    @Shadow @Final private SimpleOption<Double> fovEffectScale;
    @Shadow protected MinecraftClient client;

    @Unique
    private boolean annina$lockPerspective() {
        return client != null && client.world != null && client.interactionManager != null
                && PlayerLifeState.restrictsView(client.player);
    }

    // 只覆盖游戏读到的视角，不改入场前的选项。即使以第三人称进层，第一帧也按第一人称渲染。
    // 不替换 cameraEntity，窃皮者抓捕与入场过场仍能使用它们各自的镜头。
    @ModifyReturnValue(method = "getPerspective()Lnet/minecraft/client/option/Perspective;", at = @At("RETURN"))
    private Perspective annina$firstPersonInBackrooms(Perspective original) {
        return original != Perspective.FIRST_PERSON && annina$lockPerspective() ? Perspective.FIRST_PERSON : original;
    }

    // 让原版正常消费改绑后的切换按键，但阻止写入底层设置。离层、解除限制或获得豁免时自然恢复原视角。
    @Inject(method = "setPerspective(Lnet/minecraft/client/option/Perspective;)V", at = @At("HEAD"), cancellable = true)
    private void annina$keepPreviousPerspective(Perspective perspective, CallbackInfo ci) {
        if (annina$lockPerspective()) ci.cancel();
    }

    @ModifyReturnValue(method = "getEntityShadows", at = @At("RETURN"))
    private SimpleOption<Boolean> disableEntityShadows(SimpleOption<Boolean> original){
        if (SPBRevampedClient.shouldRenderCameraEffect()) {
            original.setValue(false);
        }
        return original;
    }

    @ModifyReturnValue(method = "getGraphicsMode", at = @At("RETURN"))
    private SimpleOption<GraphicsMode> disableGraphicsMode(SimpleOption<GraphicsMode> original){
        if (SPBRevampedClient.shouldRenderCameraEffect() && original.getValue() == GraphicsMode.FABULOUS) {
            original.setValue(GraphicsMode.FAST);
        }

        return original;
    }

    @Inject(method = "getFovEffectScale", at = @At("HEAD"), cancellable = true)
    private void disableSprintFOVChange(CallbackInfoReturnable<SimpleOption<Double>> cir){
        if (SPBRevampedClient.shouldRenderCameraEffect()) {
            cir.cancel();
            if (ConfigStuff.enableRealCamera){
                if(this.prevFovEffectScale == null){
                    this.prevFovEffectScale = this.fovEffectScale.getValue();
                }
                this.fovEffectScale.setValue(0.0);
                cir.setReturnValue(this.fovEffectScale);
            } else {
                if(this.prevFovEffectScale != null){
                    this.fovEffectScale.setValue(this.prevFovEffectScale);
                    this.prevFovEffectScale = null;
                }
                cir.setReturnValue(this.fovEffectScale);
            }
        }
    }

}
