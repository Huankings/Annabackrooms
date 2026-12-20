package annina.sounds.voicechat;

import annina.entity.custom.SkinWalkerEntity;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import org.lwjgl.openal.AL10;

public final class VoiceClient {
    private VoiceClient() {}

    public static void init() {
        // OpenAL 回调使用主线程维护的频道快照，不从音频线程遍历世界。
        Set<UUID> channels = ConcurrentHashMap.newKeySet();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            channels.clear();
            if (client.player == null || client.world == null) return;
            for (SkinWalkerEntity walker : client.world.getEntitiesByClass(SkinWalkerEntity.class,
                    client.player.getBoundingBox().expand(50), s -> s.component.isInTrueForm())) channels.add(walker.getUuid());
        });
        BackroomsVoicechatPlugin.pitch = event -> {
            if (event.getChannelId() != null && channels.contains(event.getChannelId())) {
                AL10.alSourcef(event.getSource(), AL10.AL_PITCH, 0.8f);
            }
        };
    }
}
