package annina.render.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;

/** 颜色使用旧版 Wathe 的 HSV 色相，短条的最后一个物理像素按覆盖率混合，避免每次跳动一整格。 */
final class MoodHudBar {
    /** 条高是 GUI 逻辑像素，随玩家的界面缩放一起放大。 */
    private static final int HEIGHT = 1;
    /** 满值取色相圆的三分之一（绿色），半值黄、空值红。 */
    private static final float FULL_HUE = 1f / 3f;

    private MoodHudBar() {}

    static void draw(DrawContext draw, int fullWidth, double fraction, float alpha) {
        if (alpha <= 0 || fraction <= 0) return;
        float progress = (float) Math.min(1, fraction);
        int rgb = MathHelper.hsvToRgb(progress * FULL_HUE, 1f, 1f);
        float scale = (float) MinecraftClient.getInstance().getWindow().getScaleFactor();
        float pixels = fullWidth * progress * scale;
        int filled = MathHelper.floor(pixels);
        Matrix4f matrix = draw.getMatrices().peek().getPositionMatrix();
        var buffer = draw.getVertexConsumers().getBuffer(RenderLayer.getGui());
        segment(buffer, matrix, 0, filled / scale, rgb, alpha);
        if (pixels > filled) {
            segment(buffer, matrix, filled / scale, (filled + 1) / scale, rgb, alpha * (pixels - filled));
        }
    }

    private static void segment(VertexConsumer buffer, Matrix4f matrix, float left, float right, int rgb, float alpha) {
        int opacity = Math.round(alpha * 255);
        if (right <= left || opacity <= 0) return;
        int color = (rgb & 0xffffff) | opacity << 24;
        buffer.vertex(matrix, left, 0, 0).color(color);
        buffer.vertex(matrix, left, HEIGHT, 0).color(color);
        buffer.vertex(matrix, right, HEIGHT, 0).color(color);
        buffer.vertex(matrix, right, 0, 0).color(color);
    }
}
