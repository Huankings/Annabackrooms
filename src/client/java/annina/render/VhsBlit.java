package annina.render;

import annina.SPBRevamped;
import annina.compat.modmenu.ConfigStuff;
import annina.init.BackroomsLevels;
import foundry.veil.api.client.registry.PostPipelineStageRegistry;
import foundry.veil.api.client.render.post.PostPipeline;
import foundry.veil.api.client.render.post.stage.BlitPostStage;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

/** 只在本体的 VHS 管线中使用。重载时由 Veil 连同原始阶段重新解码。 */
public final class VhsBlit implements PostPipeline {
    private static final PostPipelineStageRegistry.PipelineType<VhsBlit> TYPE =
            new PostPipelineStageRegistry.PipelineType<>(BlitPostStage.CODEC.xmap(VhsBlit::new, stage -> stage.blit));
    private static final Identifier BLOOM = Identifier.of(SPBRevamped.MOD_ID, "everything_wbloom");
    private static final Identifier POST = Identifier.of("veil", "post");
    private static boolean water, cones, glitch;
    private final BlitPostStage blit;
    private final BlitPostStage withoutCones, direct, directWithoutCones, halfResolution;

    public static void register() {
        Registry.register(PostPipelineStageRegistry.REGISTRY, Identifier.of(SPBRevamped.MOD_ID, "vhs_blit"), TYPE);
    }

    // 渲染线程在每次 VHS 合成开始前获取一次快照，保证生产者与下游读到同一帧的状态。
    public static void prepare(World world, float glitchTime) {
        water = world.getRegistryKey() == BackroomsLevels.POOLROOMS_WORLD_KEY;
        cones = world.getRegistryKey() == BackroomsLevels.LEVEL324_WORLD_KEY && ConfigStuff.enableVolumetricLight;
        glitch = glitchTime > 0;
    }

    private VhsBlit(BlitPostStage blit) {
        this.blit = blit;
        String path = blit.getShaderId().getPath();
        boolean vhs = path.equals("vhs/vhs_post");
        withoutCones = vhs ? route(BLOOM, blit.getOut()) : blit;
        direct = vhs ? route(blit.getIn(), POST) : blit;
        directWithoutCones = vhs ? route(BLOOM, POST) : blit;
        halfResolution = path.equals("vhs/ssao") ? route(blit.getIn(), Identifier.of(SPBRevamped.MOD_ID, "ssao_half")) : blit;
    }

    private BlitPostStage route(Identifier input, Identifier output) {
        return new BlitPostStage(blit.getShaderId(), blit.getUniforms(), input, output, blit.clearOut());
    }

    @Override
    public void apply(Context context) {
        switch (blit.getShaderId().getPath()) {
            case "vhs/ssao" -> (ConfigStuff.renderProfile == ConfigStuff.RenderProfile.ORIGINAL ? blit : halfResolution).apply(context);
            case "vhs/water" -> { if (water) blit.apply(context); }
            case "vhs/light_cone" -> { if (cones) blit.apply(context); }
            case "vhs/vhs_post" -> {
                // 无故障效果时跳过中转贴图，未绘制光锥时直接读取泛光结果。
                BlitPostStage stage = glitch ? (cones ? blit : withoutCones) : (cones ? direct : directWithoutCones);
                stage.apply(context);
            }
            case "vhs/glitch" -> { if (glitch) blit.apply(context); }
            default -> blit.apply(context);
        }
    }

    @Override
    public PostPipelineStageRegistry.PipelineType<?> getType() { return TYPE; }
}
