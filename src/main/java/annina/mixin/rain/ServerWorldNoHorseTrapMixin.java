package annina.mixin.rain;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import annina.init.BackroomsLevels;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.SkeletonHorseEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerWorld.class)
public class ServerWorldNoHorseTrapMixin {
    @WrapOperation(method = "tickChunk", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerWorld;spawnEntity(Lnet/minecraft/entity/Entity;)Z"))
    public boolean spbrevamped$noHorseTrapsInBackroomsLevel(ServerWorld instance, Entity entity, Operation<Boolean> original) {
        if (entity instanceof SkeletonHorseEntity && instance.getRegistryKey() == BackroomsLevels.LEVEL324_WORLD_KEY) {
            return false;
        }

        return original.call(instance, entity);
    }
}
