package annina.test;

import annina.cca_stuff.PlayerComponent;
import annina.sounds.voicechat.BackroomsVoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.opus.OpusDecoder;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.nbt.*;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.world.GameMode;

/** 只测试状态序列化和语音缓存边界，不启动游戏或接入麦克风。 */
public final class AnninaEntityCheck {
    static void check(boolean pass, String message) {
        if (!pass) throw new AssertionError(message);
    }
    public static void main(String[] args) throws Exception {
        checkVoice();
        checkState();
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
        check(state.getTeleportingTimer() == -1 && !state.isDoingCutscene() && !state.shouldNoClip() && state.isShouldRender(), "rejoin temporary flags");
        check(state.getPrevGameMode() == GameMode.ADVENTURE && state.hasBeenCaptured() && state.shouldBeMuted(), "emergency release data");
        var saved = new NbtCompound();
        state.writeToNbt(saved, null);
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
            check(!synced.contains("expeditionKits"), "private supply ledger excluded from network");
            var client = new PlayerComponent(null);
            buf.readerIndex(0);
            client.applySyncPacket(buf);
            check(client.getStamina() == 120 && client.getTeleportingTimer() == 45 && client.hasBeenCaptured(), "sync roundtrip");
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
