package annina.mixin.lightshadows;

import foundry.veil.api.client.render.light.renderer.IndirectLightRenderer;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL30C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = IndirectLightRenderer.class, remap = false)
public abstract class IndirectLightRendererMixin {
    // Veil 1.0.0.150 用 glMapBufferRange 的标志调用了 glMapBuffer，
    // 更新全量光源时会报 GL_INVALID_ENUM，导致刚进入层级时周围没有灯光。
    @ModifyArg(method = "updateAllLights", at = @At(value = "INVOKE",
            target = "Lorg/lwjgl/opengl/GL42C;glMapBuffer(IIJLjava/nio/ByteBuffer;)Ljava/nio/ByteBuffer;"), index = 1)
    private int backrooms$writeAccess(int mode) {
        return mode == GL30C.GL_MAP_WRITE_BIT ? GL15C.GL_WRITE_ONLY : mode;
    }
}
