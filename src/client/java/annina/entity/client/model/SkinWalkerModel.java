package annina.entity.client.model;

import annina.SPBRevamped;
import annina.cca_stuff.InitializeComponents;
import annina.cca_stuff.SkinWalkerComponent;
import annina.entity.custom.SkinWalkerEntity;
import annina.entity.ik.model.GeckoLib.GeoModelAccessor;
import annina.entity.client.appearance.SkinWalkerAppearance;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

public class SkinWalkerModel extends GeoModel<SkinWalkerEntity> {
	private final Identifier SLIM_MODEL = Identifier.of(SPBRevamped.MOD_ID, "geo/entity/skin_walker_slim.geo.json");
	private final Identifier DEFAULT_MODEL = Identifier.of(SPBRevamped.MOD_ID, "geo/entity/skin_walker_default.geo.json");
	private final Identifier FINAL_MODEL = Identifier.of(SPBRevamped.MOD_ID, "geo/entity/skin_walker_final_default.geo.json");

	private final Identifier PLACEHOLDER_TEXTURE = Identifier.of(SPBRevamped.MOD_ID, "textures/entity/skinwalker/placeholder.png");

	private final Identifier ANIMATION = Identifier.of(SPBRevamped.MOD_ID, "animations/entity/skinwalker.animation.json");

	@Override
	public void setCustomAnimations(SkinWalkerEntity animatable, long instanceId, AnimationState<SkinWalkerEntity> animationState) {
		super.setCustomAnimations(animatable, instanceId, animationState);
		SkinWalkerComponent component = InitializeComponents.SKIN_WALKER.get(animatable);

		if(component.isInTrueForm()) {
			animatable.tickComponentsClient(animatable, new GeoModelAccessor(this));
		}
	}

	@Override
	public Identifier getModelResource(SkinWalkerEntity animatable) {
		SkinWalkerComponent component = InitializeComponents.SKIN_WALKER.get(animatable);

		if(!component.isInTrueForm()) {
			// 撕裂开始时保持同一份手臂类型，避免追踪范围变化导致细手臂忽然变粗。
			return SkinWalkerAppearance.of(animatable).resolve(animatable).model() == SkinTextures.Model.SLIM
					? SLIM_MODEL : DEFAULT_MODEL;
		}

		return FINAL_MODEL;
	}

	@Override
	public Identifier getTextureResource(SkinWalkerEntity animatable) {
		SkinWalkerComponent component = InitializeComponents.SKIN_WALKER.get(animatable);
		return component.getTargetPlayerUUID() == null ? PLACEHOLDER_TEXTURE
				: SkinWalkerAppearance.of(animatable).resolve(animatable).texture();
	}

	@Override
	public Identifier getAnimationResource(SkinWalkerEntity animatable) {
		return ANIMATION;
	}

}
