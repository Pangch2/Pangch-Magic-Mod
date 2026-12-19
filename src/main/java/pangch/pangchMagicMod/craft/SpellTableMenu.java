package pangch.pangchMagicMod.craft;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.spell.Rune;

import java.util.ArrayList;
import java.util.List;

/** 슬롯이 없는 메뉴. 제작대 앞에서 마법서를 들고 있는지 서버가 확인하는 데 쓴다. */
public final class SpellTableMenu extends AbstractContainerMenu {

    private final ContainerLevelAccess access;

    SpellTableMenu(int id, Inventory inventory) {
        this(id, ContainerLevelAccess.NULL);
    }

    SpellTableMenu(int id, ContainerLevelAccess access) {
        super(MagicContent.SPELL_TABLE_MENU, id);
        this.access = access;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, MagicContent.SPELL_TABLE) && !SpellBookItem.held(player).isEmpty();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }

    /** 제작대를 열지 않았거나 아직 열리지 않은 슬롯에 적는 요청은 무시한다. 룬이 없으면 슬롯을 비운다. */
    // shortcut: 지금은 모든 룬이 시작 룬이라 배운 룬인지 확인하지 않는다, 룬 해금을 넣을 때 확인을 추가한다
    static void save(ServerPlayer player, int slot, List<Rune> runes) {
        if (!(player.containerMenu instanceof SpellTableMenu menu) || !menu.stillValid(player)) return;
        if (slot < 0 || slot >= Growth.slots(player)) return;
        ItemStack book = SpellBookItem.held(player);
        List<List<Rune>> spells = new ArrayList<>(SpellBookItem.spells(book));
        while (spells.size() <= slot) spells.add(List.of());
        spells.set(slot, List.copyOf(runes));
        while (!spells.isEmpty() && spells.getLast().isEmpty()) spells.removeLast();
        if (spells.isEmpty()) {
            book.remove(MagicContent.RUNES);
        } else {
            book.set(MagicContent.RUNES, List.copyOf(spells));
        }
    }
}
