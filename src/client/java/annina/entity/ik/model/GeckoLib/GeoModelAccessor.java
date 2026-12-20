package annina.entity.ik.model.GeckoLib;

import annina.entity.ik.model.BoneAccessor;
import annina.entity.ik.model.ModelAccessor;
import annina.entity.ik.util.PrAnCommonClass;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.model.GeoModel;

import java.util.Optional;

public class GeoModelAccessor implements ModelAccessor {
    private final GeoModel<? extends GeoAnimatable> model;

    public GeoModelAccessor(GeoModel<? extends GeoAnimatable> model) {
        this.model = model;
    }

    @Override
    public Optional<BoneAccessor> getBone(String boneName) {
        Optional<GeoBone> optionalGeoBone = this.model.getBone(boneName);

        if (optionalGeoBone.isEmpty()) {
            PrAnCommonClass.throwInDevOnly(new IllegalArgumentException("Bone not found: " + boneName));
            return Optional.empty();
        }

        GeoBone bone = optionalGeoBone.get();

        return bone instanceof BoneAccessor accessor ? Optional.of(accessor) : Optional.empty();
    }
}
