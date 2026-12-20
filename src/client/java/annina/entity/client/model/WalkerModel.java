package annina.entity.client.model;

import annina.SPBRevamped;
import annina.entity.custom.WalkerEntity;
import annina.entity.ik.model.GeckoLib.GeoModelAccessor;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
/**
 * Original model base by ShadowZecro <br>
 * Colored by VoidAtomicX <br>
 * Head reworked with the help of Jarton
 */
public class WalkerModel extends GeoModel<WalkerEntity> {
	// 步态由 IK 计算，仍提供有效的空动画资源供 GeckoLib 查询。
	private static final Identifier ANIMATION = Identifier.of(SPBRevamped.MOD_ID, "animations/entity/empty.animation.json");
	private final Identifier MODEL = Identifier.of(SPBRevamped.MOD_ID, "geo/entity/walker.geo.json");
	private final Identifier TEXTURES = Identifier.of(SPBRevamped.MOD_ID, "textures/entity/walker/walker.png");


	@Override
	public void setCustomAnimations(WalkerEntity animatable, long instanceId, AnimationState<WalkerEntity> animationState) {
		super.setCustomAnimations(animatable, instanceId, animationState);

		animatable.tickComponentsClient(animatable, new GeoModelAccessor(this));
	}

	@Override
	public Identifier getModelResource(WalkerEntity animatable) {
		return MODEL;
	}

	@Override
	public Identifier getTextureResource(WalkerEntity animatable) {
		return TEXTURES;
	}

	@Override
	public Identifier getAnimationResource(WalkerEntity animatable) {
		return ANIMATION;
	}

}