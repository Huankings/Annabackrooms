package annina.mixin;

import annina.SPBRevamped;
import annina.SPBRevampedClient;
import annina.compat.modmenu.ConfigStuff;
import annina.render.ShadowMapRenderer;
import annina.render.camera.CameraRoll;
import annina.render.camera.CutsceneManager;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import foundry.veil.api.client.render.VeilRenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Unique private static final Identifier SHADOW_SOLID = Identifier.of(SPBRevamped.MOD_ID, "shadowmap/rendertype_solid");
    @Unique private static final Identifier SHADOW_ENTITY = Identifier.of(SPBRevamped.MOD_ID, "shadowmap/rendertype_entity");
    @Unique private static final Identifier WARP_ENTITY = Identifier.of(SPBRevamped.MOD_ID, "warp_player");
    @Unique private static final Identifier TERRAIN = Identifier.of(SPBRevamped.MOD_ID, "warp_solid");
    @Unique private Quaternionf backrooms$lastRotation;

    @Inject(method = "renderWorld", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/GameRenderer;tiltViewWhenHurt(Lnet/minecraft/client/util/math/MatrixStack;F)V"))
    private void backrooms$cameraRoll(RenderTickCounter counter, CallbackInfo ci, @Local MatrixStack matrices) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        // 单次门槛换向与普通 VHS 摇镜独立。仅当前第一人称相机过门时插值，不影响旁观他人的镜头。
        if (client.getCameraEntity() == client.player && client.options.getPerspective() == Perspective.FIRST_PERSON) {
            float roll = annina.render.DeepAtmosphere.roll(counter.getTickDelta(false));
            if (roll != 0) matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(roll));
        }
        if (!SPBRevampedClient.shouldRenderCameraEffect()) return;
        CutsceneManager cutscene = SPBRevampedClient.getCutsceneManager();
        if (cutscene.isPlaying) {
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(cutscene.cameraRotZ));
        } else if (ConfigStuff.enableRealCamera && client.getCameraEntity() == client.player) {
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(CameraRoll.doCameraRoll(client.player, counter.getTickDelta(false))));
        }
    }

    // 1.21 直接使用相机四元数，球面插值避免视角越过 ±180° 时反向旋转。
    @ModifyExpressionValue(method = "renderWorld", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/Camera;getRotation()Lorg/joml/Quaternionf;"))
    private Quaternionf backrooms$smoothRotation(Quaternionf rotation) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!SPBRevampedClient.shouldRenderCameraEffect() || !ConfigStuff.enableSmoothCamera
                || client.options.getPerspective() != Perspective.FIRST_PERSON || SPBRevampedClient.getCutsceneManager().isPlaying) {
            backrooms$lastRotation = null;
            return rotation;
        }
        if (backrooms$lastRotation == null) backrooms$lastRotation = new Quaternionf(rotation);
        float delta = client.getRenderTickCounter().getLastFrameDuration();
        float amount = 1f - (float) Math.pow(Math.max(0.001f, 1f - ConfigStuff.cameraSmoothing), delta);
        return new Quaternionf(backrooms$lastRotation.slerp(rotation, Math.clamp(amount, 0.01f, 1f)));
    }

    @Inject(method = "bobView", at = @At("TAIL"))
    private void backrooms$viewBobbing(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
        SPBRevampedClient.cameraBobOffset = matrices.peek().getPositionMatrix().getTranslation(new org.joml.Vector3f());
    }

    @Inject(method = {"getRenderTypeSolidProgram", "getRenderTypeCutoutProgram", "getRenderTypeCutoutMippedProgram"},
            at = @At("HEAD"), cancellable = true)
    private static void backrooms$terrain(CallbackInfoReturnable<ShaderProgram> cir) {
        if (ShadowMapRenderer.isRenderingShadowMap()) backrooms$shader(SHADOW_SOLID, cir);
        else if (SPBRevampedClient.isInBackrooms() && SPBRevampedClient.shouldRenderCameraEffect()) backrooms$shader(TERRAIN, cir);
    }

    @Inject(method = {"getRenderTypeEntityTranslucentProgram", "getRenderTypeEntitySolidProgram",
            "getRenderTypeEntityCutoutProgram", "getRenderTypeEntityCutoutNoNullProgram", "getRenderTypeEntityTranslucentCullProgram"},
            at = @At("HEAD"), cancellable = true)
    private static void backrooms$entity(CallbackInfoReturnable<ShaderProgram> cir) {
        if (ShadowMapRenderer.isRenderingShadowMap()) backrooms$shader(SHADOW_ENTITY, cir);
        else if (SPBRevampedClient.shouldRenderWarp) backrooms$shader(WARP_ENTITY, cir);
    }

    @Unique
    private static void backrooms$shader(Identifier id, CallbackInfoReturnable<ShaderProgram> cir) {
        var shader = VeilRenderSystem.renderer().getShaderManager().getShader(id);
        if (shader != null) cir.setReturnValue(shader.toShaderInstance());
    }

    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    private void backrooms$hideHand(CallbackInfo ci) {
        if (SPBRevampedClient.getCutsceneManager().isPlaying) ci.cancel();
    }

    @ModifyExpressionValue(method = "updateCrosshairTarget", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;getBlockInteractionRange()D"),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;getEntityInteractionRange()D")})
    private double backrooms$targetDistance(double distance) {
        return SPBRevampedClient.isInBackrooms() ? Math.max(6.0, distance) : distance;
    }
}
