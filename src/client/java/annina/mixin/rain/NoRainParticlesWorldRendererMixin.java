package annina.mixin.rain;

import annina.SPBRevampedClient;
import annina.init.BackroomsLevels;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public abstract class NoRainParticlesWorldRendererMixin {
    @Inject(method = "tickRainSplashing", at = @At("HEAD"))
    private void annina$trackLightning(Camera camera, CallbackInfo ci) {
        ClientWorld world = MinecraftClient.getInstance().world;
        SPBRevampedClient.isLightning = world != null && world.getRegistryKey() == BackroomsLevels.LEVEL324_WORLD_KEY
                && camera.getPos().y > 20 && world.getLightningTicksLeft() > 0;
    }

    @WrapOperation(method = "tickRainSplashing", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/world/ClientWorld;addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)V"))
    private void annina$skipStationRainSplash(ClientWorld world, ParticleEffect particles, double x, double y, double z,
                                              double vx, double vy, double vz, Operation<Void> original) {
        if (world.getRegistryKey() != BackroomsLevels.LEVEL324_WORLD_KEY) {
            original.call(world, particles, x, y, z, vx, vy, vz);
        }
    }

    @WrapOperation(method = "renderWeather", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/client/render/BufferBuilder;vertex(FFF)Lnet/minecraft/client/render/VertexConsumer;", ordinal = 0),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/render/BufferBuilder;vertex(FFF)Lnet/minecraft/client/render/VertexConsumer;", ordinal = 1)
    })
    private VertexConsumer annina$tiltStationRain(BufferBuilder buffer, float x, float y, float z, Operation<VertexConsumer> original) {
        if (SPBRevampedClient.isInLevel(BackroomsLevels.LEVEL324_BACKROOMS_LEVEL)) {
            return original.call(buffer, x + 1.0f, y, z + 2.0f);
        }
        return original.call(buffer, x, y, z);
    }
}
