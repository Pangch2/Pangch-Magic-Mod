package pangch.pangchMagicMod.craft;

import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.spell.Magic;
import pangch.pangchMagicMod.spell.Node;
import pangch.pangchMagicMod.spell.PlayerCasts;
import pangch.pangchMagicMod.spell.Rune;
import pangch.pangchMagicMod.spell.Spell;
import pangch.pangchMagicMod.vitals.PlayerVitals;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** 마법 하나를 담은 두루마리. 마나가 함께 담겨 있어 읽으면 한 번 쓰고 사라진다. */
public final class ScrollItem extends Item {

    /** 툴팁 한 줄의 글자 수 */
    private static final int LINE = 34;

    ScrollItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(Magic magic) {
        ItemStack stack = new ItemStack(MagicContent.SCROLL);
        stack.set(MagicContent.MAGIC, magic);
        return stack;
    }

    /** 담긴 마법을 이루는 룬. 실행하는 순서대로이고, 빈 스크롤이면 비어 있다. */
    public static List<Rune> runes(ItemStack scroll) {
        Magic magic = scroll.get(MagicContent.MAGIC);
        return magic == null ? SpellBookItem.glyphs(scroll, 0) : Rune.glyphs(magic.spell());
    }

    /** 담긴 마법을 노드로 옮긴 것. 이름난 마법에는 노드로 짤 수 없는 조각도 있다. */
    public static List<Node> nodes(ItemStack scroll) {
        Magic magic = scroll.get(MagicContent.MAGIC);
        if (magic != null) return Node.from(magic.spell());
        List<Node> nodes = SpellBookItem.nodes(scroll, 0);
        return nodes.isEmpty() ? Node.fromRunes(SpellBookItem.runes(scroll, 0)) : nodes;
    }

    public static String code(ItemStack scroll) {
        return Node.toCode(nodes(scroll), !scroll.has(MagicContent.MAGIC));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer reader)) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        Magic magic = stack.get(MagicContent.MAGIC);
        Spell written = SpellBookItem.spell(stack, 0);
        if (magic == null && written == null) return InteractionResult.FAIL;
        NameAndId owner = stack.get(MagicContent.OWNER);
        if (owner != null && !owner.id().equals(player.getUUID())) return refuse(reader, "not_your_scroll");
        if (magic == null) return result(PlayerCasts.read(reader, stack, stack.getHoverName(), SpellBookItem.glyphs(stack, 0), written, null));
        if (player.isShiftKeyDown() && magic.takesDestination()) {
            stack.set(MagicContent.DESTINATION, GlobalPos.of(level.dimension(), player.blockPosition()));
            tell(reader, "destination_written");
            return InteractionResult.SUCCESS;
        }
        GlobalPos destination = stack.get(MagicContent.DESTINATION);
        if (destination == null && magic.needsDestination()) return refuse(reader, "need_destination");
        return result(PlayerCasts.read(reader, stack, magic.displayName(), magic.glyphs(), magic.spell(), destination));
    }

    private static InteractionResult result(boolean started) {
        return started ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    private static InteractionResult refuse(ServerPlayer player, String message) {
        tell(player, message);
        return InteractionResult.FAIL;
    }

    private static void tell(ServerPlayer player, String message) {
        player.sendOverlayMessage(Component.translatable("message.pangch-magic-mod." + message));
    }

    /** 주인 있는 스크롤을 들고 있으면 누구나 쓸 수 있게 바꾸고, 마법서를 들고 있으면 첫 마법을 자기만 쓸 수 있는 스크롤로 옮긴다. */
    public static void sing(ServerPlayer caster) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = caster.getItemInHand(hand);
            if (held.is(MagicContent.SCROLL) && held.remove(MagicContent.OWNER) != null) {
                tell(caster, "scroll_shared");
                return;
            }
            if (!held.is(MagicContent.SPELL_BOOK)) continue;
            List<Rune> glyphs = SpellBookItem.glyphs(held, 0);
            if (glyphs.isEmpty() || !Growth.knows(caster, glyphs)) continue;
            ItemStack scroll = new ItemStack(MagicContent.SCROLL);
            if (SpellBookItem.nodes(held, 0).isEmpty()) scroll.set(MagicContent.RUNES, List.of(SpellBookItem.runes(held, 0)));
            else scroll.set(MagicContent.NODES, List.of(SpellBookItem.nodes(held, 0)));
            scroll.set(MagicContent.OWNER, new NameAndId(caster.getGameProfile()));
            caster.getInventory().placeItemBackInInventory(scroll, Prediction.SERVER_ONLY);
            tell(caster, "scroll_made");
            return;
        }
        tell(caster, "nothing_to_sing");
    }

    /** 툴팁은 줄을 바꾸지 않으므로 낱말 사이에서 끊는다. */
    private static void wrap(String text, Consumer<Component> lines) {
        for (int start = 0, end; start < text.length(); start = end + 1) {
            end = text.length() - start <= LINE ? text.length() : text.lastIndexOf(' ', start + LINE);
            if (end <= start) end = text.length();
            lines.accept(Component.literal(text.substring(start, end)).withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public Component getName(ItemStack stack) {
        Magic magic = stack.get(MagicContent.MAGIC);
        return magic == null ? super.getName(stack) : Component.translatable("item.pangch-magic-mod.scroll.of", magic.displayName());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        Magic magic = stack.get(MagicContent.MAGIC);
        if (magic != null) {
            lines.accept(magic.element().displayName());
            wrap(magic.description().getString(), lines);
            lines.accept(Component.translatable("item.pangch-magic-mod.scroll.mana", String.format(Locale.ROOT, "%,.0f", magic.mana())).withColor(PlayerVitals.MANA_COLOR));
        } else if (!SpellBookItem.glyphs(stack, 0).isEmpty()) lines.accept(SpellBookItem.describe(SpellBookItem.glyphs(stack, 0)));
        NameAndId owner = stack.get(MagicContent.OWNER);
        if (owner != null) lines.accept(Component.translatable("item.pangch-magic-mod.scroll.owner", owner.name()).withStyle(ChatFormatting.GRAY));
        GlobalPos place = stack.get(MagicContent.DESTINATION);
        if (place != null) lines.accept(Component.literal(place.dimension().identifier() + " " + place.pos().toShortString()).withStyle(ChatFormatting.GRAY));
        else if (magic != null && magic.takesDestination()) lines.accept(Component.translatable("item.pangch-magic-mod.scroll.write_place").withStyle(ChatFormatting.GRAY));
    }
}
