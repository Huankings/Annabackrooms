package annina.entity.ai.goals;

import annina.cca_stuff.InitializeComponents;
import annina.cca_stuff.SkinWalkerComponent;
import annina.entity.custom.SkinWalkerEntity;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;

public class FinalFormWanderGoal extends WanderAroundFarGoal {
    private final SkinWalkerComponent component;

    public FinalFormWanderGoal(SkinWalkerEntity entity, double d) {
        super(entity, d);
        this.component = InitializeComponents.SKIN_WALKER.get(entity);
    }

    @Override
    public boolean canStart() {
        return super.canStart() && component.isInTrueForm() && component.isIdle();
    }
}
