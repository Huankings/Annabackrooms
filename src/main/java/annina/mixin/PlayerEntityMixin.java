package annina.mixin;

import annina.cca_stuff.InitializeComponents;
import annina.cca_stuff.PlayerComponent;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntity.class)
public abstract class PlayerEntityMixin extends Entity {

    protected PlayerEntityMixin(EntityType<? extends LivingEntity> entityType, World world) {
        super(entityType, world);
    }

    // 1.21.1 的 AFTER_DAMAGE 参数仍未扣除护甲、附魔和吸收生命。仅围绕原版实际写入红心的
    // 那次调用取差值，保留其他模组的处理链，避免把后续游戏事件引起的二次伤害再算进第一击。
    @WrapOperation(method = "applyDamage(Lnet/minecraft/entity/damage/DamageSource;F)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/PlayerEntity;setHealth(F)V"))
    private void annina$actualDamage(PlayerEntity player, float health, Operation<Void> original,
                                    @Local(argsOnly = true) DamageSource source) {
        float before = player.getHealth();
        original.call(player, health);
        if (player instanceof ServerPlayerEntity && player.isAlive()) {
            float lost = before - player.getHealth();
            if (lost > 0) InitializeComponents.MOOD.get(player).onHealthLost(source, lost);
        }
    }

    @Inject(method = "tick", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/player/PlayerEntity;noClip:Z", ordinal = 0, shift = At.Shift.AFTER))
    private void enableNoclip(CallbackInfo ci) {
        PlayerComponent playerComponent = InitializeComponents.PLAYER.get(this);

        if (playerComponent.shouldNoClip()) {
            this.noClip = playerComponent.shouldNoClip();
        }
    }

}
