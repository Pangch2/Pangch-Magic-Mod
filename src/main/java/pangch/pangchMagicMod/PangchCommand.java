package pangch.pangchMagicMod;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.vitals.PlayerVitals;

final class PangchCommand {

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("pangch")
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(Commands.literal("see").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    Component status = Component.empty().append(PlayerVitals.describe(player)).append("\n").append(Growth.describe(player));
                    // 다른 관리자에게 알리지 않는다. 마나는 남에게 보이면 안 된다.
                    context.getSource().sendSuccess(() -> status, false);
                    return 1;
                })));
    }
}
