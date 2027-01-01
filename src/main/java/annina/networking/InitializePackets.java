package annina.networking;

import annina.SPBRevamped;
import annina.cca_stuff.InitializeComponents;
import annina.entity.custom.SkinWalkerEntity;
import annina.init.BackroomsLevels;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** 双端共享的 1.21.1 协议。先注册两种方向的编解码器，再由各端注册自己的接收器。 */
public final class InitializePackets {
    private InitializePackets() {}

    public record Target(int entityId) implements CustomPayload {
        public static final Id<Target> ID = new Id<>(Identifier.of(SPBRevamped.MOD_ID, "targ_ent"));
        public static final PacketCodec<RegistryByteBuf, Target> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, Target::entityId, Target::new);
        @Override public Id<Target> getId() { return ID; }
    }

    public record Visibility(boolean visible) implements CustomPayload {
        public static final Id<Visibility> ID = new Id<>(Identifier.of(SPBRevamped.MOD_ID, "see_skin"));
        public static final PacketCodec<RegistryByteBuf, Visibility> CODEC = PacketCodec.tuple(
                PacketCodecs.BOOL, Visibility::visible, Visibility::new);
        @Override public Id<Visibility> getId() { return ID; }
    }

    public record Component(String key, boolean value) implements CustomPayload {
        public static final Id<Component> ID = new Id<>(Identifier.of(SPBRevamped.MOD_ID, "comp_sync"));
        public static final PacketCodec<RegistryByteBuf, Component> CODEC = PacketCodec.tuple(
                PacketCodecs.string(24), Component::key,
                PacketCodecs.BOOL, Component::value, Component::new);
        @Override public Id<Component> getId() { return ID; }
    }

    public record Shake(double speed, double trauma) implements CustomPayload {
        public static final Id<Shake> ID = new Id<>(Identifier.of(SPBRevamped.MOD_ID, "scr_shake"));
        public static final PacketCodec<RegistryByteBuf, Shake> CODEC = PacketCodec.tuple(
                PacketCodecs.DOUBLE, Shake::speed,
                PacketCodecs.DOUBLE, Shake::trauma, Shake::new);
        @Override public Id<Shake> getId() { return ID; }
    }

    public record BlackScreen(int duration, boolean pause, boolean noEscape) implements CustomPayload {
        public static final Id<BlackScreen> ID = new Id<>(Identifier.of(SPBRevamped.MOD_ID, "blk_screen"));
        public static final PacketCodec<RegistryByteBuf, BlackScreen> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, BlackScreen::duration,
                PacketCodecs.BOOL, BlackScreen::pause,
                PacketCodecs.BOOL, BlackScreen::noEscape, BlackScreen::new);
        @Override public Id<BlackScreen> getId() { return ID; }
    }

    public record Reload() implements CustomPayload {
        public static final Id<Reload> ID = new Id<>(Identifier.of(SPBRevamped.MOD_ID, "rl_lights"));
        public static final PacketCodec<RegistryByteBuf, Reload> CODEC = PacketCodec.unit(new Reload());
        @Override public Id<Reload> getId() { return ID; }
    }

    public record Sound(Identifier sound, float volume, float pitch) implements CustomPayload {
        public static final Id<Sound> ID = new Id<>(Identifier.of(SPBRevamped.MOD_ID, "snd"));
        public static final PacketCodec<RegistryByteBuf, Sound> CODEC = PacketCodec.tuple(
                Identifier.PACKET_CODEC, Sound::sound,
                PacketCodecs.FLOAT, Sound::volume,
                PacketCodecs.FLOAT, Sound::pitch, Sound::new);
        @Override public Id<Sound> getId() { return ID; }
    }

    public record LightsOut(int ticks) implements CustomPayload {
        public static final Id<LightsOut> ID = new Id<>(Identifier.of(SPBRevamped.MOD_ID, "ltos"));
        public static final PacketCodec<RegistryByteBuf, LightsOut> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, LightsOut::ticks, LightsOut::new);
        @Override public Id<LightsOut> getId() { return ID; }
    }

    public static void registerC2SPackets() {
        PayloadTypeRegistry.playC2S().register(Target.ID, Target.CODEC);
        PayloadTypeRegistry.playC2S().register(Visibility.ID, Visibility.CODEC);
        PayloadTypeRegistry.playC2S().register(Component.ID, Component.CODEC);
        PayloadTypeRegistry.playS2C().register(Shake.ID, Shake.CODEC);
        PayloadTypeRegistry.playS2C().register(BlackScreen.ID, BlackScreen.CODEC);
        PayloadTypeRegistry.playS2C().register(Reload.ID, Reload.CODEC);
        PayloadTypeRegistry.playS2C().register(Sound.ID, Sound.CODEC);
        PayloadTypeRegistry.playS2C().register(LightsOut.ID, LightsOut.CODEC);

        // Fabric 在服务器线程派发。客户端只报告观察信息，不能修改任意实体或决定伤害。
        ServerPlayNetworking.registerGlobalReceiver(Target.ID, (packet, ctx) -> {
            var player = ctx.player();
            var candidate = player.getWorld().getEntityById(packet.entityId());
            InitializeComponents.PLAYER.get(player).setTargetEntity(
                    candidate instanceof SkinWalkerEntity && player.squaredDistanceTo(candidate) < 225
                            && player.canSee(candidate) ? candidate : null);
        });
        ServerPlayNetworking.registerGlobalReceiver(Visibility.ID, (packet, ctx) -> {
            var player = ctx.player();
            var target = InitializeComponents.EVENTS.get(player.getWorld()).getActiveSkinwalkerTarget();
            InitializeComponents.PLAYER.get(player).setCanSeeActiveSkinWalkerTarget(
                    packet.visible() && target != null && player.squaredDistanceTo(target) <= 2500 && player.canSee(target));
        });
        ServerPlayNetworking.registerGlobalReceiver(Component.ID, (packet, ctx) -> {
            var player = ctx.player();
            var component = InitializeComponents.PLAYER.get(player);
            switch (packet.key()) {
                case "flashlight" -> component.setFlashLightOn(packet.value() && !player.isSpectator()
                        && !component.hasBeenCaptured() && component.exploration.canSwitchOn()
                        && BackroomsLevels.getLevel(player.getWorld())
                        .map(level -> level.allowsTorch().value()).orElse(false));
                case "cutscene" -> { if (!packet.value()) component.setDoingCutscene(false); }
                case "beingCaptured" -> { if (!packet.value()) component.setBeingCaptured(false); }
                case "teleporting" -> { if (!packet.value()) component.setTeleporting(false); }
                default -> { return; }
            }
            component.sync();
        });
    }
}
