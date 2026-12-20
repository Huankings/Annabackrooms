package annina.command;

import annina.SPBRevamped;
import annina.cca_stuff.InitializeComponents;
import annina.cca_stuff.WorldEvents;
import annina.init.ModSounds;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

public class SkinwalkerCommand {
    public static void register(CommandDispatcher<ServerCommandSource> dispatcher, CommandRegistryAccess access,
                                CommandManager.RegistrationEnvironment environment) {
        dispatcher.register(CommandManager.literal("skinwalker").requires(source -> source.hasPermissionLevel(2))
                .then(CommandManager.argument("targets", EntityArgumentType.player()).executes(context -> {
                    var target = EntityArgumentType.getPlayer(context, "targets");
                    if (!InitializeComponents.EVENTS.get(target.getWorld()).capture(target)) {
                        throw new SimpleCommandExceptionType(Text.translatable("commands.annina.skinwalker.busy")).create();
                    }
                    return 1;
                })));
        dispatcher.register(CommandManager.literal("release").requires(source -> source.hasPermissionLevel(2))
                .then(CommandManager.argument("targets", EntityArgumentType.player()).executes(context -> {
                    var target = EntityArgumentType.getPlayer(context, "targets");
                    WorldEvents events = InitializeComponents.EVENTS.get(target.getWorld());
                    if (!events.releaseIfCaptured(target)) {
                        throw new SimpleCommandExceptionType(Text.translatable("commands.annina.skinwalker.absent")).create();
                    }
                    SPBRevamped.sendPersonalPlaySoundPacket(target, ModSounds.SKINWALKER_RELEASE, 1.0f, 1.0f);
                    return 1;
                })));
    }
}
