package pangch.pangchMagicMod;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.vitals.PlayerVitals;
import pangch.pangchMagicMod.vitals.Vitals;
import pangch.pangchMagicMod.vitals.VitalsSystem;

import java.util.function.Function;

final class PangchCommand {

    private static final double MAX_LEVEL = 1000;

    private interface Setter {
        void set(Vitals vitals, int id, double value);
    }

    /** 대상에게 할 일을 하고 보여줄 결과를 준다. */
    private interface Action {
        Component run(CommandContext<CommandSourceStack> context, ServerPlayer player);
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("pangch")
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(targeted(Commands.literal("see"), (context, player) ->
                        Component.empty().append(PlayerVitals.describe(player)).append("\n").append(Growth.describe(player))))
                .then(Commands.literal("set")
                        // 현재 값은 최대치를 넘지 않는다. 0으로 정하면 고갈되어 죽는다.
                        .then(stat("mana", 0, (v, id, value) -> v.mana[id] = Math.min(value, VitalsSystem.maxMana(v, id))))
                        .then(stat("max_mana", 1, (v, id, value) -> {
                            v.maxMana[id] = value;
                            v.mana[id] = Math.min(v.mana[id], VitalsSystem.maxMana(v, id));
                        }))
                        .then(stat("mana_regen", 0, (v, id, value) -> v.manaRegen[id] = value))
                        .then(stat("life", 0, (v, id, value) -> v.life[id] = Math.min(value, VitalsSystem.maxLife(v, id))))
                        .then(stat("max_life", 1, (v, id, value) -> {
                            v.maxLife[id] = value;
                            v.life[id] = Math.min(v.life[id], VitalsSystem.maxLife(v, id));
                        }))
                        .then(stat("life_regen", 0, (v, id, value) -> v.baseLifeRegen[id] = value))
                        // 경지 레벨은 마력정밀도다.
                        .then(number("level", 0, MAX_LEVEL, value -> (context, player) -> {
                            Growth.setPrecision(player, value);
                            return Growth.describe(player);
                        }))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> stat(String name, double min, Setter setter) {
        return number(name, min, VitalsSystem.MAX, value -> (context, player) -> {
            setter.set(PlayerVitals.VITALS, PlayerVitals.id(player), value);
            return PlayerVitals.describe(player);
        });
    }

    private static LiteralArgumentBuilder<CommandSourceStack> number(String name, double min, double max, Function<Double, Action> action) {
        return Commands.literal(name).then(targeted(Commands.argument("value", DoubleArgument.doubleArg(min, max)),
                (context, player) -> action.apply(DoubleArgument.getDouble(context, "value")).run(context, player)));
    }

    /** 뒤에 플레이어를 적으면 그 사람에게, 없으면 자신에게 한다. */
    private static <T extends ArgumentBuilder<CommandSourceStack, T>> T targeted(T node, Action action) {
        return node
                .executes(context -> run(context, context.getSource().getPlayerOrException(), action))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(context -> run(context, EntityArgument.getPlayer(context, "player"), action)));
    }

    private static int run(CommandContext<CommandSourceStack> context, ServerPlayer player, Action action) {
        Component result = Component.empty().append(player.getDisplayName()).append("\n").append(action.run(context, player));
        // 다른 관리자에게 알리지 않는다. 마나는 남에게 보이면 안 된다.
        context.getSource().sendSuccess(() -> result, false);
        return 1;
    }
}
