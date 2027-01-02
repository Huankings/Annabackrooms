package annina.command;

import annina.cca_stuff.InitializeComponents;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/** 管理员按在线玩家授予或撤销后室视角与玩家列表豁免。命令权限与被豁免的身份互相独立。 */
public final class BackroomsViewCommand {
    private BackroomsViewCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher, CommandRegistryAccess access,
                                CommandManager.RegistrationEnvironment environment) {
        dispatcher.register(literal("backroomsview").requires(source -> source.hasPermissionLevel(2))
                .then(literal("get").then(argument("targets", EntityArgumentType.players())
                        .executes(ctx -> execute(ctx, false))))
                .then(literal("exempt").then(argument("targets", EntityArgumentType.players())
                        .then(argument("enabled", BoolArgumentType.bool()).executes(ctx -> execute(ctx, true))))));
    }

    private static int execute(CommandContext<ServerCommandSource> ctx, boolean update) throws CommandSyntaxException {
        var targets = EntityArgumentType.getPlayers(ctx, "targets");
        for (var player : targets) {
            var state = InitializeComponents.PLAYER.get(player);
            if (update) state.setViewExempt(BoolArgumentType.getBool(ctx, "enabled"));
            // 查询只回复执行者。写入时按原版管理命令的规则通知管理员，不公开被抓捕或旁观状态。
            String key = state.isViewExempt() ? "commands.annina.view.exempt" : "commands.annina.view.restricted";
            ctx.getSource().sendFeedback(() -> Text.translatable(key, player.getDisplayName()), update);
        }
        return targets.size();
    }
}
