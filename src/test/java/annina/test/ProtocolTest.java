package annina.test;

import annina.networking.InitializePackets.*;
import io.netty.buffer.Unpooled;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

/** 检查双向协议的字段顺序、数值精度与读取长度，不依赖游戏连接。 */
public class ProtocolTest {
    private <T extends CustomPayload> void roundTrip(PacketCodec<RegistryByteBuf, T> codec, T original) {
        var buf = new RegistryByteBuf(Unpooled.buffer(), null);
        try {
            codec.encode(buf, original);
            T decoded = codec.decode(buf);
            assertEquals(original.getId(), decoded.getId());
            assertEquals(original, decoded);
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @Test public void playerReports() {
        roundTrip(Target.CODEC, new Target(-1));
        roundTrip(Target.CODEC, new Target(1391));
        roundTrip(Visibility.CODEC, new Visibility(true));
        roundTrip(Component.CODEC, new Component("flashlight", false));
    }

    @Test public void presentationEffects() {
        roundTrip(Shake.CODEC, new Shake(1.5, 2.5));
        roundTrip(BlackScreen.CODEC, new BlackScreen(120, true, false));
        roundTrip(Reload.CODEC, new Reload());
        roundTrip(Sound.CODEC, new Sound(Identifier.of("spb-revamped", "glitch"), 1.0f, 0.75f));
        roundTrip(LightsOut.CODEC, new LightsOut(80));
    }
}
