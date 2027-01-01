package annina.mixin;

import annina.init.BackroomsLevels;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LivingEntity.class)
public class LivingEntityMixin {

    /**
     * 原版 baseTick 已检查水下呼吸、旁观和创造免疫，只有确实需要扣气时才会调用此方法。
     * 第 7 层每十次保留一次原版耗气计算，仍尊重呼吸附魔。空气耗尽后恢复原版 -20 判伤节奏。
     * 不改最大气量及同步字段，离层无需再恢复属性，其他维度与非玩家实体完全不受影响。
     */
    @org.spongepowered.asm.mixin.injection.Inject(method = "getNextAirUnderwater(I)I", at = @At("HEAD"), cancellable = true)
    private void annina$seaAir(int air, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Integer> result) {
        if ((Object) this instanceof net.minecraft.entity.player.PlayerEntity player
                && player.getWorld().getRegistryKey() == BackroomsLevels.LEVEL7_WORLD_KEY
                && air > 0 && player.age % 10 != 0) result.setReturnValue(air);
    }

    @Redirect(method = "fall", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerWorld;spawnParticles(Lnet/minecraft/particle/ParticleEffect;DDDIDDDD)I"))
    private <T extends ParticleEffect> int noFallParticles(ServerWorld instance, T particle, double x, double y, double z, int count, double deltaX, double deltaY, double deltaZ, double speed){
        if(!BackroomsLevels.isInBackrooms(instance.getRegistryKey())){
            return instance.spawnParticles(particle, x, y, z, count, deltaX, deltaY, deltaZ, speed);
        }

        return 0;

    }
}
