package pangch.pangchMagicMod.craft;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import pangch.pangchMagicMod.MagicConfig;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.spell.PlayerCasts;
import pangch.pangchMagicMod.spell.Rune;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static pangch.pangchMagicMod.TestPlayers.join;
import static pangch.pangchMagicMod.TestPlayers.players;

public class SpellTableGameTest {

    private static final BlockPos TABLE = new BlockPos(2, 1, 2);
    private static final List<Rune> BOLT = List.of(Rune.SHOOT, Rune.DAMAGE, Rune.PUSH);

    @GameTest
    public void savesOnlyAtTheTableWithABook(GameTestHelper helper) {
        ServerPlayer player = join(helper, new GameProfile(UUID.randomUUID(), "crafter"));
        player.snapTo(helper.absoluteVec(new Vec3(1.5, 1, 1.5)), 0, 0);
        helper.setBlock(TABLE, MagicContent.SPELL_TABLE);

        helper.useBlock(TABLE, player);
        helper.assertFalse(player.containerMenu instanceof SpellTableMenu, "table should not open without a book");

        ItemStack book = new ItemStack(MagicContent.SPELL_BOOK);
        player.setItemInHand(InteractionHand.OFF_HAND, book);
        SpellTableMenu.save(player, 0, BOLT, Map.of());
        helper.assertFalse(book.has(MagicContent.RUNES), "runes saved without opening the table");

        helper.useBlock(TABLE, player);
        SpellTableMenu.save(player, 0, BOLT, Map.of());
        helper.assertValueEqual(SpellBookItem.runes(book, 0), BOLT, "runes saved at the table");
        SpellTableMenu.save(player, 1, BOLT, Map.of());
        SpellTableMenu.save(player, -1, BOLT, Map.of());
        helper.assertValueEqual(SpellBookItem.spells(book), List.of(BOLT), "spells after writing to locked slots");
        player.setAttached(Growth.SLOTS, 3);
        SpellTableMenu.save(player, 2, BOLT, Map.of());
        helper.assertValueEqual(SpellBookItem.spells(book), List.of(BOLT, List.<Rune>of(), BOLT), "spells after skipping a slot");
        SpellTableMenu.save(player, 2, List.of(Rune.SELF, Rune.REPEAT), Map.of());
        helper.assertValueEqual(SpellBookItem.runes(book, 2), BOLT, "runes after writing an unknown rune");
        SpellTableMenu.save(player, 2, List.of(), Map.of());
        helper.assertValueEqual(SpellBookItem.spells(book), List.of(BOLT), "empty slots at the end should be dropped");
        SpellTableMenu.save(player, 0, List.of(), Map.of());
        helper.assertFalse(book.has(MagicContent.RUNES), "saving no runes should clear the book");

        player.snapTo(helper.absoluteVec(new Vec3(1.5, 1, 1.5)).add(0, 20, 0), 0, 0);
        SpellTableMenu.save(player, 0, BOLT, Map.of());
        helper.assertFalse(book.has(MagicContent.RUNES), "runes saved from far away");

        players(helper).remove(player);
        helper.succeed();
    }

    @GameTest
    public void runesSurviveSavingAndOversizedRequestsAreRejected(GameTestHelper helper) {
        ItemStack book = new ItemStack(MagicContent.SPELL_BOOK);
        List<List<Rune>> spells = List.of(BOLT, List.of(), List.of(Rune.SELF));
        book.set(MagicContent.RUNES, spells);
        book.set(MagicContent.PHRASES, List.of(Map.of(), Map.of(Rune.SELF, "나")));
        RegistryOps<Tag> ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Tag saved = ItemStack.CODEC.encodeStart(ops, book).getOrThrow();
        helper.assertTrue(saved.toString().contains("shoot"), "runes should be saved by name");
        helper.assertValueEqual(SpellBookItem.spells(ItemStack.CODEC.parse(ops, saved).getOrThrow()), spells, "spells after loading");
        helper.assertValueEqual(SpellBookItem.phrases(ItemStack.CODEC.parse(ops, saved).getOrThrow(), 1), Map.of(Rune.SELF, "나"), "phrases after loading");
        Tag oldBook = Rune.LIST_CODEC.encodeStart(ops, BOLT).getOrThrow();
        helper.assertValueEqual(MagicContent.RUNES.codec().parse(ops, oldBook).getOrThrow(), List.of(BOLT), "book from before slots");

        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        SaveRunesPayload.CODEC.encode(buf, new SaveRunesPayload(0, BOLT, Map.of(Rune.SHOOT, "가라")));
        helper.assertValueEqual(SaveRunesPayload.CODEC.decode(buf), new SaveRunesPayload(0, BOLT, Map.of(Rune.SHOOT, "가라")), "payload after sending");

        buf.writeVarInt(0);
        buf.writeVarInt(Rune.MAX_RUNES + 1);
        for (int i = 0; i <= Rune.MAX_RUNES; i++) buf.writeEnum(Rune.SELF);
        try {
            SaveRunesPayload.CODEC.decode(buf);
        } catch (DecoderException expected) {
            helper.succeed();
            return;
        }
        helper.fail("oversized rune list was accepted");
    }

    @GameTest
    public void onlyFamiliarRunesCanBeRephrased(GameTestHelper helper) {
        ServerPlayer player = join(helper, new GameProfile(UUID.randomUUID(), "poet"));
        player.snapTo(helper.absoluteVec(new Vec3(1.5, 1, 1.5)), 0, 0);
        helper.setBlock(TABLE, MagicContent.SPELL_TABLE);
        ItemStack book = new ItemStack(MagicContent.SPELL_BOOK);
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        helper.useBlock(TABLE, player);

        SpellTableMenu.save(player, 0, BOLT, Map.of(Rune.SHOOT, "가라"));
        helper.assertFalse(book.has(MagicContent.PHRASES), "phrase of an unfamiliar rune was written");
        book.set(MagicContent.PHRASES, List.of(Map.of(Rune.SHOOT, "가라")));
        SpellTableMenu.save(player, 0, BOLT, Map.of(Rune.SHOOT, "가라", Rune.PUSH, "물러서라"));
        helper.assertValueEqual(SpellBookItem.phrases(book, 0), Map.of(Rune.SHOOT, "가라"), "phrases written by someone else should stay");

        player.setGameMode(GameType.CREATIVE);
        SpellTableMenu.save(player, 0, BOLT, Map.of(Rune.SHOOT, " §c가\n라 ", Rune.DAMAGE, "  ", Rune.SELF, "나"));
        helper.assertValueEqual(SpellBookItem.phrases(book, 0), Map.of(Rune.SHOOT, "c가라"), "phrases should be cleaned");
        SpellTableMenu.save(player, 0, BOLT, Map.of());
        helper.assertFalse(book.has(MagicContent.PHRASES), "clearing the phrases");
        players(helper).remove(player);
        helper.succeed();
    }

    @GameTest
    public void castsOnlyFromOwnSlots(GameTestHelper helper) {
        ServerPlayer player = join(helper, new GameProfile(UUID.randomUUID(), "borrower"));
        ItemStack book = new ItemStack(MagicContent.SPELL_BOOK);
        book.set(MagicContent.RUNES, List.of(List.of(Rune.WAIT), List.of(Rune.WAIT)));
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        SpellBookItem.cast(player, 1, new MagicConfig());
        helper.runAfterDelay(2, () -> {
            helper.assertFalse(player.hasAttached(PlayerCasts.CIRCLE), "locked slot should not be cast");
            SpellBookItem.cast(player, 0, new MagicConfig());
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(player.hasAttached(PlayerCasts.CIRCLE), "own slot should be cast");
                players(helper).remove(player);
                helper.succeed();
            });
        });
    }

    @GameTest
    public void recipesAndDropWork(GameTestHelper helper) {
        ItemStack book = new ItemStack(Items.BOOK), shard = new ItemStack(Items.AMETHYST_SHARD), obsidian = new ItemStack(Items.OBSIDIAN);
        assertCrafts(helper, CraftingInput.of(2, 1, List.of(book, shard)), new ItemStack(MagicContent.SPELL_BOOK));
        assertCrafts(helper, CraftingInput.of(3, 3, List.of(ItemStack.EMPTY, book, ItemStack.EMPTY, shard, obsidian, shard, obsidian, obsidian, obsidian)),
                new ItemStack(MagicContent.SPELL_TABLE));

        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        helper.assertTrue(pickaxe.isCorrectToolForDrops(MagicContent.SPELL_TABLE.defaultBlockState()), "pickaxe should mine the table");
        List<ItemStack> drops = Block.getDrops(MagicContent.SPELL_TABLE.defaultBlockState(), helper.getLevel(), helper.absolutePos(TABLE), null, null, pickaxe);
        helper.assertTrue(drops.size() == 1 && drops.getFirst().is(MagicContent.SPELL_TABLE.asItem()), "table should drop itself");
        helper.succeed();
    }

    private static void assertCrafts(GameTestHelper helper, CraftingInput input, ItemStack expected) {
        ItemStack result = helper.getLevel().getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
        helper.assertTrue(ItemStack.isSameItemSameComponents(result, expected), "expected " + expected + " but got " + result);
    }
}
