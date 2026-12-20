package annina.entity.ai.goals;

import annina.cca_stuff.InitializeComponents;
import annina.cca_stuff.SkinWalkerComponent;
import annina.entity.custom.SkinWalkerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.util.math.BlockPos;

public class FinalFormAttackGoal extends MeleeAttackGoal {
    private final SkinWalkerComponent component;

    public FinalFormAttackGoal(SkinWalkerEntity entity) {
        super(entity, 1.15, false);
        this.component = InitializeComponents.SKIN_WALKER.get(entity);
    }

    @Override
    public boolean canStart() {
        if (!component.isInTrueForm() || component.shouldBeginRelease()) return false;
        LivingEntity target = mob.getTarget();
        if (target == null || !target.isAlive()) {
            if (mob.getNavigation().isIdle()) moveToLastKnownLocation();
            return false;
        }
        return super.canStart();
    }

    @Override
    public boolean shouldContinue() {
        return !component.shouldBeginRelease() && super.shouldContinue();
    }

    private void moveToLastKnownLocation() {
        BlockPos pos = this.component.getLastKnownTargetLocation();

        if(pos != null){
            this.mob.getNavigation().startMovingTo(pos.getX(), pos.getY(), pos.getZ(), 1.0);
        }
    }


}
