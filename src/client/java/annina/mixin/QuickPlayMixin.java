package annina.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.QuickPlay;
import net.minecraft.server.integrated.IntegratedServerLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 只处理启动参数指定的单人存档。1.21.1 首次资源加载结束时，启动回调仍位于启动画面的渲染栈内。
 * 原版单人加载器会同步绘制进度界面，直接进入会在 Veil 1.0.0.150 同一帧内再次 beginFrame。
 * 嵌套帧提前结束后，外层 endFrame 又释放一次 ImGui 上下文，之后的 GLFW 按键回调可能原生崩溃。
 */
@Mixin(QuickPlay.class)
public abstract class QuickPlayMixin {
    @WrapOperation(method = "startSingleplayer(Lnet/minecraft/client/MinecraftClient;Ljava/lang/String;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/integrated/IntegratedServerLoader;start(Ljava/lang/String;Ljava/lang/Runnable;)V"))
    private static void backrooms$queueQuickPlay(IntegratedServerLoader loader, String name,
                                                 Runnable onCancel, Operation<Void> original) {
        // send 即使在客户端线程上也会排队。下一次 runTasks 位于 Veil 开帧前，允许加载器安全地绘制子帧。
        // execute 在同线程会立刻执行，不能用于这里。保留原存档检查、取消回调和其余模组的包装链。
        MinecraftClient.getInstance().send(() -> original.call(loader, name, onCancel));
    }
}
