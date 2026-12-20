package pangch.pangchMagicMod.craft;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import pangch.pangchMagicMod.MagicConfig;
import pangch.pangchMagicMod.spell.CraftMethod;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.spell.Magic;
import pangch.pangchMagicMod.spell.Node;
import pangch.pangchMagicMod.spell.PlayerCasts;
import pangch.pangchMagicMod.spell.Rune;
import pangch.pangchMagicMod.spell.TestCasts;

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

    /** 스크롤은 쓰이지 않고 펼쳐지며, 마법서 없이는 적을 수 없다. 노드와 코드는 경지가 올라야 보인다. */
    @GameTest
    public void scrollsAreReadAtTheTable(GameTestHelper helper) {
        ServerPlayer player = join(helper, new GameProfile(UUID.randomUUID(), "reader"));
        player.snapTo(helper.absoluteVec(new Vec3(1.5, 1, 1.5)), 0, 0);
        helper.setBlock(TABLE, MagicContent.SPELL_TABLE);
        ItemStack scroll = ScrollItem.of(Magic.COLD_SHOT);
        player.setItemInHand(InteractionHand.MAIN_HAND, scroll);
        helper.useBlock(TABLE, player);
        helper.assertTrue(player.containerMenu instanceof SpellTableMenu && player.containerMenu.stillValid(player), "table should open with a scroll");
        helper.assertFalse(player.hasAttached(PlayerCasts.CIRCLE), "the scroll should not be cast");
        helper.assertValueEqual(scroll.getCount(), 1, "scrolls left");
        SpellTableMenu.save(player, 0, BOLT, Map.of());
        helper.assertFalse(scroll.has(MagicContent.RUNES), "runes were written on the scroll");

        for (int precision : new int[]{0, 4, 5, 9, 10}) {
            Growth.setPrecision(player, precision);
            helper.assertValueEqual(Growth.canRead(player, CraftMethod.NODE), precision >= 5, "nodes at precision " + precision);
            helper.assertValueEqual(Growth.canRead(player, CraftMethod.TEXT), precision >= 10, "code at precision " + precision);
        }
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

    /** 구조물 상자에서 나온 책을 읽으면 다음 방식을 깨닫고 책이 사라진다. */
    @GameTest
    public void ancientBooksAppearInRuinsAndAreReadOnce(GameTestHelper helper) {
        LootTable library = helper.getLevel().getServer().reloadableRegistries().getLootTable(BuiltInLootTables.STRONGHOLD_LIBRARY);
        LootParams params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, helper.absoluteVec(Vec3.ZERO)).create(LootContextParamSets.CHEST);
        int found = 0;
        for (int i = 0; i < 200; i++) for (ItemStack stack : library.getRandomItems(params)) if (stack.is(MagicContent.ANCIENT_BOOK)) found++;
        helper.assertTrue(found > 10 && found < 90, "ancient books in 200 chests: " + found);

        ServerPlayer player = join(helper, new GameProfile(UUID.randomUUID(), "archaeologist"));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagicContent.ANCIENT_BOOK));
        player.gameMode.useItem(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
        helper.assertFalse(player.getMainHandItem().isEmpty(), "a book that is too hard should stay");
        TestCasts.train(player, 10_000);
        player.gameMode.useItem(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getMainHandItem().isEmpty(), "a book should vanish after reading");
        helper.assertTrue(Growth.knows(player, CraftMethod.NODE), "reading should teach nodes");

        // 노드로 짠 마법은 같은 슬롯의 룬을 대신하고, 룬을 적으면 다시 바뀐다.
        player.snapTo(helper.absoluteVec(new Vec3(1.5, 1, 1.5)), 0, 0);
        helper.setBlock(TABLE, MagicContent.SPELL_TABLE);
        ItemStack book = new ItemStack(MagicContent.SPELL_BOOK);
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        helper.useBlock(TABLE, player);
        List<Node> nodes = Node.fromRunes(BOLT);
        SpellTableMenu.save(player, 0, BOLT, Map.of());
        SpellTableMenu.save(player, 0, nodes);
        helper.assertValueEqual(SpellBookItem.nodes(book, 0), nodes, "nodes after saving");
        helper.assertFalse(book.has(MagicContent.RUNES), "runes should give way to nodes");
        SpellTableMenu.save(player, 1, nodes);
        SpellTableMenu.save(player, 0, Node.fromRunes(List.of(Rune.SELF, Rune.REFLECT)));
        helper.assertValueEqual(book.get(MagicContent.NODES), List.of(nodes), "nodes after writing to a locked slot and with an unknown rune");
        RegistryOps<Tag> ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        ItemStack loaded = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, book).getOrThrow()).getOrThrow();
        helper.assertValueEqual(SpellBookItem.nodes(loaded, 0), nodes, "nodes after loading");
        SpellTableMenu.save(player, 0, BOLT, Map.of());
        helper.assertFalse(book.has(MagicContent.NODES), "nodes should give way to runes");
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

    /** 두 칸이 함께 놓이고 함께 부서지며, 어느 칸을 부수어도 하나만 떨어진다. */
    @GameTest
    public void tableIsTwoBlocksWide(GameTestHelper helper) {
        ServerPlayer player = join(helper, new GameProfile(UUID.randomUUID(), "carpenter"));
        player.snapTo(helper.absoluteVec(new Vec3(3.5, 1, 1.5)), 0, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagicContent.SPELL_TABLE, 3));
        BlockPos left = new BlockPos(3, 1, 3), right = left.west();
        helper.setBlock(left.below(), Blocks.STONE);

        helper.setBlock(right, Blocks.STONE);
        placeOn(helper, player, left.below());
        helper.assertBlockPresent(Blocks.AIR, left);
        helper.setBlock(right, Blocks.AIR);

        for (BlockPos mined : List.of(left, right)) {
            placeOn(helper, player, left.below());
            helper.assertBlockProperty(left, SpellTableBlock.RIGHT, false);
            helper.assertBlockProperty(right, SpellTableBlock.RIGHT, true);
            ItemStack tables = player.getMainHandItem();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
            player.gameMode.destroyBlock(helper.absolutePos(mined));
            helper.assertBlockPresent(Blocks.AIR, left);
            helper.assertBlockPresent(Blocks.AIR, right);
            player.setItemInHand(InteractionHand.MAIN_HAND, tables);
        }
        helper.assertItemEntityCountIs(MagicContent.SPELL_TABLE.asItem(), left, 4, 2);

        placeOn(helper, player, left.below());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.gameMode.destroyBlock(helper.absolutePos(right));
        helper.assertBlockPresent(Blocks.AIR, left);
        helper.assertItemEntityCountIs(MagicContent.SPELL_TABLE.asItem(), left, 4, 2);
        players(helper).remove(player);
        helper.succeed();
    }

    private static void placeOn(GameTestHelper helper, ServerPlayer player, BlockPos floor) {
        BlockPos at = helper.absolutePos(floor);
        ItemStack stack = player.getMainHandItem();
        player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false));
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
