package annina.mixin.lightshadows;

import annina.SPBRevamped;
import annina.SPBRevampedClient;
import annina.compat.modmenu.ConfigStuff;
import annina.init.BackroomsLevels;
import annina.render.ShadowMapRenderer;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.light.renderer.LightRenderer;
import foundry.veil.api.client.render.shader.VeilShaders;
import foundry.veil.api.client.render.shader.program.ShaderProgram;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = LightRenderer.class, remap = false)
public abstract class LightRendererMixin {
    @Unique private static final Identifier BACKROOMS_POINT = Identifier.of(SPBRevamped.MOD_ID, "light/point");

    // 保留 Veil 的光源剔除和动态附件绑定，只替换 Level 0 需要墙体遮光的片元程序。
    @ModifyExpressionValue(method = "applyShader", at = @At(value = "INVOKE",
            target = "Lfoundry/veil/api/client/render/VeilRenderSystem;getShader()Lfoundry/veil/api/client/render/shader/program/ShaderProgram;"))
    private ShaderProgram backrooms$pointShadow(ShaderProgram standard) {
        if (standard == null || !VeilShaders.LIGHT_POINT.equals(standard.getName())
                || !ConfigStuff.enableShadows || !SPBRevampedClient.shouldRenderCameraEffect()
                || SPBRevampedClient.camera == null || SPBRevampedClient.getCutsceneManager().fall
                || !SPBRevampedClient.isInLevel(BackroomsLevels.LEVEL0_BACKROOMS_LEVEL)
                || !ShadowMapRenderer.hasLevel0Shadow()) return standard;
        ShaderProgram program = VeilRenderSystem.renderer().getShaderManager().getShader(BACKROOMS_POINT);
        if (program == null) return standard;
        var pos = SPBRevampedClient.camera.getPos();
        program.setMatrix("viewMatrix", ShadowMapRenderer.createShadowModelView(pos.x, pos.y, pos.z, true).peek().getPositionMatrix());
        program.setMatrix("orthographMatrix", ShadowMapRenderer.createProjMat());
        return program;
    }
}
