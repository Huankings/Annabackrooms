package annina.sounds.voicechat;

import annina.SPBRevamped;
import annina.cca_stuff.PlayerComponent;
import annina.init.BackroomsLevels;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.*;
import de.maxhenkel.voicechat.api.opus.OpusDecoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

public class BackroomsVoicechatPlugin implements VoicechatPlugin {
    private static final Map<UUID, Voice> voices = new ConcurrentHashMap<>();
    public static volatile VoicechatServerApi voicechatApi;
    static volatile Consumer<OpenALSoundEvent> pitch = event -> {};

    @Override
    public String getPluginId() {
        return SPBRevamped.MOD_ID;
    }

    @Override
    public void initialize(VoicechatApi api) {}

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(OpenALSoundEvent.class, event -> pitch.accept(event));
        registration.registerEvent(VoicechatServerStartedEvent.class, event -> voicechatApi = event.getVoicechat());
        registration.registerEvent(PlayerConnectedEvent.class, event ->
                voices.computeIfAbsent(event.getConnection().getPlayer().getUuid(), id -> new Voice()));
        registration.registerEvent(PlayerDisconnectedEvent.class, event -> {
            Voice voice = voices.remove(event.getPlayerUuid());
            if (voice != null) voice.close();
        });
        registration.registerEvent(VoicechatServerStoppedEvent.class, event -> {
            voicechatApi = null;
            voices.values().forEach(Voice::close);
            voices.clear();
        });
        registration.registerEvent(MicrophonePacketEvent.class, this::microphone);
    }

    private void microphone(MicrophonePacketEvent event) {
        VoicechatConnection sender = event.getSenderConnection();
        if (sender == null) return;
        Voice voice = voices.get(sender.getPlayer().getUuid());
        if (voice == null) return;
        if (voice.muted) {
            event.cancel();
            return;
        }
        // 私人群组谈话不用于公开模仿。语音线程不读写世界和玩家组件。
        if (voice.listening && sender.getGroup() == null)
            voice.accept(event.getVoicechat(), event.getPacket().getOpusEncodedData());
    }

    public static boolean isConnected(UUID id) {
        return voices.containsKey(id);
    }

    public static int speakingTime(UUID id) {
        Voice voice = voices.get(id);
        return voice == null ? Integer.MAX_VALUE : voice.spoken;
    }

    public static short[] sample(UUID id) {
        Voice voice = id == null ? null : voices.get(id);
        return voice == null ? null : voice.sample();
    }

    public static void setMuted(UUID id, boolean muted) {
        Voice voice = voices.get(id);
        if (voice != null) voice.muted = muted;
    }

    public static void tickPlayer(PlayerComponent state) {
        Voice voice = voices.get(state.player.getUuid());
        if (voice == null) {
            state.setSpeaking(false);
            return;
        }
        voice.muted = state.shouldBeMuted();
        boolean inLevel = state.player.getWorld().getRegistryKey() == BackroomsLevels.LEVEL0_WORLD_KEY;
        synchronized (voice) {
            if (voice.listening && !inLevel) voice.clear();
            boolean mimic = annina.compat.modmenu.ConfigStuff.enableVoiceMimic;
            if (inLevel && mimic && (!voice.listening || !voice.mimic)) {
                state.player.sendMessage(net.minecraft.text.Text.translatable("spb-revamped.voice.notice"), false);
            }
            if (!mimic && voice.mimic) {
                voice.clips.clear();
                voice.current = null;
                voice.samples = voice.frames = 0;
            }
            voice.mimic = mimic;
            voice.listening = inLevel;
            state.setSpeaking(voice.speakingTicks > 0);
            if (voice.speakingTicks > 0) voice.speakingTicks--;
            if (voice.loud) {
                state.setTalkingTooLoud(true);
                state.resetTalkingTooLoudTimer();
                voice.loud = false;
            }
        }
    }

    // 只在第 0 层保留本次会话内的短句。一个玩家最多 20 句，每句最多约 4 秒。
    private static final class Voice {
        private static final int MAX_SAMPLES = 960 * 200;
        // 原 0.8 音量阈值对应 -127 到 0 dB 量程的 -25.4 dB，换算到有符号 PCM 峰值。
        private static final int LOUD_PEAK = (int) Math.ceil(32768 * Math.pow(10.0, -25.4 / 20));
        private final ArrayList<short[]> clips = new ArrayList<>(20);
        private OpusDecoder decoder;
        private short[] current;
        private int samples;
        private int frames;
        private int speakingTicks;
        private boolean loud;
        private boolean closed;
        private boolean mimic = true;
        private volatile int spoken;
        private volatile boolean listening;
        private volatile boolean muted;

        synchronized void accept(VoicechatApi api, byte[] packet) {
            if (closed || !listening || muted) return;
            if (packet.length == 0) {
                if (decoder != null) decoder.resetState();
                if (frames > 40 && frames < 200 && samples > 0) {
                    short[] clip = Arrays.copyOf(current, samples);
                    if (clips.size() < 20) clips.add(clip);
                    else clips.set(ThreadLocalRandom.current().nextInt(clips.size()), clip);
                }
                samples = frames = 0;
                return;
            }
            if (decoder == null) decoder = api.createDecoder();
            short[] data = decoder.decode(packet);
            if (data == null || data.length == 0) return;
            spoken++;
            speakingTicks = 80;
            for (short value : data) {
                if (Math.abs((int) value) >= LOUD_PEAK) {
                    loud = true;
                    break;
                }
            }
            if (!mimic || frames >= 200) return;
            frames++;
            if (current == null) current = new short[MAX_SAMPLES];
            if (data.length > MAX_SAMPLES - samples) {
                frames = 200;
                return;
            }
            System.arraycopy(data, 0, current, samples, data.length);
            samples += data.length;
        }

        synchronized short[] sample() {
            return clips.isEmpty() ? null : clips.get(ThreadLocalRandom.current().nextInt(clips.size()));
        }

        synchronized void clear() {
            if (decoder != null) decoder.close();
            decoder = null;
            clips.clear();
            current = null;
            samples = frames = spoken = speakingTicks = 0;
            loud = false;
        }

        synchronized void close() {
            closed = true;
            clear();
        }
    }
}
