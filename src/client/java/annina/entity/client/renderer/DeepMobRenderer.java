package annina.entity.client.renderer;

import annina.SPBRevamped;
import annina.entity.deep.DeepCreature;
import annina.entity.deep.DeepSpecies;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** 仅客户端加载 GeckoLib 模型。轮廓缩放只在此执行一次，不改变服务器上已经确定的碰撞体。 */
public final class DeepMobRenderer extends GeoEntityRenderer<DeepCreature> {
    private final DeepSpecies species;

    public DeepMobRenderer(EntityRendererFactory.Context context, DeepSpecies species) {
        super(context, new Model(species));
        this.species = species;
        withScale(species.scale);
        shadowRadius = species.marine() || species == DeepSpecies.GUIDE ? 0 : species.width * .35f;
        if (species != DeepSpecies.GUIDE && species != DeepSpecies.CRAWLER)
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override protected int getBlockLight(DeepCreature entity, BlockPos pos) {
        return species == DeepSpecies.GUIDE ? 15 : super.getBlockLight(entity, pos);
    }

    @Override public boolean shouldRender(DeepCreature entity, Frustum frustum, double x, double y, double z) {
        // 长尾和口部超过躯干的碰撞体，视锥裁剪需覆盖动画中的最大延伸范围。
        if (species == DeepSpecies.DEEP || species == DeepSpecies.WRANGLER) {
            return entity.shouldRender(x, y, z) && frustum.isVisible(entity.getBoundingBox().expand(species == DeepSpecies.DEEP ? 15 : 10));
        }
        return super.shouldRender(entity, frustum, x, y, z);
    }

    private static final class Model extends GeoModel<DeepCreature> {
        private final Identifier geo, skin, variant, animation;

        private Model(DeepSpecies s) {
            geo = Identifier.of(SPBRevamped.MOD_ID, "geo/entity/" + s.id + ".geo.json");
            skin = Identifier.of(SPBRevamped.MOD_ID, "textures/entity/" + s.id + ".png");
            animation = Identifier.of(SPBRevamped.MOD_ID, "animations/entity/" + s.id + ".animation.json");
            variant = switch (s) {
                case CRAWLER -> Identifier.of(SPBRevamped.MOD_ID, "textures/entity/camo_crawler_shale.png");
                case SPIDER -> Identifier.of(SPBRevamped.MOD_ID, "textures/entity/cave_arachnid_calcite.png");
                default -> skin;
            };
        }

        @Override public Identifier getModelResource(DeepCreature entity) { return geo; }
        @Override public Identifier getTextureResource(DeepCreature entity) { return entity.alternate() ? variant : skin; }
        @Override public Identifier getAnimationResource(DeepCreature entity) { return animation; }
    }
}
