package annina.mixin.respawnsystem;

import annina.init.BackroomsLevels;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerEntity.class)
public abstract class PlayerManagerMixin {
    // 仅拦截死亡重生。保持主世界床位不变，逃出后室时仍可使用原版重生目标。
    @Inject(method = "getRespawnTarget", at = @At("HEAD"), cancellable = true)
    private void annina$respawnInCurrentLevel(boolean alive, TeleportTarget.PostDimensionTransition after,
                                             CallbackInfoReturnable<TeleportTarget> cir) {
        ServerPlayerEntity player = (ServerPlayerEntity) (Object) this;
        ServerWorld world = player.getServerWorld();
        if (alive || !BackroomsLevels.isInBackrooms(world.getRegistryKey())) return;
        Vec3d destination = player.getLastDeathPos()
                .filter(death -> death.dimension().equals(world.getRegistryKey()) && death.pos().getY() >= 0)
                // 不在水中、空中或实心墙里重复死亡。无法安全站立时回到本层入口。
                .map(death -> death.pos())
                .filter(pos -> world.getFluidState(pos).isEmpty()
                        && !world.getBlockState(pos.down()).getCollisionShape(world, pos.down()).isEmpty())
                .map(pos -> pos.toBottomCenterPos())
                .filter(pos -> world.isSpaceEmpty(new Box(pos.x - 0.3, pos.y, pos.z - 0.3,
                        pos.x + 0.3, pos.y + 1.8, pos.z + 0.3)))
                .orElseGet(() -> BackroomsLevels.getCurrentLevelsOrigin(world.getRegistryKey()));
        cir.setReturnValue(new TeleportTarget(world, destination, Vec3d.ZERO, player.getYaw(), player.getPitch(), after));
    }
}
