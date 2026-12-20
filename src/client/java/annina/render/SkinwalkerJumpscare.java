package annina.render;

import annina.SPBRevampedClient;
import annina.cca_stuff.InitializeComponents;
import annina.init.ModSounds;
import annina.util.ExtraUtils;
import foundry.veil.api.client.render.shader.program.ShaderProgram;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Util;
import net.minecraft.util.math.random.Random;

public final class SkinwalkerJumpscare {
    private static final Random RANDOM = Random.create();
    private static long startTime = -1L;
    private static boolean previousHud;
    private static PositionedSoundInstance sound;

    // 抓捕结束不能依赖某个着色器是否开启，避免重载资源或禁用录像效果导致玩家卡死。
    public static void tick(MinecraftClient client) {
        if (client.player == null || !InitializeComponents.PLAYER.get(client.player).isBeingCaptured()) {
            reset(client);
            return;
        }
        if (startTime < 0L) {
            startTime = Util.getMeasuringTimeMs();
            previousHud = client.options.hudHidden;
            sound = new PositionedSoundInstance(ModSounds.JUMPSCARE, SoundCategory.HOSTILE, 1f, 1f,
                    client.player.getRandom(), client.player.getBlockPos());
            client.getSoundManager().play(sound);
        }
        ExtraUtils.stopAllOtherSounds(sound.getId(), client.getSoundManager().soundSystem);
        client.options.hudHidden = true;
        if (Util.getMeasuringTimeMs() - startTime >= 14000L) {
            InitializeComponents.PLAYER.get(client.player).setBeingCaptured(false);
            SPBRevampedClient.sendComponentSyncPacket(false, "beingCaptured");
            reset(client);
        }
    }

    public static void render(ShaderProgram program) {
        long elapsed = startTime < 0L ? 0L : Util.getMeasuringTimeMs() - startTime;
        program.setInt("Jumpscare", 1);
        program.setInt("CreepyFace1", elapsed >= 2000 && elapsed < 12000 ? 1 : 0);
        program.setInt("CreepyFace2", elapsed >= 12000 ? 1 : 0);
        program.setVector("Rand", RANDOM.nextFloat(), RANDOM.nextFloat());
    }

    public static void reset(MinecraftClient client) {
        if (startTime < 0L) return;
        startTime = -1L;
        client.options.hudHidden = previousHud;
        if (sound != null) client.getSoundManager().stop(sound);
        sound = null;
    }
}
