package pangch.pangchMagicMod.craft;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import pangch.pangchMagicMod.MagicConfig;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.spell.Magic;
import pangch.pangchMagicMod.spell.Memo;
import pangch.pangchMagicMod.spell.Node;
import pangch.pangchMagicMod.spell.PlayerCasts;
import pangch.pangchMagicMod.spell.Rune;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** 마법 제작에 쓰는 아이템, 블록, 화면의 등록 */
public final class MagicContent {

    /** 슬롯마다 적힌 룬. 빈 슬롯은 빈 목록이다. 한 권에 마법 하나만 적던 때의 마법서도 읽는다. */
    private static final Codec<List<List<Rune>>> SPELLS_CODEC = Codec.either(Rune.LIST_CODEC.listOf(0, Growth.MAX_SLOTS), Rune.LIST_CODEC)
            .xmap(saved -> saved.map(spells -> spells, List::of), Either::left);
    public static final DataComponentType<List<List<Rune>>> RUNES = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, PangchMagicMod.id("runes"),
            DataComponentType.<List<List<Rune>>>builder().persistent(SPELLS_CODEC)
                    .networkSynchronized(Rune.LIST_STREAM_CODEC.apply(ByteBufCodecs.list(Growth.MAX_SLOTS))).build());

    /** 슬롯마다 노드로 짠 마법. {@link #RUNES}와 슬롯 순서가 같고, 한 슬롯에는 둘 가운데 하나만 있다. */
    public static final DataComponentType<List<List<Node>>> NODES = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, PangchMagicMod.id("nodes"),
            DataComponentType.<List<List<Node>>>builder().persistent(Node.LIST_CODEC.listOf(0, Growth.MAX_SLOTS))
                    .networkSynchronized(Node.LIST_STREAM_CODEC.apply(ByteBufCodecs.list(Growth.MAX_SLOTS))).build());

    /** 슬롯마다 제작자가 직접 쓴 구절. {@link #RUNES}와 슬롯 순서가 같고, 구절이 없는 슬롯은 빈 맵이거나 빠져 있다. */
    public static final DataComponentType<List<Map<Rune, String>>> PHRASES = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, PangchMagicMod.id("phrases"),
            DataComponentType.<List<Map<Rune, String>>>builder().persistent(Rune.PHRASES_CODEC.listOf(0, Growth.MAX_SLOTS))
                    .networkSynchronized(Rune.PHRASES_STREAM_CODEC.apply(ByteBufCodecs.list(Growth.MAX_SLOTS))).build());

    public static final DataComponentType<Magic> MAGIC = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, PangchMagicMod.id("magic"),
            DataComponentType.<Magic>builder().persistent(Magic.CODEC).networkSynchronized(Magic.STREAM_CODEC).build());
    /** 스크롤을 만든 사람. 있으면 그 사람만 쓸 수 있다. */
    public static final DataComponentType<NameAndId> OWNER = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, PangchMagicMod.id("owner"),
            DataComponentType.<NameAndId>builder().persistent(NameAndId.CODEC).build());
    public static final DataComponentType<GlobalPos> DESTINATION = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, PangchMagicMod.id("destination"),
            DataComponentType.<GlobalPos>builder().persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC).build());

    private static final ResourceKey<Item> SCROLL_KEY = ResourceKey.create(Registries.ITEM, PangchMagicMod.id("scroll"));
    private static final ResourceKey<Item> ANCIENT_BOOK_KEY = ResourceKey.create(Registries.ITEM, PangchMagicMod.id("ancient_spell_book"));
    private static final ResourceKey<Item> SPELL_BOOK_KEY = ResourceKey.create(Registries.ITEM, PangchMagicMod.id("spell_book"));
    private static final ResourceKey<Block> SPELL_TABLE_KEY = ResourceKey.create(Registries.BLOCK, PangchMagicMod.id("spell_table"));
    private static final ResourceKey<Item> SPELL_TABLE_ITEM_KEY = ResourceKey.create(Registries.ITEM, PangchMagicMod.id("spell_table"));

    public static final Item SPELL_BOOK = Registry.register(BuiltInRegistries.ITEM, SPELL_BOOK_KEY,
            new SpellBookItem(new Item.Properties().setId(SPELL_BOOK_KEY).stacksTo(1)));
    public static final Item ANCIENT_BOOK = Registry.register(BuiltInRegistries.ITEM, ANCIENT_BOOK_KEY,
            new AncientBookItem(new Item.Properties().setId(ANCIENT_BOOK_KEY).stacksTo(1).rarity(Rarity.RARE)));
    public static final Item SCROLL = Registry.register(BuiltInRegistries.ITEM, SCROLL_KEY,
            new ScrollItem(new Item.Properties().setId(SCROLL_KEY).stacksTo(16)));
    public static final Block SPELL_TABLE = Registry.register(BuiltInRegistries.BLOCK, SPELL_TABLE_KEY,
            new SpellTableBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.ENCHANTING_TABLE).setId(SPELL_TABLE_KEY)));
    public static final BlockEntityType<SpellTableBlockEntity> SPELL_TABLE_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, PangchMagicMod.id("spell_table"),
            new BlockEntityType<>(SpellTableBlockEntity::new, Set.of(SPELL_TABLE)));
    public static final MenuType<SpellTableMenu> SPELL_TABLE_MENU = Registry.register(BuiltInRegistries.MENU, PangchMagicMod.id("spell_table"),
            new MenuType<>(SpellTableMenu::new, FeatureFlags.VANILLA_SET));

    /** 고대 마법서가 나오는 상자. 확률과 함께 임시 값이다. */
    private static final Set<ResourceKey<LootTable>> RUINS = Set.of(BuiltInLootTables.STRONGHOLD_LIBRARY, BuiltInLootTables.ANCIENT_CITY,
            BuiltInLootTables.WOODLAND_MANSION, BuiltInLootTables.END_CITY_TREASURE, BuiltInLootTables.DESERT_PYRAMID);

    public static void init(MagicConfig config) {
        Registry.register(BuiltInRegistries.ITEM, SPELL_TABLE_ITEM_KEY,
                new BlockItem(SPELL_TABLE, new Item.Properties().setId(SPELL_TABLE_ITEM_KEY).useBlockDescriptionPrefix()));
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, PangchMagicMod.id("main"), FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.pangch-magic-mod"))
                .icon(() -> new ItemStack(SPELL_BOOK))
                .displayItems((parameters, output) -> {
                    output.accept(SPELL_BOOK);
                    output.accept(SPELL_TABLE);
                    output.accept(ANCIENT_BOOK);
                    for (Magic magic : Magic.values()) output.accept(ScrollItem.of(magic));
                })
                .build());

        LootTableEvents.MODIFY.register((key, table, source, registries) -> {
            if (source.isBuiltin() && RUINS.contains(key)) {
                table.withPool(LootPool.lootPool().when(LootItemRandomChanceCondition.randomChance(0.2f)).add(LootItem.lootTableItem(ANCIENT_BOOK)));
            }
        });

        PayloadTypeRegistry.serverboundPlay().register(SaveNodesPayload.TYPE, SaveNodesPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SaveNodesPayload.TYPE, (payload, context) -> SpellTableMenu.save(context.player(), payload.slot(), payload.nodes()));
        PayloadTypeRegistry.serverboundPlay().register(SaveCodePayload.TYPE, SaveCodePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SaveCodePayload.TYPE, (payload, context) -> Memo.save(context.player(), payload.slot(), payload.memo()));
        PayloadTypeRegistry.serverboundPlay().register(SaveRunesPayload.TYPE, SaveRunesPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SaveRunesPayload.TYPE, (payload, context) -> SpellTableMenu.save(context.player(), payload.slot(), payload.runes(), payload.phrases()));
        PayloadTypeRegistry.serverboundPlay().register(CastPayload.TYPE, CastPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(CastPayload.TYPE, (payload, context) -> {
            if (payload.equals(CastPayload.STRIKE)) {
                PlayerCasts.strike(context.player());
            } else if (payload.slot() < 0) {
                PlayerCasts.cancel(context.player());
            } else if (!PlayerCasts.throwWeapon(context.player())) {
                SpellBookItem.cast(context.player(), payload.slot(), config);
            }
        });
    }
}
