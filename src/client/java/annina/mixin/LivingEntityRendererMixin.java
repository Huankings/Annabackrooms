package annina.mixin;

import annina.cca_stuff.InitializeComponents;
import annina.cca_stuff.SmilerComponent;
import annina.entity.custom.SmilerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<T extends LivingEntity, M extends EntityModel<T>> {
    // 1.21.1 用单个 ARGB 整数传色。只修改笑魇的不透明度，保留 RGB 与其他实体参数。
    @org.spongepowered.asm.mixin.injection.ModifyArg(
            method = "render(Lnet/minecraft/entity/LivingEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/model/EntityModel;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;III)V"),
            index = 4)
    private int annina$fadeSmiler(int color, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) LivingEntity entity) {
        if (!(entity instanceof SmilerEntity)) return color;
        float alpha = InitializeComponents.SMILER.get(entity).getOpacity();
        return color & 0xFFFFFF | (Math.round((color >>> 24) * Math.clamp(alpha, 0f, 1f)) << 24);
    }
}
