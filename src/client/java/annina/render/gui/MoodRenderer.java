package annina.render.gui;

import annina.SPBRevamped;
import annina.SPBRevampedClient;
import annina.cca_stuff.InitializeComponents;
import annina.mood.PlayerLifeState;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;

import static annina.mood.MoodConstants.*;

/** 只负责本人的理智显示。被抓时相机指向窃皮者，仍读取本地玩家的组件和授权。 */
public final class MoodRenderer implements HudRenderCallback {
    /** 与旧版 HUD 保持相同的表情、箭头及图集路径，资源重载后由当前图集重新取帧。 */
    private static final Identifier HAPPY = sprite("mood_happy");
    /** 中等理智表情。 */
    private static final Identifier MID = sprite("mood_mid");
    /** 低落理智表情。 */
    private static final Identifier LOW = sprite("mood_depressive");
    /** 仅饮用恢复时播放的上升箭头。 */
    private static final Identifier UP = sprite("arrow_up");
    /** 向下跨越表情档位时播放的下降箭头。 */
    private static final Identifier DOWN = sprite("arrow_down");
    /** 图标距左边缘的 GUI 像素数。 */
    private static final int X = 6;
    /** 图标距上边缘的 GUI 像素数。 */
    private static final int Y = 6;
    /** 表情宽度，箭头居中和警告文字的位置沿用原图尺寸。 */
    private static final int WIDTH = 14;
    /** 表情高度，按原图比例绘制。 */
    private static final int HEIGHT = 17;
    /** 满理智时的条长，单位为 GUI 像素。对应 Wathe 默认文本宽度 100 减去 8 像素留白。 */
    private static final int BAR_WIDTH = 92;
    /** 表情右缘到理智条的水平间隙，按当前图标位置使条起点与 Wathe 一致（X = 26）。 */
    private static final int BAR_GAP_X = 6;
    /** 右侧文字行与理智条之间留出的 GUI 像素数，条的纵坐标为 8 加字体高度。 */
    private static final int BAR_GAP_Y = 2;
    /** 箭头精灵宽度，横向居中叠在表情上。 */
    private static final int ARROW_WIDTH = 10;
    /** 箭头精灵高度，在表情高度内上下运动。 */
    private static final int ARROW_HEIGHT = 13;
    /** 第 7 层潜水仪表文字的最小纵坐标，给仪表底板及低理智抖动预留间距。 */
    public static final int GAUGE_Y = Y + HEIGHT + 14;
    /** 箭头一次显隐的持续秒数。 */
    private static final float ARROW_SECONDS = 0.70f;
    /** 数值追赶真实理智的时间常数，越小越快。 */
    private static final double VALUE_SECONDS = 0.085;
    /** 超额时条的淡出和回落时淡入的时间常数，单位秒。 */
    private static final double FADE_SECONDS = 0.15;
    /** 两帧间隔大于此纳秒数时直接对齐，不在长卡顿后补播旧动效。 */
    private static final long LONG_GAP_NANOS = 500_000_000L;
    /** 警告文字与图标的最小水平距离，单位为 GUI 像素。 */
    private static final int WARNING_GAP = 4;

    private final MoodWarningShake shake = new MoodWarningShake();
    private ClientPlayerEntity player;
    private ClientWorld world;
    private long previousNanos;
    private int drinkSequence;
    private double display;
    private float alpha;
    private float arrowTime;
    private Identifier arrow;
    private boolean pendingDrop;

    private static Identifier sprite(String name) {
        return Identifier.of(SPBRevamped.MOD_ID, "hud/" + name);
    }

    public static void register() {
        MoodRenderer hud = new MoodRenderer();
        HudRenderCallback.EVENT.register(hud);
        // F1 或退出存档时可能完全没有 HUD 回调，因此在客户端 tick 中也释放旧世界和角色引用。
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (hud.player != null && (hud.player != client.player || hud.world != client.world || !visible(client))) {
                hud.player = null;
                hud.world = null;
                hud.previousNanos = 0;
            }
        });
    }

    public static boolean visible(MinecraftClient client) {
        var scene = SPBRevampedClient.getCutsceneManager();
        return client.world != null && !client.options.hudHidden && PlayerLifeState.participates(client.player)
                && !scene.blackScreen.isBlackScreen && !scene.isPlaying
                && InitializeComponents.PLAYER.get(client.player).isShouldRender();
    }

    @Override public void onHudRender(DrawContext draw, RenderTickCounter ticks) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!visible(client)) return;
        var mood = InitializeComponents.MOOD.get(client.player);
        double target = mood.value();
        long now = Util.getMeasuringTimeNano();
        long elapsed = now - previousNanos;
        boolean first = player != client.player || world != client.world || previousNanos == 0;
        boolean snap = first || elapsed > LONG_GAP_NANOS;
        previousNanos = now;
        player = client.player;
        world = client.world;
        double dt = snap || client.isPaused() ? 0 : elapsed * 1e-9;
        double old = display;
        if (snap) {
            display = target;
            alpha = target > FULL ? 0 : 1;
            arrow = null;
            pendingDrop = false;
        } else {
            // 只平滑显示数值，不把服务器的超额理智截断为 1。显隐开关直接比较实际值。
            display = target + (display - target) * Math.exp(-dt / VALUE_SECONDS);
            // 从低值回升到恰好 20% 或 55% 时，指数插值不能永远停在阈值下方一个浮点尾差。
            if (Math.abs(display - target) < EPSILON) display = target;
            alpha += (float) (((target > FULL ? 0 : 1) - alpha) * (1 - Math.exp(-dt / FADE_SECONDS)));
            arrowTime += (float) dt;
            if (arrowTime >= ARROW_SECONDS) {
                arrow = null;
                if (pendingDrop) startArrow(DOWN);
            }
        }
        if (!first && mood.drinkSequence() != drinkSequence) startArrow(UP);
        drinkSequence = mood.drinkSequence();
        if (!snap && ((old >= MID_THRESHOLD && display < MID_THRESHOLD)
                || (old >= LOW_THRESHOLD && display < LOW_THRESHOLD))) {
            if (arrow == null) startArrow(DOWN);
            else pendingDrop = true;
        }

        float warning = (float) Math.max(0, (WARNING_THRESHOLD - target) / WARNING_THRESHOLD);
        shake.update(dt, warning, snap, client.isPaused());
        var matrices = draw.getMatrices();
        matrices.push();
        try {
            matrices.translate(X + shake.x(), Y + shake.y(), 0);
            draw.drawGuiTexture(display < LOW_THRESHOLD ? LOW : display < MID_THRESHOLD ? MID : HAPPY,
                    0, 0, WIDTH, HEIGHT);
            if (arrow != null) {
                float progress = arrowTime / ARROW_SECONDS;
                float dy = (HEIGHT - ARROW_HEIGHT) * (1 - progress) * (1 - progress);
                matrices.push();
                try {
                    matrices.translate(0, arrow == UP ? dy : HEIGHT - ARROW_HEIGHT - dy, 0);
                    draw.drawSprite((WIDTH - ARROW_WIDTH) / 2, 0, 0, ARROW_WIDTH, ARROW_HEIGHT,
                            client.getGuiAtlasManager().getSprite(arrow), 1, 1, 1, MathHelper.sin(progress * MathHelper.PI));
                } finally {
                    matrices.pop();
                }
            }
            if (warning > 0) {
                float pulse = shake.pulse();
                int color = MathHelper.hsvToRgb(.08f * (1 - warning), .75f + .25f * warning, .8f + .2f * pulse);
                // 警告与图标顶边对齐，避免文字阴影压住右侧的理智条。
                draw.drawTextWithShadow(client.textRenderer, Text.translatable("hud.annina.mood.warning"),
                        WIDTH + WARNING_GAP, 0, 0xff000000 | color);
            }
            matrices.translate(WIDTH + BAR_GAP_X, client.textRenderer.fontHeight + BAR_GAP_Y, 0);
            MoodHudBar.draw(draw, BAR_WIDTH, display / FULL, alpha);
        } finally {
            matrices.pop();
        }
    }

    private void startArrow(Identifier direction) {
        arrowTime = 0;
        pendingDrop = false;
        arrow = direction;
    }
}
