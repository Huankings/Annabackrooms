package annina.mixin.rain;

import annina.init.BackroomsLevels;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(World.class)
public abstract class AlwaysRainLevelPropertiesMixin {
    // 从当前世界读取维度，不修改主世界共享的天气计时器，专服和客户端保持一致。
    @Inject(method = {"getRainGradient", "getThunderGradient"}, at = @At("HEAD"), cancellable = true)
    private void annina$level324Storm(float tickDelta, CallbackInfoReturnable<Float> cir) {
        World world = (World) (Object) this;
        if (world.getRegistryKey() == BackroomsLevels.LEVEL324_WORLD_KEY) cir.setReturnValue(1.0F);
    }
}
