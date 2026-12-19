package pangch.pangchMagicMod.craft;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import pangch.pangchMagicMod.MagicConfig;
import pangch.pangchMagicMod.spell.PlayerCasts;
import pangch.pangchMagicMod.spell.Rune;

import java.util.List;
import java.util.function.Consumer;

public final class SpellBookItem extends Item {

    private static final int RUNES_PER_LINE = 6;

    SpellBookItem(Properties properties) {
        super(properties);
    }

    /** 어느 손에든 든 마법서. 주로 쓰는 손이 먼저이고, 없으면 빈 아이템이다. */
    public static ItemStack held(Player player) {
        if (player.getMainHandItem().is(MagicContent.SPELL_BOOK)) return player.getMainHandItem();
        return player.getOffhandItem().is(MagicContent.SPELL_BOOK) ? player.getOffhandItem() : ItemStack.EMPTY;
    }

    public static List<Rune> runes(ItemStack book) {
        return book.getOrDefault(MagicContent.RUNES, List.of());
    }

    /** 든 마법서에 적힌 마법을 영창한다. */
    static void cast(ServerPlayer player, MagicConfig config) {
        ItemStack book = held(player);
        List<Rune> runes = runes(book);
        if (runes.isEmpty()) {
            player.sendOverlayMessage(Component.translatable(book.isEmpty()
                    ? "message.pangch-magic-mod.need_spell_book" : "message.pangch-magic-mod.empty_spell_book"));
            return;
        }
        PlayerCasts.chant(player, book, runes, config);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        List<Rune> runes = runes(stack);
        for (int start = 0; start < runes.size(); start += RUNES_PER_LINE) {
            MutableComponent line = Component.empty().withStyle(ChatFormatting.GRAY);
            for (int i = start; i < Math.min(start + RUNES_PER_LINE, runes.size()); i++) {
                if (i > 0) line.append(" → ");
                line.append(runes.get(i).displayName());
            }
            lines.accept(line);
        }
    }
}
