package annina.command;

import annina.cca_stuff.InitializeComponents;
import annina.init.BackroomsLevels;
import annina.world.levels.BackroomsLevel;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;

public final class LevelCommand {
    public static void register(CommandDispatcher<ServerCommandSource> dispatcher, CommandRegistryAccess access,
                                CommandManager.RegistrationEnvironment environment) {
        dispatcher.register(CommandManager.literal("level")
                .requires(source -> source.hasPermissionLevel(2))
                .then(CommandManager.argument("level", StringArgumentType.word())
                        .suggests((context, builder) -> {
                            for (BackroomsLevel level : BackroomsLevels.BACKROOMS_LEVELS) builder.suggest(level.getLevelId());
                            return builder.buildFuture();
                        }).executes(context -> {
                            ServerCommandSource source = context.getSource();
                            ServerPlayerEntity player = source.getPlayerOrThrow();
                            String id = StringArgumentType.getString(context, "level");
                            BackroomsLevel level = BackroomsLevels.getById(id).orElse(null);
                            ServerWorld destination = level == null ? null : source.getServer().getWorld(level.getWorldKey());
                            if (destination == null) {
                                source.sendError(Text.translatable("spb-revamped.command.level.missing", id));
                                return 0;
                            }

                            // 管理员调试只移动执行者。中断旧过场，避免倒计时结束又被传回去。
                            var component = InitializeComponents.PLAYER.get(player);
                            InitializeComponents.EVENTS.get(player.getWorld()).releaseIfCaptured(player);
                            component.cancelTransition();
                            Vec3d pos = level.getSpawnPos();
                            if (level.getWorldKey() == World.OVERWORLD) {
                                pos = player.getSpawnPointDimension() == World.OVERWORLD
                                        ? player.getRespawnTarget(true, TeleportTarget.NO_OP).pos()
                                        : player.getWorldSpawnPos(destination, destination.getSpawnPos()).toBottomCenterPos();
                            }
                            TeleportTarget target = new TeleportTarget(destination, pos, Vec3d.ZERO,
                                    annina.world.levels.BranchRoutes.entryYaw(destination), 0, TeleportTarget.ADD_PORTAL_CHUNK_TICKET);
                            if (player.teleportTo(target) == null) return 0;
                            player.fallDistance = 0;
                            if (level.getWorldKey() == World.OVERWORLD) component.loadPlayerSavedInventory();
                            component.sync();
                            return 1;
                        })));
    }
}
