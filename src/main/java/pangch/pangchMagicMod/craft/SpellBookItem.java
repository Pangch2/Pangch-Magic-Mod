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
import org.jspecify.annotations.Nullable;
import pangch.pangchMagicMod.MagicConfig;
import pangch.pangchMagicMod.spell.Code;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.spell.Memo;
import pangch.pangchMagicMod.spell.Node;
import pangch.pangchMagicMod.spell.PlayerCasts;
import pangch.pangchMagicMod.spell.Rune;
import pangch.pangchMagicMod.spell.Spell;

import java.util.List;
import java.util.Map;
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

    static List<List<Rune>> spells(ItemStack book) {
        return book.getOrDefault(MagicContent.RUNES, List.of());
    }

    /** 슬롯에 적힌 룬. 비어 있으면 빈 목록이다. */
    public static List<Rune> runes(ItemStack book, int slot) {
        List<List<Rune>> spells = spells(book);
        return slot < spells.size() ? spells.get(slot) : List.of();
    }

    /** 슬롯에 노드로 짠 마법. 없으면 빈 목록이다. */
    public static List<Node> nodes(ItemStack book, int slot) {
        List<List<Node>> graphs = book.getOrDefault(MagicContent.NODES, List.of());
        return slot < graphs.size() ? graphs.get(slot) : List.of();
    }

    /** 슬롯에 적힌 마법. 비어 있으면 null이다. */
    static @Nullable Spell spell(ItemStack book, int slot) {
        if (!nodes(book, slot).isEmpty()) return Node.compile(nodes(book, slot));
        return runes(book, slot).isEmpty() ? null : Rune.compile(runes(book, slot));
    }

    /** 슬롯의 마법을 영창할 때 읊는 룬. 비어 있으면 빈 목록이다. */
    public static List<Rune> glyphs(ItemStack book, int slot) {
        return nodes(book, slot).isEmpty() ? runes(book, slot) : Rune.glyphs(Node.compile(nodes(book, slot)));
    }

    /** 슬롯의 마법에서 제작자가 직접 쓴 구절 */
    public static Map<Rune, String> phrases(ItemStack book, int slot) {
        List<Map<Rune, String>> phrases = book.getOrDefault(MagicContent.PHRASES, List.of());
        return slot < phrases.size() ? phrases.get(slot) : Map.of();
    }

    /** 슬롯에 기억한 마법이나, 없으면 든 마법서의 그 슬롯에 적힌 마법을 영창한다. 슬롯이 더 많은 사람의 책이라도 자기 슬롯까지만 쓸 수 있다. */
    static void cast(ServerPlayer player, int slot, MagicConfig config) {
        boolean owned = slot < Growth.slots(player);
        Memo memo = Memo.of(player, slot);
        if (owned && !memo.isEmpty()) {
            try {
                Spell spell = Memo.compile(player, memo.source());
                PlayerCasts.chant(player, null, spell, Rune.glyphs(spell), Map.of(), config);
            } catch (Code.CodeException e) {
                // 부르던 다른 마법을 잊었을 수 있다.
                player.sendSystemMessage(e.reason());
            }
            return;
        }
        ItemStack book = held(player);
        if (book.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.pangch-magic-mod.need_spell_book"));
            return;
        }
        Spell spell = owned ? spell(book, slot) : null;
        if (spell == null || glyphs(book, slot).isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.pangch-magic-mod.empty_slot", slot + 1));
            return;
        }
        PlayerCasts.chant(player, book, spell, glyphs(book, slot), phrases(book, slot), config);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        int written = Math.max(spells(stack).size(), stack.getOrDefault(MagicContent.NODES, List.of()).size());
        for (int slot = 0; slot < written; slot++) {
            List<Rune> runes = glyphs(stack, slot);
            for (int start = 0; start < runes.size(); start += RUNES_PER_LINE) {
                MutableComponent line = Component.literal(start == 0 ? slot + 1 + ". " : " → ").withStyle(ChatFormatting.GRAY);
                lines.accept(line.append(describe(runes.subList(start, Math.min(start + RUNES_PER_LINE, runes.size())))));
            }
        }
    }

    public static Component describe(List<Rune> runes) {
        MutableComponent text = Component.empty();
        for (int i = 0; i < runes.size(); i++) {
            if (i > 0) text.append(" → ");
            text.append(runes.get(i).displayName());
        }
        return text;
    }
}
