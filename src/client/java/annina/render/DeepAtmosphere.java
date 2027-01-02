package annina.render;

import annina.compat.modmenu.ConfigStuff;
import annina.init.BackroomsLevels;
import annina.render.gui.MoodRenderer;
import annina.world.generation.chunk_generator.CaveMap;
import annina.world.generation.chunk_generator.Level7ChunkGenerator;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import org.joml.Vector3f;

/** 客户端的明暗、潮雾和门槛翻转。这里不改玩家朝向、坐标、服务端天气或按键。 */
public final class DeepAtmosphere {
    private static int roll;
    private static double lastY = Double.NaN;
    private static float sign;
    private static final DustParticleEffect AURORA = new DustParticleEffect(new Vector3f(.17f, .88f, .73f), 1.5f);

    private DeepAtmosphere() {}

    public static void reset(MinecraftClient client) {
        roll = 0;
        lastY = Double.NaN;
        // 声音均为短采样。只停止本组临时音效，不能误停其他模组或语音聊天。
        for (var sound : annina.init.ModSounds.DEEP_SOUNDS)
            client.getSoundManager().stopSounds(sound.getId(), null);
    }

    public static void tick(MinecraftClient client) {
        if (client.world == null || client.player == null || client.isPaused()) return;
        var player = client.player;
        var world = client.world;
        if (world.getRegistryKey() == BackroomsLevels.LEVEL7_WORLD_KEY) {
            // 使用客户端实际收到的位置变化判定是否经过门洞，断线和初次进入没有前一高度，不能触发滚转。
            double y = player.getY();
            if (roll > 0) roll--;
            if (Math.abs(player.getX()) < 2.5 && Math.abs(player.getZ()) < 4
                    && (lastY > 185 && y > 160 && y < 168 || y > 185 && lastY > 160 && lastY < 168)) {
                roll = 15;
                sign = y < lastY ? 1 : -1;
            }
            lastY = y;
            if (player.isSubmergedInWater()) {
                for (int i = 0; i < 3; i++) {
                    var at = player.getEyePos().add(world.random.nextGaussian() * 5,
                            world.random.nextGaussian() * 3, world.random.nextGaussian() * 5);
                    world.addParticle(ParticleTypes.UNDERWATER, at.x, at.y, at.z, 0, .01, 0);
                }
            }
        } else if (world.getRegistryKey() == BackroomsLevels.LEVEL8_WORLD_KEY) {
            caveParticles(world, player);
        }
    }

    private static void caveParticles(ClientWorld world, net.minecraft.client.network.ClientPlayerEntity p) {
        var habitat = CaveMap.habitat(p.getBlockPos());
        if (habitat == CaveMap.Habitat.HANDYLAND) {
            // 局地降雨和顶棚极光只对洞内观察者可见，绝不改动共用的主世界雨时。
            for (int i = 0; i < 18; i++) {
                double x = p.getX() + world.random.nextGaussian() * 8;
                double z = p.getZ() + world.random.nextGaussian() * 8;
                world.addParticle(ParticleTypes.RAIN, x, p.getY() + 3 + world.random.nextDouble() * 6, z, 0, -.45, 0);
                if (i < 4) world.addParticle(AURORA, x, 79 + Math.sin(x * .2 + world.getTime() * .03) * 2, z, .01, 0, .01);
            }
        } else if (habitat == CaveMap.Habitat.LANE || habitat == CaveMap.Habitat.ROTTNEST) {
            world.addParticle(habitat == CaveMap.Habitat.LANE ? ParticleTypes.GLOW : ParticleTypes.SPORE_BLOSSOM_AIR,
                    p.getX() + world.random.nextGaussian() * 5, p.getY() + world.random.nextDouble() * 6,
                    p.getZ() + world.random.nextGaussian() * 5, 0, -.01, 0);
        }
    }

    public static float roll(float delta) {
        if (!ConfigStuff.oceanRoll || roll <= 0) return 0;
        float t = MathHelper.clamp((roll - delta) / 15, 0, 1);
        return sign * 90 * t * t * (3 - 2 * t);
    }

    public static float depth(Camera camera) {
        if (camera == null || camera.getFocusedEntity() == null
                || camera.getFocusedEntity().getWorld().getRegistryKey() != BackroomsLevels.LEVEL7_WORLD_KEY
                || camera.getSubmersionType() != CameraSubmersionType.WATER) return -1;
        return Math.max(0, Level7ChunkGenerator.SEA - (float) camera.getPos().y);
    }

    public static float fogRange(float depth) {
        return MathHelper.lerp(MathHelper.clamp((depth - 10) / 64, 0, 1), 37, 14);
    }

    public static boolean inspection() {
        var player = MinecraftClient.getInstance().player;
        return ConfigStuff.inspectDarkMaze && player != null && (player.isCreative() || player.isSpectator());
    }

    public static void overlay(DrawContext draw) {
        var client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return;
        int width = draw.getScaledWindowWidth(), height = draw.getScaledWindowHeight();
        var player = client.player;
        if (client.world.getRegistryKey() == BackroomsLevels.LEVEL6_WORLD_KEY && !inspection()) {
            // 遮挡放在世界帧合成之后、原版 HUD 之前。关录像、关 HUD、夜视和其他玩家头顶名字都不泄露地形。
            draw.fill(0, 0, width, height, 0xff000000);
            if (ConfigStuff.tactileOutline && player.isSneaking() && !client.options.hudHidden) {
                // 无障碍触边线只探测相邻一格，不照亮远方或暴露隔墙生物。
                Direction front = player.getHorizontalFacing();
                for (int i = 0; i < 4; i++, front = front.rotateYClockwise()) {
                    var p = player.getBlockPos().offset(front);
                    if (client.world.getBlockState(p).getCollisionShape(client.world, p).isEmpty()) continue;
                    int x = width / 2 + frontOffset(i, 1), y = height / 2 + frontOffset(i, 2);
                    int dx = i % 2 == 0 ? 13 : 1, dy = i % 2 == 0 ? 1 : 13;
                    draw.fill(x - dx, y - dy, x + dx, y + dy, 0xff7f9796);
                }
            }
            draw.draw();
        } else if (client.world.getRegistryKey() == BackroomsLevels.LEVEL7_WORLD_KEY
                && !client.options.hudHidden && player.isSubmergedInWater() && !player.isSpectator()) {
            int air = Math.max(0, player.getAir() / 2);
            var label = Text.translatable("spb-revamped.deep.gauge",
                    Math.max(0, Level7ChunkGenerator.SEA - player.getBlockY()), air);
            // 左上角既避开右上角的配方通知，也不遮挡下方的饥饿值和氧气泡。
            // 心情图标与警告占据左上第一行。只有理智 HUD 可见时才下移，保留原来的创造检修布局。
            int left = 16, y = MoodRenderer.visible(client) ? MoodRenderer.GAUGE_Y : 16;
            int labelWidth = client.textRenderer.getWidth(label);
            draw.fill(left - 5, y - 4, left + labelWidth + 5, y + 14, 0x8e04131d);
            draw.drawTextWithShadow(client.textRenderer, label, left, y, air <= 30 ? 0xfff09b73 : 0xffc0ebe9);
            draw.fill(left, y + 10, left + (int) (labelWidth * Math.min(1, air / 150f)), y + 11, 0xff7bd1d2);
        }
    }

    private static int frontOffset(int side, int positive) {
        return side == positive ? 19 : side == (positive + 2) % 4 ? -19 : 0;
    }
}
