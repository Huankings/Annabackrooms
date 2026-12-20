package annina.command;

import annina.SPBRevamped;
import annina.cca_stuff.InitializeComponents;
import annina.init.BackroomsLevels;
import annina.init.ModSounds;
import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class CastToTheBackroomsCommand {
    private static final Map<UUID, Integer> countdown = new HashMap<>();

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher, CommandRegistryAccess access,
                                CommandManager.RegistrationEnvironment environment) {
        dispatcher.register(CommandManager.literal("casttothebackrooms")
                .requires(source -> source.hasPermissionLevel(2))
                .then(CommandManager.argument("targets", EntityArgumentType.players())
                        .executes(context -> {
                            int count = 0;
                            for (ServerPlayerEntity player : EntityArgumentType.getPlayers(context, "targets")) {
                                if (!BackroomsLevels.isInBackrooms(player.getWorld().getRegistryKey())) {
                                    countdown.put(player.getUuid(), 206);
                                    count++;
                                }
                            }
                            return count;
                        })));
    }

    // 命令注册回调可能在数据包重载时多次执行，定时器只需安装一次。
    static {
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> countdown.clear());
        ServerTickEvents.END_SERVER_TICK.register(server -> countdown.entrySet().removeIf(entry -> {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            if (player == null || !player.isAlive() || BackroomsLevels.isInBackrooms(player.getWorld().getRegistryKey())) return true;
            int ticks = entry.getValue() - 1;
            entry.setValue(ticks);
            if (ticks == 6) {
                SPBRevamped.sendCameraShakePacket(player, 1.5, 2.5);
                SPBRevamped.sendPersonalPlaySoundPacket(player, ModSounds.NO_ESCAPE, 1.0f, 1.0f);
            }
            if (ticks > 0) return false;
            var component = InitializeComponents.PLAYER.get(player);
            component.cancelTransition();
            component.enterBackrooms();
            return true;
        }));
    }
}
