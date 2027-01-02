package annina.render.gui;

import annina.compat.modmenu.ConfigStuff;
import net.minecraft.util.math.MathHelper;

import java.util.Random;

/** 只移动理智 HUD，不改镜头。连续模式按时间推进，随机模式按实际渲染帧取样。 */
final class MoodWarningShake {
    /** 最低理智时的振幅系数，同时是逐帧高斯随机偏移的标准差，单位为 GUI 像素。 */
    private static final float STRENGTH = 3f;
    /** 单轴绝对位移上限，防止高斯分布尾部把图标抛出屏幕。 */
    private static final float LIMIT = 6f;
    /** 波形周期，单位为秒。整周期取模避免长时间游戏引起浮点精度流失。 */
    private static final double PERIOD_SECONDS = 64;
    /** 一个周期内的主波振荡次数，调大会提高连续采样的主要频率。 */
    private static final int PRIMARY_CYCLES = 1127;
    /** 一个周期内的副波振荡次数，叠加后减少匀速往复感。 */
    private static final int SECONDARY_CYCLES = 1999;
    /** 主波权重，其余由副波补齐，总幅度保持不变。 */
    private static final double PRIMARY_WEIGHT = 0.68;
    /** 横向初始相位，单位弧度。与纵向错开，避免图标只沿一条斜线移动。 */
    private static final double PHASE_X = 0.35;
    /** 纵向初始相位，单位弧度。 */
    private static final double PHASE_Y = 1.85;
    /** 警告文字一个周期内的呼吸次数，与位移共用同一时钟。 */
    private static final int PULSE_CYCLES = 113;

    // 独立的客户端随机源，不能消费世界随机序列或影响服务端的物资和实体选择。
    private final Random random = new Random();
    private double seconds;
    private float x;
    private float y;

    void update(double dt, float warning, boolean reset, boolean paused) {
        if (reset) {
            seconds = 0;
            x = y = 0;
        }
        if (paused) return;
        seconds = (seconds + dt) % PERIOD_SECONDS;
        if (warning <= 0) {
            x = y = 0;
            return;
        }
        boolean perFrame = ConfigStuff.getMoodWarningMode() == ConfigStuff.MoodWarningMode.RANDOM;
        // 每帧每轴仅取样一次。图标、条、箭头、文字共享这组结果，暂停时保留上一帧的位置。
        x = sample(perFrame, PHASE_X, warning);
        y = sample(perFrame, PHASE_Y, warning);
    }

    private float sample(boolean perFrame, double phase, float warning) {
        double angle = seconds * Math.TAU / PERIOD_SECONDS;
        double wave = perFrame ? random.nextGaussian()
                : PRIMARY_WEIGHT * Math.sin(angle * PRIMARY_CYCLES + phase)
                + (1 - PRIMARY_WEIGHT) * Math.sin(angle * SECONDARY_CYCLES + 2 * phase);
        return MathHelper.clamp((float) (wave * STRENGTH * warning), -LIMIT, LIMIT);
    }

    float x() { return x; }
    float y() { return y; }
    float pulse() { return (float) (0.5 + 0.5 * Math.sin(seconds * Math.TAU * PULSE_CYCLES / PERIOD_SECONDS)); }
}
