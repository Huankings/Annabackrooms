package annina.command;

import annina.cca_stuff.InitializeComponents;
import annina.mood.MoodConstants;
import annina.mood.PlayerLifeState;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.List;
import java.util.Locale;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/** 管理员理智调试。数值单位与存档一致，1 为 100%；省略目标时只操作执行人。 */
public final class MoodCommand {
    private MoodCommand() {}

    private enum Action { GET, SET, ADD, RESET, ALIVE }

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher, CommandRegistryAccess access,
                                CommandManager.RegistrationEnvironment environment) {
        dispatcher.register(literal("mood").requires(source -> source.hasPermissionLevel(2))
                .then(targets(literal("get"), Action.GET))
                .then(literal("set").then(targets(argument("amount",
                        DoubleArgumentType.doubleArg(MoodConstants.MIN, MoodConstants.MAX)), Action.SET)))
                .then(literal("add").then(targets(argument("amount",
                        DoubleArgumentType.doubleArg(-MoodConstants.MAX, MoodConstants.MAX)), Action.ADD)))
                .then(targets(literal("reset"), Action.RESET))
                .then(literal("debug").then(literal("alive").then(
                        targets(argument("enabled", BoolArgumentType.bool()), Action.ALIVE)))));
    }

    private static ArgumentBuilder<ServerCommandSource, ?> targets(ArgumentBuilder<ServerCommandSource, ?> node, Action action) {
        return node.executes(ctx -> execute(ctx, action, false))
                .then(argument("targets", EntityArgumentType.players()).executes(ctx -> execute(ctx, action, true)));
    }

    private static int execute(CommandContext<ServerCommandSource> ctx, Action action, boolean explicit) throws CommandSyntaxException {
        ServerCommandSource source = ctx.getSource();
        // 先固定选择器的结果，再执行可能引发死亡、释放替身或切换模式的操作。
        var players = explicit ? List.copyOf(EntityArgumentType.getPlayers(ctx, "targets")) : List.of(source.getPlayerOrThrow());
        for (ServerPlayerEntity player : players) {
            var mood = InitializeComponents.MOOD.get(player);
            switch (action) {
                case SET -> mood.setByCommand(DoubleArgumentType.getDouble(ctx, "amount"));
                case ADD -> mood.setByCommand(mood.value() + DoubleArgumentType.getDouble(ctx, "amount"));
                case RESET -> mood.setByCommand(MoodConstants.FULL);
                case ALIVE -> mood.setDebugAlive(BoolArgumentType.getBool(ctx, "enabled"));
                case GET -> { }
            }
            double percent = mood.value() * 100;
            double perMinute = mood.naturalChange() * MoodConstants.TICKS_PER_MINUTE * 100;
            Text feedback = action == Action.GET
                    ? Text.translatable("commands.annina.mood.info", player.getDisplayName(),
                            format("%.5f", mood.value()), format("%.2f", percent), format("%.2f", MoodConstants.MAX * 100),
                            player.getWorld().getRegistryKey().getValue().toString(), flag(PlayerLifeState.participates(player)),
                            format("%+.2f", perMinute), flag(mood.hasAliveOverride()))
                    : Text.translatable("commands.annina.mood.result", player.getDisplayName(),
                            format("%.2f", percent), flag(PlayerLifeState.participates(player)), flag(mood.hasAliveOverride()));
            source.sendFeedback(() -> feedback, action != Action.GET);
        }
        return players.size();
    }

    private static String format(String pattern, double value) {
        return String.format(Locale.ROOT, pattern, value);
    }

    private static Text flag(boolean enabled) {
        return Text.translatable(enabled ? "commands.annina.mood.on" : "commands.annina.mood.off");
    }
}
