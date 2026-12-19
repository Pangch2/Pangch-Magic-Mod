package pangch.pangchMagicMod.craft;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import pangch.pangchMagicMod.MagicConfig;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.spell.PlayerCasts;
import pangch.pangchMagicMod.spell.Rune;

import java.util.List;
import java.util.Map;

/** 마법 제작에 쓰는 아이템, 블록, 화면의 등록 */
public final class MagicContent {

    /** 슬롯마다 적힌 룬. 빈 슬롯은 빈 목록이다. 한 권에 마법 하나만 적던 때의 마법서도 읽는다. */
    private static final Codec<List<List<Rune>>> SPELLS_CODEC = Codec.either(Rune.LIST_CODEC.listOf(0, Growth.MAX_SLOTS), Rune.LIST_CODEC)
            .xmap(saved -> saved.map(spells -> spells, List::of), Either::left);
    public static final DataComponentType<List<List<Rune>>> RUNES = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, PangchMagicMod.id("runes"),
            DataComponentType.<List<List<Rune>>>builder().persistent(SPELLS_CODEC)
                    .networkSynchronized(Rune.LIST_STREAM_CODEC.apply(ByteBufCodecs.list(Growth.MAX_SLOTS))).build());

    /** 슬롯마다 제작자가 직접 쓴 구절. {@link #RUNES}와 슬롯 순서가 같고, 구절이 없는 슬롯은 빈 맵이거나 빠져 있다. */
    public static final DataComponentType<List<Map<Rune, String>>> PHRASES = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, PangchMagicMod.id("phrases"),
            DataComponentType.<List<Map<Rune, String>>>builder().persistent(Rune.PHRASES_CODEC.listOf(0, Growth.MAX_SLOTS))
                    .networkSynchronized(Rune.PHRASES_STREAM_CODEC.apply(ByteBufCodecs.list(Growth.MAX_SLOTS))).build());

    private static final ResourceKey<Item> SPELL_BOOK_KEY = ResourceKey.create(Registries.ITEM, PangchMagicMod.id("spell_book"));
    private static final ResourceKey<Block> SPELL_TABLE_KEY = ResourceKey.create(Registries.BLOCK, PangchMagicMod.id("spell_table"));
    private static final ResourceKey<Item> SPELL_TABLE_ITEM_KEY = ResourceKey.create(Registries.ITEM, PangchMagicMod.id("spell_table"));

    public static final Item SPELL_BOOK = Registry.register(BuiltInRegistries.ITEM, SPELL_BOOK_KEY,
            new SpellBookItem(new Item.Properties().setId(SPELL_BOOK_KEY).stacksTo(1)));
    public static final Block SPELL_TABLE = Registry.register(BuiltInRegistries.BLOCK, SPELL_TABLE_KEY,
            new SpellTableBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.ENCHANTING_TABLE).setId(SPELL_TABLE_KEY)));
    public static final MenuType<SpellTableMenu> SPELL_TABLE_MENU = Registry.register(BuiltInRegistries.MENU, PangchMagicMod.id("spell_table"),
            new MenuType<>(SpellTableMenu::new, FeatureFlags.VANILLA_SET));

    public static void init(MagicConfig config) {
        Registry.register(BuiltInRegistries.ITEM, SPELL_TABLE_ITEM_KEY,
                new BlockItem(SPELL_TABLE, new Item.Properties().setId(SPELL_TABLE_ITEM_KEY).useBlockDescriptionPrefix()));
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, PangchMagicMod.id("main"), FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.pangch-magic-mod"))
                .icon(() -> new ItemStack(SPELL_BOOK))
                .displayItems((parameters, output) -> {
                    output.accept(SPELL_BOOK);
                    output.accept(SPELL_TABLE);
                })
                .build());

        PayloadTypeRegistry.serverboundPlay().register(SaveRunesPayload.TYPE, SaveRunesPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SaveRunesPayload.TYPE, (payload, context) -> SpellTableMenu.save(context.player(), payload.slot(), payload.runes(), payload.phrases()));
        PayloadTypeRegistry.serverboundPlay().register(CastPayload.TYPE, CastPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(CastPayload.TYPE, (payload, context) -> {
            if (payload.slot() < 0) {
                PlayerCasts.cancel(context.player());
            } else {
                SpellBookItem.cast(context.player(), payload.slot(), config);
            }
        });
    }
}
