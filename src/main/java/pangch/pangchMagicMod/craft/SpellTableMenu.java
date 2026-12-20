package pangch.pangchMagicMod.craft;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import pangch.pangchMagicMod.spell.CraftMethod;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.spell.Node;
import pangch.pangchMagicMod.spell.Rune;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** 슬롯이 없는 메뉴. 제작대 앞에서 마법서나 스크롤을 들고 있는지 서버가 확인하는 데 쓴다. */
public final class SpellTableMenu extends AbstractContainerMenu {

    private final ContainerLevelAccess access;

    SpellTableMenu(int id, Inventory inventory) {
        this(id, ContainerLevelAccess.NULL);
    }

    SpellTableMenu(int id, ContainerLevelAccess access) {
        super(MagicContent.SPELL_TABLE_MENU, id);
        this.access = access;
    }

    /** 제작대에 펼치는 마법서나 스크롤. 주로 쓰는 손이 먼저이고, 없으면 빈 아이템이다. */
    public static ItemStack laid(Player player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (held.is(MagicContent.SPELL_BOOK) || held.is(MagicContent.SCROLL)) return held;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, MagicContent.SPELL_TABLE) && !laid(player).isEmpty();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }

    /** 제작대를 열지 않았거나, 마법서가 없거나, 아직 열리지 않은 슬롯에 적는 요청은 무시한다. */
    private static boolean canWrite(ServerPlayer player, int slot) {
        return player.containerMenu instanceof SpellTableMenu menu && menu.stillValid(player) && !SpellBookItem.held(player).isEmpty()
                && slot >= 0 && slot < Growth.slots(player);
    }

    /** 노드로 짠 마법을 적는다. 그 슬롯에 있던 룬은 지워진다. */
    static void save(ServerPlayer player, int slot, List<Node> nodes) {
        if (!canWrite(player, slot) || !Growth.knows(player, CraftMethod.NODE) || nodes.isEmpty()) return;
        List<Rune> glyphs = Rune.glyphs(Node.compile(nodes));
        if (glyphs.isEmpty()) return;
        if (!Growth.knows(player, glyphs)) {
            player.sendSystemMessage(Component.translatable("message.pangch-magic-mod.unknown_rune_save", slot + 1));
            return;
        }
        ItemStack book = SpellBookItem.held(player);
        write(book, MagicContent.NODES, slot, List.copyOf(nodes), List.of(), List::isEmpty);
        write(book, MagicContent.RUNES, slot, List.of(), List.of(), List::isEmpty);
        write(book, MagicContent.PHRASES, slot, Map.of(), Map.of(), Map::isEmpty);
    }

    /** 룬이 없으면 슬롯을 비운다. 그 슬롯에 있던 노드는 지워진다. */
    static void save(ServerPlayer player, int slot, List<Rune> runes, Map<Rune, String> phrases) {
        if (!canWrite(player, slot)) return;
        // 남의 마법서를 고칠 때는 화면에서도 배우지 않은 룬이 남아 있을 수 있다.
        if (!Growth.knows(player, runes)) {
            player.sendSystemMessage(Component.translatable("message.pangch-magic-mod.unknown_rune_save", slot + 1));
            return;
        }
        ItemStack book = SpellBookItem.held(player);
        Map<Rune, String> written = SpellBookItem.phrases(book, slot);
        Map<Rune, String> allowed = new EnumMap<>(Rune.class);
        phrases.forEach((rune, phrase) -> {
            String clean = StringUtil.filterText(phrase).strip();
            // 남이 써 둔 구절은 그 룬이 익숙하지 않아도 그대로 둘 수 있다.
            boolean permitted = Growth.canRephrase(player, rune) || clean.equals(written.get(rune));
            if (permitted && !clean.isEmpty() && runes.contains(rune)) allowed.put(rune, clean);
        });
        write(book, MagicContent.NODES, slot, List.of(), List.of(), List::isEmpty);
        write(book, MagicContent.RUNES, slot, List.copyOf(runes), List.of(), List::isEmpty);
        write(book, MagicContent.PHRASES, slot, Map.copyOf(allowed), Map.of(), Map::isEmpty);
    }

    /** 앞의 빈 슬롯은 빈 값으로 채우고, 끝의 빈 슬롯은 남기지 않는다. */
    private static <T> void write(ItemStack book, DataComponentType<List<T>> type, int slot, T value, T empty, Predicate<T> isEmpty) {
        List<T> slots = new ArrayList<>(book.getOrDefault(type, List.of()));
        while (slots.size() <= slot) slots.add(empty);
        slots.set(slot, value);
        while (!slots.isEmpty() && isEmpty.test(slots.getLast())) slots.removeLast();
        if (slots.isEmpty()) {
            book.remove(type);
        } else {
            book.set(type, List.copyOf(slots));
        }
    }
}
