package annina.mixin.renderlayer;

import foundry.veil.impl.client.render.dynamicbuffer.DynamicBufferManger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Veil 1.0.0.150 的动态帧缓冲使用游标记录本帧已经借出的数量。若本帧合成过画面，
 * 随后因换层切换 VHS 附件、窗口缩放或资源重载删除整个池，原实现只清空列表而保留游标。
 * 这会使下一次取用从错误的下标开始，或在帧末 clear() 的 listIterator(旧游标) 处越界。
 */
@Mixin(value = DynamicBufferManger.class, remap = false)
public abstract class VeilDynamicBufferMixin {
    @Shadow private int dynamicFboPointer;

    @Inject(method = "deleteFramebuffers()V", at = @At("TAIL"))
    private void annina$resetReleasedBufferCursor(CallbackInfo ci) {
        // 仅在 Veil 自己释放完全部附件后复位。同帧中仍在使用的缓冲、正常帧末回收和阴影通道都不改动。
        dynamicFboPointer = 0;
    }
}
