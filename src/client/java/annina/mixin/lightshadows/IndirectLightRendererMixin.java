package annina.mixin.lightshadows;

import foundry.veil.api.client.render.light.renderer.IndirectLightRenderer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL40C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.ByteBuffer;

@Mixin(value = IndirectLightRenderer.class, remap = false)
public abstract class IndirectLightRendererMixin {
    @Unique private final ByteBuffer backrooms$commands = BufferUtils.createByteBuffer(256 * 20);
    @Unique private long backrooms$firstOffset;

    // Veil 1.0.0.150 的 CPU 剔除分支在同一个绑定内逐灯写入连续的五整数命令。
    // 只合并完整命令，保持顺序。另一处分散写入的 4 字节 baseInstance 仍由 Veil 管理。
    @WrapOperation(method = "updateVisibility", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lorg/lwjgl/opengl/GL42C;glBufferSubData(IJLjava/nio/ByteBuffer;)V"))
    private void backrooms$batch(int target, long offset, ByteBuffer data, Operation<Void> original) {
        if (target != GL40C.GL_DRAW_INDIRECT_BUFFER || data.remaining() != 20) {
            backrooms$flush();
            original.call(target, offset, data);
            return;
        }
        if (offset != backrooms$firstOffset + backrooms$commands.position() || !backrooms$commands.hasRemaining()) {
            backrooms$flush();
        }
        if (backrooms$commands.position() == 0) backrooms$firstOffset = offset;
        backrooms$commands.put(backrooms$commands.position(), data, data.position(), 20);
        backrooms$commands.position(backrooms$commands.position() + 20);
    }

    @Inject(method = "updateVisibility", at = @At("RETURN"))
    private void backrooms$finish(CallbackInfoReturnable<Integer> cir) {
        backrooms$flush();
    }

    @Unique
    private void backrooms$flush() {
        if (backrooms$commands.position() == 0) return;
        try {
            GL15C.glBufferSubData(GL40C.GL_DRAW_INDIRECT_BUFFER, backrooms$firstOffset, backrooms$commands.flip());
        } finally {
            backrooms$commands.clear();
        }
    }

    // Veil 1.0.0.150 用 glMapBufferRange 的标志调用了 glMapBuffer，
    // 更新全量光源时会报 GL_INVALID_ENUM，导致刚进入层级时周围没有灯光。
    @ModifyArg(method = "updateAllLights", at = @At(value = "INVOKE",
            target = "Lorg/lwjgl/opengl/GL42C;glMapBuffer(IIJLjava/nio/ByteBuffer;)Ljava/nio/ByteBuffer;"), index = 1)
    private int backrooms$writeAccess(int mode) {
        return mode == GL30C.GL_MAP_WRITE_BIT ? GL15C.GL_WRITE_ONLY : mode;
    }
}
