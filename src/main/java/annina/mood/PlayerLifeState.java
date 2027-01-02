package annina.mood;

import annina.cca_stuff.InitializeComponents;
import net.minecraft.entity.player.PlayerEntity;

/** 仅描述需要参与理智玩法的存活状态，不改变原版模式、怪物索敌、集体过层或体力规则。 */
public final class PlayerLifeState {
    private PlayerLifeState() {}

    public static boolean participates(PlayerEntity player) {
        if (player == null || !player.isAlive() || player.isRemoved()) return false;
        return !player.isSpectator() && !player.isCreative()
                || InitializeComponents.MOOD.get(player).hasAliveOverride();
    }
}
