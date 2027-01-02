package annina;

import annina.cca_stuff.InitializeComponents;

import annina.command.BackroomsViewCommand;
import annina.command.EventCommand;
import annina.command.GimmeMyInventoryBack;
import annina.command.LevelCommand;
import annina.command.MoodCommand;
import annina.command.SkinwalkerCommand;
import annina.compat.modmenu.ConfigStuff;
import annina.entity.custom.SkinWalkerEntity;
import annina.entity.custom.DeathmothEntity;
import annina.entity.custom.HoundEntity;
import annina.entity.custom.SmilerEntity;
import annina.entity.ik.util.PrAnCommonClass;
import annina.init.*;
import annina.item.ModItemGroups;
import annina.mixininterfaces.NewServerProperties;
import annina.networking.InitializePackets;
import eu.midnightdust.lib.config.MidnightConfig;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.registry.Registries;
import net.minecraft.server.dedicated.MinecraftDedicatedServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;


public class SPBRevamped implements ModInitializer {
    public static final String MOD_ID = "spb-revamped";
    public static final Logger LOGGER = LoggerFactory.getLogger("spb-revamped");
    public static final int FINAL_MAZE_SIZE = 5;

    public static final EntityAttributeModifier SLOW_SPEED_MODIFIER = new EntityAttributeModifier(
            net.minecraft.util.Identifier.of(MOD_ID, "slow_walk"), -0.2, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    @Override
    public void onInitialize() {
        if (FabricLoader.getInstance().isDevelopmentEnvironment()) {
            PrAnCommonClass.isDev = true;
            // 开发者可用热键单独开启关节线框，启动时与正式环境保持一致。
            PrAnCommonClass.shouldRenderDebugLegs = false;

        }

        BackroomsLevels.init();

        ModItems.registerModItems();
        ModSounds.registerSounds();
        InitializePackets.registerC2SPackets();
        ModItemGroups.registerItemGroups();
        ModBlocks.init();
        ModBlockEntities.registerAllBlockEntities();
        MidnightConfig.init(MOD_ID, ConfigStuff.class);
        ModGamerules.registerGamerules();

        CommandRegistrationCallback.EVENT.register(EventCommand::register);
        CommandRegistrationCallback.EVENT.register(LevelCommand::register);
        CommandRegistrationCallback.EVENT.register(GimmeMyInventoryBack::register);
        CommandRegistrationCallback.EVENT.register(SkinwalkerCommand::register);
        CommandRegistrationCallback.EVENT.register(MoodCommand::register);
        CommandRegistrationCallback.EVENT.register(BackroomsViewCommand::register);

        PrAnCommonClass.init();

        annina.entity.deep.DeepSpecies.register();
        FabricDefaultAttributeRegistry.register(ModEntities.HOUND, HoundEntity.attributes());
        FabricDefaultAttributeRegistry.register(ModEntities.FEMALE_DEATHMOTH, DeathmothEntity.attributes(true));
        FabricDefaultAttributeRegistry.register(ModEntities.MALE_DEATHMOTH, DeathmothEntity.attributes(false));
        FabricDefaultAttributeRegistry.register(ModEntities.SKIN_WALKER_ENTITY, SkinWalkerEntity.createSkinWalkerAttributes());
        FabricDefaultAttributeRegistry.register(ModEntities.SMILER_ENTITY, SmilerEntity.createSmilerAttributes());

        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) ->
                ServerPlayNetworking.send(player, new InitializePackets.Reload()));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, player, alive) -> {
            InitializeComponents.MOOD.get(player).afterRespawn(alive);
            if (alive || !BackroomsLevels.isInBackrooms(oldPlayer.getWorld().getRegistryKey())) return;
            var component = InitializeComponents.PLAYER.get(player);
            sendBlackScreenPacket(player, 120, false, true);
            component.setShouldRender(false);
            component.setShouldDoStatic(false);
            component.sync();
            sendPersonalPlaySoundPacket(player, ModSounds.NO_ESCAPE, 100f, 1f);
            respawning.put(player, 160);
        });
        // 黑屏期间由服务端拒绝普通伤害，不修改玩家原有的无敌能力，避免断线后永久无敌。
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !(entity instanceof ServerPlayerEntity player) || respawning.getOrDefault(player, 0) <= 40
                        || source.isIn(net.minecraft.registry.tag.DamageTypeTags.BYPASSES_INVULNERABILITY));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
            // 此时所有实体的伤害栈已退出，本刻受伤扣至零的玩家仍在同一服务刻内死亡。
            for (var online : server.getPlayerManager().getPlayerList()) {
                InitializeComponents.MOOD.get(online).resolveDeath();
            }
            var iterator = respawning.entrySet().iterator();
            while (iterator.hasNext()) {
                var entry = iterator.next();
                var player = entry.getKey();
                if (player.isRemoved() || player.isDisconnected()) {
                    iterator.remove();
                    continue;
                }
                int remaining = entry.getValue() - 1;
                entry.setValue(remaining);
                if (remaining == 40 || remaining == 0) {
                    var component = InitializeComponents.PLAYER.get(player);
                    component.setShouldRender(true);
                    component.setShouldDoStatic(remaining == 40);
                    component.sync();
                    if (remaining == 0) iterator.remove();
                }
            }
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> respawning.clear());
    }

    private final java.util.Map<ServerPlayerEntity, Integer> respawning = new java.util.IdentityHashMap<>();

    public static void sendCameraShakePacket(ServerPlayerEntity player, double speed, double trauma) {
        ServerPlayNetworking.send(player, new InitializePackets.Shake(speed, trauma));
    }

    public static void sendBlackScreenPacket(ServerPlayerEntity player, int duration, boolean pauseSounds, boolean noEscape) {
        ServerPlayNetworking.send(player, new InitializePackets.BlackScreen(duration, pauseSounds, noEscape));
    }

    public static void sendPersonalPlaySoundPacket(ServerPlayerEntity player, SoundEvent event, float volume, float pitch) {
        ServerPlayNetworking.send(player, new InitializePackets.Sound(Registries.SOUND_EVENT.getId(event), volume, pitch));
    }

    public static void sendLevelTransitionLightsOutPacket(ServerPlayerEntity player, int ticks) {
        InitializeComponents.PLAYER.get(player).setTeleporting(true);
        ServerPlayNetworking.send(player, new InitializePackets.LightsOut(ticks));
    }

    public static int getExitSpawnRadius(World world) {
        int exitRadius = ConfigStuff.exitSpawnRadius;

        if (world.getServer() != null) {
            if (world.getServer().isDedicated()) {
                exitRadius = ((NewServerProperties) ((MinecraftDedicatedServer) world.getServer()).getProperties()).getExitSpawnRadius();
            }
        }

        return exitRadius;
    }
}
