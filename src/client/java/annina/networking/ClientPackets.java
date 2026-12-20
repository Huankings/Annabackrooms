package annina.networking;

import annina.SPBRevampedClient;
import annina.clientWrapper.ClientWrapper;
import annina.init.ModSounds;
import annina.networking.InitializePackets.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.registry.Registries;

public final class ClientPackets {
    private static int lightsOut;
    private ClientPackets() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(Shake.ID, (packet, ctx) -> {
            SPBRevampedClient.getCameraShake().noiseSpeed = packet.speed();
            SPBRevampedClient.getCameraShake().trauma = packet.trauma();
        });
        ClientPlayNetworking.registerGlobalReceiver(BlackScreen.ID, (packet, ctx) ->
                SPBRevampedClient.getCutsceneManager().blackScreen.showBlackScreen(
                        packet.duration(), packet.pause(), packet.noEscape()));
        ClientPlayNetworking.registerGlobalReceiver(Reload.ID, (packet, ctx) -> {
            ClientWrapper.clearLights();
            var cutscene = SPBRevampedClient.getCutsceneManager();
            if (cutscene.started) cutscene.blackScreen.showBlackScreen(60, true, false);
        });
        ClientPlayNetworking.registerGlobalReceiver(Sound.ID, (packet, ctx) ->
                Registries.SOUND_EVENT.getOrEmpty(packet.sound()).ifPresent(sound ->
                        ctx.client().getSoundManager().play(PositionedSoundInstance.master(sound,
                                packet.pitch(), packet.volume()))));
        // 跨维度时玩家对象会替换，倒计时完成后只使用当前连接的玩家。
        ClientPlayNetworking.registerGlobalReceiver(LightsOut.ID, (packet, ctx) -> {
            lightsOut = packet.ticks();
            ctx.player().playSound(ModSounds.LIGHTS_OUT, 1, 1);
            SPBRevampedClient.getCutsceneManager().blackScreen.showBlackScreen(lightsOut, false, false);
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player != null && lightsOut > 0 && --lightsOut == 0) {
                client.player.playSound(ModSounds.LIGHTS_ON, 1, 1);
                ClientPlayNetworking.send(new Component("teleporting", false));
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> lightsOut = 0);
    }
}
