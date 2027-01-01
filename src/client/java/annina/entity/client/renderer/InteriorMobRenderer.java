package annina.entity.client.renderer;

import annina.SPBRevamped;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** 每种实体各有图集、骨骼和控制器。飞蛾审稿工程按放大比例绘制，运行时按翼展等比缩放。 */
public final class InteriorMobRenderer<T extends MobEntity & GeoEntity> extends GeoEntityRenderer<T> {
    public InteriorMobRenderer(EntityRendererFactory.Context context, String name, float scale, float radius) {
        super(context, new Model<>(name));
        withScale(scale);
        shadowRadius = radius;
    }

    private static final class Model<T extends MobEntity & GeoEntity> extends GeoModel<T> {
        private final Identifier geometry;
        private final Identifier texture;
        private final Identifier animations;

        Model(String name) {
            geometry = Identifier.of(SPBRevamped.MOD_ID, "geo/entity/" + name + ".geo.json");
            texture = Identifier.of(SPBRevamped.MOD_ID, "textures/entity/" + name + ".png");
            animations = Identifier.of(SPBRevamped.MOD_ID, "animations/entity/" + name + ".animation.json");
        }

        @Override public Identifier getModelResource(T entity) { return geometry; }
        @Override public Identifier getTextureResource(T entity) { return texture; }
        @Override public Identifier getAnimationResource(T entity) { return animations; }
    }
}
