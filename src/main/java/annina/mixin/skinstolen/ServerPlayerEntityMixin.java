package annina.mixin.skinstolen;

import annina.cca_stuff.InitializeComponents;
import annina.cca_stuff.PlayerComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerEntity.class)
public abstract class ServerPlayerEntityMixin {

    // 1.21.1 服务端自行处理死亡，不能只注入 PlayerEntity.onDeath。
    @Inject(method = "onDeath", at = @At("HEAD"))
    private void annina$onDeath(DamageSource source, CallbackInfo ci) {
        ServerPlayerEntity player = (ServerPlayerEntity) (Object) this;
        PlayerComponent state = InitializeComponents.PLAYER.get(player);
        state.cancelTransition();
        state.setShouldNoClip(false);
        state.setDoingCutscene(false);
        var mood = InitializeComponents.MOOD.get(player);
        mood.clearTransient();
        // 捕获结束自带一次校准。普通调试玩家死亡也要立即撤销客户端授权，不能等重生才清除。
        if (!InitializeComponents.EVENTS.get(player.getWorld()).releaseIfCaptured(player)) mood.sync();
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerEntity;setCameraEntity(Lnet/minecraft/entity/Entity;)V", ordinal = 0))
    private void cantEscapeSpectating(ServerPlayerEntity instance, Entity entity){
        PlayerComponent component = InitializeComponents.PLAYER.get(instance);
        if(!component.hasBeenCaptured()){
            instance.setCameraEntity(entity);
        }
    }

    @Inject(method = "canBeSpectated", at = @At("HEAD"), cancellable = true)
    private void stopSpectatorPlayersFromNotBeingCounted(ServerPlayerEntity spectator, CallbackInfoReturnable<Boolean> cir){
        PlayerComponent component = InitializeComponents.PLAYER.get((ServerPlayerEntity) (Object) this);
        if (component.hasBeenCaptured() || component.isBeingCaptured()){
            cir.setReturnValue(true);
        }
    }

    @Redirect(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerEntity;setCameraEntity(Lnet/minecraft/entity/Entity;)V"))
    private void dontChangeTargets(ServerPlayerEntity instance, Entity entity){
        PlayerComponent component = InitializeComponents.PLAYER.get((ServerPlayerEntity) (Object) this);
        if (!component.hasBeenCaptured() && !component.isBeingCaptured()){
            instance.setCameraEntity(entity);
        }
    }
}
