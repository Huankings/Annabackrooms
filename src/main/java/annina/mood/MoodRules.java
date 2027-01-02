package annina.mood;

import static annina.mood.MoodConstants.*;

/** 纯数值规则，服务端结算、调试命令、物品提示和客户端显示使用同一组边界。 */
public final class MoodRules {
    private MoodRules() {}

    public static double bound(double value) {
        // 旧档异常值不能传播到渲染矩阵；对关键边界吸附，保证连续 36000 刻与一次性计算一致。
        if (!Double.isFinite(value)) return INITIAL;
        if (value <= MIN + EPSILON) return MIN;
        if (value >= MAX - EPSILON) return MAX;
        if (Math.abs(value - FULL) < EPSILON) return FULL;
        if (Math.abs(value - MID_THRESHOLD) < EPSILON) return MID_THRESHOLD;
        if (Math.abs(value - LOW_THRESHOLD) < EPSILON) return LOW_THRESHOLD;
        if (Math.abs(value - WARNING_THRESHOLD) < EPSILON) return WARNING_THRESHOLD;
        return value;
    }

    public static double naturalChange(double value, boolean overworld, boolean backrooms) {
        if (backrooms) return -DRAIN_PER_TICK;
        if (overworld && value < FULL) return Math.min(FULL - value, RECOVERY_PER_TICK);
        return 0;
    }

    public static double damageCost(double healthLost) {
        if (!Double.isFinite(healthLost) || healthLost <= 0) return 0;
        return Math.min(MAX_LOSS_PER_HIT, healthLost * LOSS_PER_HEALTH);
    }

    public static double drinkGain(boolean green) {
        return green ? GREEN_WATER_GAIN : GREY_WATER_GAIN;
    }

    public static boolean crossedBoundary(double before, double after) {
        return (before > FULL) != (after > FULL) || (before < FULL) != (after < FULL)
                || (before < MID_THRESHOLD) != (after < MID_THRESHOLD)
                || (before < LOW_THRESHOLD) != (after < LOW_THRESHOLD)
                || (before < WARNING_THRESHOLD) != (after < WARNING_THRESHOLD)
                || after <= MIN;
    }

    /** 每位玩家独立持有。不等时间窗结束才结算，避免最后一刻喝水或换层漏掉致死消耗。 */
    public static final class SmilerExposure {
        private int windowStart;
        private double gaze;
        private double injury;

        public double add(int tick, double gazeLoss, double injuryLoss) {
            if (tick - windowStart >= SMILER_WINDOW_TICKS || tick < windowStart || (gaze == 0 && injury == 0)) {
                reset();
                windowStart = tick;
            }
            // 只追加已支付部分之外的差额。同一刻先伤后看或先看后伤，最终扣除量一致。
            double paid = Math.max(gaze, injury);
            gaze += gazeLoss;
            injury += injuryLoss;
            return Math.max(gaze, injury) - paid;
        }

        public void reset() {
            gaze = injury = 0;
        }
    }
}
