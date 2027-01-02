package annina.test;

import annina.cca_stuff.PlayerComponent;
import annina.cca_stuff.MoodComponent;
import annina.cca_stuff.SkinWalkerComponent;
import annina.mood.MoodConstants;
import annina.sounds.voicechat.BackroomsVoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.opus.OpusDecoder;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.nbt.*;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.util.Arm;
import net.minecraft.world.GameMode;

/** 只测试状态序列化和语音缓存边界，不启动游戏或接入麦克风。 */
public final class AnninaEntityCheck {
    static void check(boolean pass, String message) {
        if (!pass) throw new AssertionError(message);
    }
    public static void main(String[] args) throws Exception {
        checkVoice();
        checkState();
        checkMood();
        checkDisguise();
    }

    static void checkDisguise() {
        var data = new NbtCompound();
        var id = new java.util.UUID(123, 345);
        data.putUuid("targetPlayerUUID", id);
        var state = new SkinWalkerComponent(null);
        state.readFromNbt(data, null);
        check(state.disguised() && state.shows(PlayerModelPart.CAPE) && state.disguiseArm() == Arm.RIGHT,
                "old skin walker without model settings");
        data.putString("disguiseName", "TestLook");
        data.putBoolean("disguiseLeft", true);
        data.putByte("disguiseParts", (byte) (PlayerModelPart.HAT.getBitFlag() | PlayerModelPart.LEFT_SLEEVE.getBitFlag()));
        state.readFromNbt(data, null);
        var packet = new NbtCompound();
        state.writeToNbt(packet, null);
        var copy = new SkinWalkerComponent(null);
        copy.readFromNbt(packet, null);
        check(id.equals(copy.getTargetPlayerUUID()) && copy.disguiseName().equals("TestLook")
                && copy.disguiseArm() == Arm.LEFT && !copy.shows(PlayerModelPart.CAPE)
                && copy.shows(PlayerModelPart.HAT) && copy.shows(PlayerModelPart.LEFT_SLEEVE)
                && !copy.shows(PlayerModelPart.RIGHT_SLEEVE), "identity and appearance snapshot");
        // 暴露时 trueForm 尚未置位，已经需要 GeckoLib 播放变身动画。
        packet.putBoolean("beginReveal", true);
        copy.readFromNbt(packet, null);
        check(!copy.disguised(), "reveal transition takes precedence");
        packet.putBoolean("beginReveal", false);
        packet.putBoolean("trueForm", true);
        copy.readFromNbt(packet, null);
        check(!copy.disguised(), "true form keeps IK renderer");
        System.out.println("窃皮者旧档、主手、外层开关和伪装/暴露/真身阶段检查通过。");
    }

    static void checkMood() {
        var mood = new MoodComponent(null);
        var input = new NbtCompound();
        mood.readFromNbt(input, null);
        check(mood.value() == MoodConstants.INITIAL, "old save without mood");
        input.putDouble("mood", Double.NaN);
        mood.readFromNbt(input, null);
        check(mood.value() == MoodConstants.INITIAL, "invalid mood");
        input.putDouble("mood", 1.125);
        mood.readFromNbt(input, null);
        var buf = new RegistryByteBuf(Unpooled.buffer(), null);
        try {
            // 伪造客户端收到的有效授权，不需要真实玩家、网络连接或语音设备。
            buf.writeDouble(1.125).writeBoolean(true);
            buf.writeVarInt(42);
            mood.applySyncPacket(buf);
            check(mood.hasAliveOverride() && mood.drinkSequence() == 42, "alive / drink sync");
            buf.clear();
            mood.writeSyncPacket(buf, null);
            var client = new MoodComponent(null);
            client.applySyncPacket(buf);
            check(client.value() == 1.125 && client.hasAliveOverride() && client.drinkSequence() == 42
                    && buf.readableBytes() == 0, "private mood packet round trip");
            var saved = new NbtCompound();
            client.writeToNbt(saved, null);
            check(saved.getSize() == 1 && saved.getDouble("mood") == 1.125, "only mood persists");
            client.readFromNbt(saved, null);
            check(!client.hasAliveOverride() && client.drinkSequence() == 0, "no stale gameplay authorization");
            client.afterRespawn(true);
            check(client.value() == 1.125, "lossless respawn");
            client.afterRespawn(false);
            check(client.value() == MoodConstants.RESPAWN, "death resets mood");
        } finally {
            buf.release();
        }
        System.out.println("理智旧档、非有限值、私人同步、临时授权及两种重生策略检查通过。");
    }

    static void checkState() throws Exception {
        var input = new NbtCompound();
        var inventory = new NbtList();
        // 原版槽位 17 为主栏，100 为盔甲，150 为副手。
        for (int slot : new int[] {17, 100, 150}) {
            var item = new NbtCompound();
            item.putByte("Slot", (byte) slot);
            item.putString("id", "minecraft:stone");
            item.putInt("count", 1);
            inventory.add(item);
        }
        input.put("savedInventory", inventory);
        input.putInt("savedSelectedSlot", 8);
        input.putInt("prevGameMode", GameMode.ADVENTURE.getId());
        input.putInt("stamina", 120);
        // 领用次数是私人存档数据，手电过载是短暂显示状态；重登时必须分别处理。
        input.putInt("expeditionKits", 3);
        input.putByte("caveLight", (byte) -1);
        input.putInt("teleportingTimer", 50);
        for (String flag : List.of("isDoingCutscene", "shouldNoClip", "hasBeenCaptured", "shouldBeMuted", "isBeingReleased"))
            input.putBoolean(flag, true);
        var state = new PlayerComponent(null);
        state.readFromNbt(input, null);
        check(!state.isViewExempt(), "old saves have no view exemption");
        input.putBoolean("viewExempt", true);
        state.readFromNbt(input, null);
        check(state.getTeleportingTimer() == -1 && !state.isDoingCutscene() && !state.shouldNoClip() && state.isShouldRender(), "rejoin temporary flags");
        check(state.getPrevGameMode() == GameMode.ADVENTURE && state.hasBeenCaptured() && state.shouldBeMuted(), "emergency release data");
        var saved = new NbtCompound();
        state.writeToNbt(saved, null);
        check(saved.getBoolean("viewExempt") && state.isViewExempt(), "view exemption persists");
        check(saved.get("savedInventory").equals(inventory) && saved.getInt("savedSelectedSlot") == 8, "inventory NBT");
        check(saved.getInt("expeditionKits") == 3 && !saved.contains("caveLight")
                && state.exploration.canSwitchOn(), "deep rejoin and kit persistence");
        inventory.clear();
        check(saved.getList("savedInventory", NbtElement.COMPOUND_TYPE).size() == 3, "independent inventory snapshot");
        var buf = new RegistryByteBuf(Unpooled.buffer(), null);
        try {
            state.setTeleportingTimer(45);
            state.writeSyncPacket(buf, null);
            var synced = buf.readNbt();
            check(synced.getInt("teleportingTimer") == 45 && !synced.contains("savedInventory"), "private inventory excluded from network");
            check(!synced.contains("expeditionKits") && !synced.contains("mood"), "private ledger and mood excluded from stamina packet");
            var client = new PlayerComponent(null);
            buf.readerIndex(0);
            client.applySyncPacket(buf);
            check(client.getStamina() == 120 && client.getTeleportingTimer() == 45 && client.hasBeenCaptured(), "sync roundtrip");
            // 在没有真实实体的测试环境中，状态与接收人均为 null，模拟发给组件所有者的包。
            check(client.isViewExempt(), "view exemption sync");
            input.remove("viewExempt");
            state.readFromNbt(input, null);
            buf.clear();
            state.writeSyncPacket(buf, null);
            client.applySyncPacket(buf);
            check(!client.isViewExempt(), "revoked view exemption does not survive resync");
        } finally {
            buf.release();
        }
        System.out.println("玩家状态测试通过。已检查 NBT、同步标记、重连复位及背包槽位 17、100、150。");
    }

    static void checkVoice() throws Exception {
        // 用生成的静音数据代替解码器，不打开实际设备；退出后收到延迟包也不应重建缓存。
        var closed = new AtomicInteger();
        OpusDecoder decoder = (OpusDecoder) Proxy.newProxyInstance(AnninaEntityCheck.class.getClassLoader(), new Class<?>[]{OpusDecoder.class},
                (proxy, method, arguments) -> switch (method.getName()) {
                    case "decode" -> new short[960];
                    case "close" -> {closed.incrementAndGet(); yield null;}
                    default -> null;
                });
        var api = (VoicechatApi) Proxy.newProxyInstance(AnninaEntityCheck.class.getClassLoader(), new Class<?>[]{VoicechatApi.class},
                (proxy, method, arguments) -> method.getName().equals("createDecoder") ? decoder : null);
        var voice = Class.forName(BackroomsVoicechatPlugin.class.getName() + "$Voice");
        var constructor = voice.getDeclaredConstructor();
        constructor.setAccessible(true);
        var v = constructor.newInstance();
        var listening = voice.getDeclaredField("listening");
        listening.setAccessible(true);
        listening.set(v, true);
        var clips = voice.getDeclaredField("clips");
        clips.setAccessible(true);
        var accept = voice.getDeclaredMethod("accept",VoicechatApi.class,byte[].class);
        accept.setAccessible(true);
        for (int frames : new int[] {0, 40, 200, 5000, 41, 199}) {
            for (int i=0; i<frames; i++) accept.invoke(v, api, new byte[]{1});
            accept.invoke(v, api, new byte[0]);
        }
        check(((List<?>)clips.get(v)).size()==2, "valid phrase boundaries");
        for (int i=0;i<28;i++) {
            for (int j=0;j<50;j++) accept.invoke(v, api, new byte[]{1});
            accept.invoke(v, api, new byte[0]);
        }
        check(((List<?>)clips.get(v)).size()==20, "cap");
        var stop = voice.getDeclaredMethod("close");
        stop.setAccessible(true);
        stop.invoke(v);
        accept.invoke(v, api, new byte[]{1});
        stop.invoke(v);
        check(((List<?>)clips.get(v)).isEmpty() && closed.get()==1, "disconnect");
        System.out.println("语音缓存测试通过。已检查片段长度、20 条上限、断开和延迟到达的语音包。");
    }
}
