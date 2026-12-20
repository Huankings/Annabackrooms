package annina.command;

import com.mojang.brigadier.CommandDispatcher;
import annina.cca_stuff.InitializeComponents;
import annina.cca_stuff.PlayerComponent;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Collection;

public class GimmeMyInventoryBack {

    public static void register(CommandDispatcher<ServerCommandSource> serverCommandSourceCommandDispatcher, CommandRegistryAccess commandRegistryAccess, CommandManager.RegistrationEnvironment registrationEnvironment) {
        serverCommandSourceCommandDispatcher.register(
                CommandManager.literal("gimmmiemyinventoryback")
                        .requires(source -> source.hasPermissionLevel(2))
                        .then(CommandManager.argument("targets", EntityArgumentType.players())
                                .executes(context -> execute(context.getSource(),
                                                EntityArgumentType.getPlayers(context, "targets")
                                        )
                                )
                        )
        );
    }

    private static int execute(ServerCommandSource source, Collection<ServerPlayerEntity> targets) {
        int restored = 0;
        for (ServerPlayerEntity player : targets) {
            PlayerComponent component = InitializeComponents.PLAYER.get(player);
            if (component.loadPlayerSavedInventory()) restored++;
        }
        if (restored == 0) source.sendError(net.minecraft.text.Text.translatable("commands.annina.inventory.empty"));
        return restored;
    }

}
