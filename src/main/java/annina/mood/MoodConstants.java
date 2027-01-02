package annina.mood;

/**
 * 理智相关的玩法数值集中在这里。除明确标注时间、格数的项外，一律用比例表示，
 * 例如 0.25 表示增加或扣除 25 个百分点，和玩家当前剩余量无关。
 */
public final class MoodConstants {
    /** 原版每个游戏秒的逻辑刻数。使用逻辑时间，单机暂停、离线都不补算消耗。 */
    public static final int TICKS_PER_SECOND = 20;
    /** 可达到的最低理智；触底后由服务端触发原版死亡。 */
    public static final double MIN = 0.0;
    /** 正常满值，也是主世界自然恢复的终点和 HUD 满条的基准。 */
    public static final double FULL = 1.0;
    /** 饮用杏仁水和管理员命令能达到的最高值，超出正常满值的部分仍会消耗。 */
    public static final double MAX = 1.25;
    /** 新玩家及没有理智数据的旧存档使用的起始值。 */
    public static final double INITIAL = FULL;
    /** 真正死亡后新生命的理智；无损重建玩家（例如从末地返回）保留原值。 */
    public static final double RESPAWN = FULL;
    /** 主世界从空值恢复至正常满值的分钟数，越大恢复越慢。 */
    public static final double RECOVERY_MINUTES = 5.0;
    /** 后室从正常满值自然耗尽的分钟数，越大可探索的时间越长。 */
    public static final double DRAIN_MINUTES = 30.0;
    /** 每分钟的游戏刻数，只用于换算上述两项时间。 */
    public static final int TICKS_PER_MINUTE = 60 * TICKS_PER_SECOND;
    /** 主世界每刻的恢复量，按恢复时间推导，不会削减已经获得的超额理智。 */
    public static final double RECOVERY_PER_TICK = (FULL - MIN) / (RECOVERY_MINUTES * TICKS_PER_MINUTE);
    /** 后室每刻的基础消耗量，超额理智与普通理智消耗速度一致。 */
    public static final double DRAIN_PER_TICK = (FULL - MIN) / (DRAIN_MINUTES * TICKS_PER_MINUTE);
    /** 喝完一瓶灰色杏仁水恢复的理智，安抚飞蛾不触发。 */
    public static final double GREY_WATER_GAIN = 0.25;
    /** 喝完一瓶绿色杏仁水恢复的理智，独立于其体力和降温效果。 */
    public static final double GREEN_WATER_GAIN = 0.40;
    /** 每实际失去 1 点生命值（半颗心）扣除的理智，已扣除护甲、魔抗和吸收生命。 */
    public static final double LOSS_PER_HEALTH = 0.01;
    /** 单次真实受伤的理智损失上限，连续不同伤害分别结算。 */
    public static final double MAX_LOSS_PER_HIT = 0.10;
    /** 笑魇正面注视判定的最大距离，单位为格。 */
    public static final double SMILER_RANGE = 15.0;
    /** 每秒注视笑魇额外消耗的理智。多只笑魇同时在视野内也只消耗一份。 */
    public static final double SMILER_LOSS_PER_SECOND = 0.02;
    /** 笑魇注视与其扣血合并计费的时间窗，单位为刻。窗内取累计值较大的一项。 */
    public static final int SMILER_WINDOW_TICKS = TICKS_PER_SECOND;
    /** 低于此值切换到中等表情，向下跨过时播放下降箭头。 */
    public static final double MID_THRESHOLD = 0.55;
    /** 低于此值切换到低落表情，向下跨过时播放下降箭头。 */
    public static final double LOW_THRESHOLD = 0.20;
    /** 低于此值出现崩溃警告，越接近零提示越强。 */
    public static final double WARNING_THRESHOLD = 0.15;
    /** 自然增减最多每隔多少刻校准一次客户端；受伤、饮用、阈值和指令变化立即发送。 */
    public static final int SYNC_INTERVAL_TICKS = TICKS_PER_SECOND;
    /** 消除长时间逐刻加减的浮点尾差，避免满值闪烁或耗尽后额外存活一刻。 */
    public static final double EPSILON = 1.0e-10;

    private MoodConstants() {}
}
