package annina.entity.ai.goals;

import annina.cca_stuff.InitializeComponents;
import annina.cca_stuff.SkinWalkerComponent;
import annina.entity.custom.SkinWalkerEntity;
import annina.sounds.voicechat.BackroomsVoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.audiochannel.AudioPlayer;
import de.maxhenkel.voicechat.api.audiochannel.LocationalAudioChannel;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.util.math.random.Random;

public class SpeakGoal extends Goal {
    private final Random random = Random.create();
    private final SkinWalkerEntity entity;
    private final SkinWalkerComponent component;
    private int actCooldown;
    public LocationalAudioChannel audioChannel;
    public AudioPlayer audioPlayer;

    public SpeakGoal(SkinWalkerEntity entity) {
        this.entity = entity;
        this.component = InitializeComponents.SKIN_WALKER.get(entity);
    }

    @Override
    public boolean canStart() {
        return this.entity.isAlive();
    }

    @Override
    public void start() {
        this.actCooldown = getTickCount(40);
    }

    @Override
    public void stop() {
        if (this.audioPlayer != null) {
            this.audioPlayer.stopPlaying();
        }
    }

    @Override
    public void tick() {
        if (!this.entity.getWorld().isClient) {
            if (this.component.shouldBeginReveal()) {
                if (this.audioPlayer != null) {
                    this.audioPlayer.stopPlaying();
                }
                return;
            }

            if (this.actCooldown > 0) {
                this.actCooldown--;
                return;
            }

            this.playRandomPlayerSounds();

            this.setRandomActCoolDown();
        }
    }

    private void setRandomActCoolDown(){
        this.actCooldown = getTickCount(random.nextBetween(60, 150));
    }

    private void playRandomPlayerSounds() {
        VoicechatServerApi api = BackroomsVoicechatPlugin.voicechatApi;
        if (api == null || (audioPlayer != null && audioPlayer.isPlaying())) return;
        short[] data = BackroomsVoicechatPlugin.sample(component.getTargetPlayerUUID());
        if (data == null) return;
        if (component.isInTrueForm()) data = demonizeVoice(data);
        var pos = api.createPosition(entity.getX(), entity.getY(), entity.getZ());
        if (audioChannel == null) {
            audioChannel = api.createLocationalAudioChannel(entity.getUuid(), api.fromServerLevel(entity.getWorld()), pos);
        }
        if (audioChannel == null) return;
        audioChannel.updateLocation(pos);
        // Simple Voice Chat 2.6 在播放线程结束时关闭编码器。
        audioPlayer = api.createAudioPlayer(audioChannel, api.createEncoder(), data);
        audioPlayer.startPlaying();
    }

    private short[] demonizeVoice(short[] data) {
        // 限制叠加次数，不递归处理随机音效。
        for (int i = 0; i < 4; i++) {
            data = switch (random.nextBetween(0, 3)) {
                case 0 -> applyStutter(data);
                case 1 -> reverseData(data);
                default -> bitCrush(data, 8);
            };
            if (random.nextBoolean()) break;
        }
        return data;
    }

    private short[] bitCrush(short[] data, int resolution) {
        short[] crushedData = new short[data.length];
        int mask = -(1 << (16 - resolution));

        for (int i = 0; i < data.length; i++) {
            crushedData[i] = (short) (data[i] & mask);
        }

        return crushedData;
    }

    private short[] applyStutter(short[] data) {
        short[] stutteredData = new short[data.length];
        int stutterSize = 500;
        int stutterInterval = 1000;

        System.arraycopy(data, 0, stutteredData, 0, data.length);

        for (int i = 0; i < data.length; i += stutterInterval) {
            for (int j = 0; j < stutterSize && (i + j) < data.length; j++) {
                stutteredData[i + j] = data[i];
            }
        }

        return stutteredData;
    }

    private short[] reverseData(short[] data) {
        short[] reversedData = new short[data.length];

        for (int i = 0; i < data.length; i++) {
            reversedData[i] = data[data.length - 1 - i];
        }

        return reversedData;
    }

}
