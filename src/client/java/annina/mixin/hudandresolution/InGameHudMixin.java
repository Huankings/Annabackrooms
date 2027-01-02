package annina.mixin.hudandresolution;

import annina.SPBRevampedClient;
import annina.compat.modmenu.ConfigStuff;
import annina.mood.PlayerLifeState;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import annina.util.TickTimer;
import annina.util.Timer;
import foundry.veil.api.client.util.Easings;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public class InGameHudMixin {

    // 只让原版玩家列表走“未按下”分支，连进层前一直按住的列表也会关闭。
    // 不改键位或网络玩家列表，聊天补全、皮肤查询和其他界面的 Tab 功能仍按原版处理。
    @ModifyExpressionValue(method = "renderPlayerList(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/KeyBinding;isPressed()Z"))
    private boolean annina$hidePlayerList(boolean pressed) {
        return pressed && !PlayerLifeState.restrictsView(MinecraftClient.getInstance().player);
    }

    @Unique private final Timer hotbarSlideTimer = new Timer(500, Easings.Easing.easeInCirc, Easings.Easing.easeOutCirc);
    @Unique private int selected = -1;
    @Unique private long showUntil;

    @Unique
    private static boolean useCameraHud() {
        return SPBRevampedClient.shouldRenderCameraEffect() && !ConfigStuff.useDefaultGUI;
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void annina$deepScene(DrawContext context, net.minecraft.client.render.RenderTickCounter ticks, CallbackInfo ci) {
        annina.render.DeepAtmosphere.overlay(context);
    }

    // 整条快捷栏共享一对矩阵，避免图标、数量和背景在不同缩放下错位。
    @Inject(method = "renderHotbar", at = @At("HEAD"))
    private void annina$beginBar(DrawContext ctx, net.minecraft.client.render.RenderTickCounter counter, CallbackInfo ci) {
        ctx.getMatrices().push();
        var player = MinecraftClient.getInstance().player;
        if (!useCameraHud() || player == null) return;
        int slot = player.getInventory().selectedSlot;
        if (selected != slot) {
            if (selected >= 0) hotbarSlideTimer.reverse();
            showUntil = player.getWorld().getTime() + 60;
            selected = slot;
        } else if (player.getWorld().getTime() >= showUntil) {
            if (!hotbarSlideTimer.hasStarted()) hotbarSlideTimer.startTimer();
            hotbarSlideTimer.forward();
        }
        ctx.getMatrices().translate(0, hotbarSlideTimer.getCurrentTime() * 45, 0);
    }

    @Inject(method = "renderHotbar", at = @At("RETURN"))
    private void annina$endBar(DrawContext ctx, net.minecraft.client.render.RenderTickCounter counter, CallbackInfo ci) {
        ctx.getMatrices().pop();
    }

    @Inject(method = {"renderHealthBar", "renderFood"}, at = @At("HEAD"))
    private void annina$beginStatus(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) DrawContext ctx) {
        if (!useCameraHud()) return;
        ctx.setShaderColor(1, 1, 1, 0.2f);
        ctx.getMatrices().push();
        ctx.getMatrices().translate(0, 5, 0);
    }

    @Inject(method = {"renderHealthBar", "renderFood"}, at = @At("RETURN"))
    private void annina$endStatus(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) DrawContext ctx) {
        if (!useCameraHud()) return;
        ctx.getMatrices().pop();
        ctx.setShaderColor(1, 1, 1, 1);
    }

    @Inject(method = {"renderExperienceBar", "renderExperienceLevel", "renderCrosshair"}, at = @At("HEAD"), cancellable = true)
    private void annina$hideOverlay(CallbackInfo ci) {
        if (useCameraHud()) ci.cancel();
    }

    @Inject(method = "renderVignetteOverlay", at = @At("HEAD"), cancellable = true)
    private void disableVignette(CallbackInfo ci){
        if (SPBRevampedClient.shouldRenderCameraEffect()) {
            if (SPBRevampedClient.getCutsceneManager().isPlaying || SPBRevampedClient.getCutsceneManager().blackScreen.isBlackScreen) {
                ci.cancel();
            }
        }
    }

}
