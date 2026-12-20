package annina.mixin.rain;

import annina.init.BackroomsLevels;
import net.minecraft.entity.LightningEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightningEntity.class)
public abstract class LightningSkyLightingUpLightningEntity {
    @Inject(method = "spawnFire", at = @At("HEAD"), cancellable = true)
    private void annina$preventStationFire(int attempts, CallbackInfo ci) {
        if (((LightningEntity) (Object) this).getWorld().getRegistryKey() == BackroomsLevels.LEVEL324_WORLD_KEY) ci.cancel();
    }
}
