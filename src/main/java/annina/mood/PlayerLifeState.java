package annina.mood;

import annina.cca_stuff.InitializeComponents;
import annina.init.BackroomsLevels;
import net.minecraft.entity.player.PlayerEntity;

/** 理智和后室视角限制共用同一套存活判定，不改变原版模式、怪物索敌、集体过层或体力规则。 */
public final class PlayerLifeState {
    private PlayerLifeState() {}

    public static boolean participates(PlayerEntity player) {
        if (player == null || !player.isAlive() || player.isRemoved()) return false;
        return !player.isSpectator() && !player.isCreative()
                || InitializeComponents.MOOD.get(player).hasAliveOverride();
    }

    /** 只看本人的存活身份，不能用窃皮者替身或过场摄像机代替玩家。豁免不会暂停理智计算。 */
    public static boolean restrictsView(PlayerEntity player) {
        return player != null && BackroomsLevels.isInBackrooms(player.getWorld().getRegistryKey())
                && participates(player) && !InitializeComponents.PLAYER.get(player).isViewExempt();
    }
}
