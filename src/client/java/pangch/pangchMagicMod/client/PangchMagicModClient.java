package pangch.pangchMagicMod.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.texture.TextureProviderMipped2d;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import net.minecraft.network.chat.Component;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.craft.CastPayload;
import pangch.pangchMagicMod.craft.MagicContent;
import pangch.pangchMagicMod.craft.SpellBookItem;
import pangch.pangchMagicMod.craft.SpellTableMenu;
import pangch.pangchMagicMod.meditation.MeditatePayload;
import pangch.pangchMagicMod.spell.CraftMethod;
import pangch.pangchMagicMod.spell.Growth;

public class PangchMagicModClient implements ClientModInitializer {

    private static final KeyMapping.Category KEYS = KeyMapping.Category.register(PangchMagicMod.id("main"));
    static final KeyMapping CAST = new KeyMapping("key.pangch-magic-mod.cast", InputConstants.KEY_R, KEYS);
    static final KeyMapping CANCEL = new KeyMapping("key.pangch-magic-mod.cancel", InputConstants.KEY_X, KEYS);
    static final KeyMapping SELECT = new KeyMapping("key.pangch-magic-mod.select", InputConstants.KEY_V, KEYS);
    static final KeyMapping MEDITATE = new KeyMapping("key.pangch-magic-mod.meditate", InputConstants.KEY_Z, KEYS);

    @Override
    public void onInitializeClient() {
        SpellEffects.init();
        BodyLooks.init();
        HeldWeapon.init();
        AgingDeath.init();
        Chant.init();
        Awakening.init();
        // 고해상도 그림은 작게 그려도 선이 끊기지 않게 줄인 그림을 함께 만든다.
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            client.getTextureManager().registerProvider(Cell.CIRCLE, new TextureProviderMipped2d(3));
            client.getTextureManager().registerProvider(Piece.TEXTURE, new TextureProviderMipped2d(2));
        });
        KeyMappingHelper.registerKeyMapping(CAST, KeyMappingContext.IN_GAME);
        KeyMappingHelper.registerKeyMapping(CANCEL, KeyMappingContext.IN_GAME);
        KeyMappingHelper.registerKeyMapping(SELECT, KeyMappingContext.IN_GAME);
        KeyMappingHelper.registerKeyMapping(MEDITATE, KeyMappingContext.IN_GAME);
        ClientTickEvents.END_LEVEL_TICK.register(level -> {
            // 슬롯이 더 많은 세계에서 고른 번호가 남아 있을 수 있다.
            while (CAST.consumeClick()) ClientPlayNetworking.send(new CastPayload(Math.min(SlotScreen.selected, Growth.slots(Minecraft.getInstance().player) - 1)));
            while (CANCEL.consumeClick()) ClientPlayNetworking.send(CastPayload.CANCEL);
            while (MEDITATE.consumeClick()) ClientPlayNetworking.send(new MeditatePayload());
            while (SELECT.consumeClick()) {
                Minecraft client = Minecraft.getInstance();
                if (SpellBookItem.held(client.player).isEmpty() && !Growth.knows(client.player, CraftMethod.TEXT)) {
                    client.player.sendOverlayMessage(Component.translatable("message.pangch-magic-mod.need_spell_book"));
                } else {
                    client.gui.setScreen(new SlotScreen());
                }
            }
        });
        MenuScreens.<SpellTableMenu, AbstractContainerScreen<SpellTableMenu>>register((WritableRegistry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN,
                MagicContent.SPELL_TABLE_MENU, (menu, inventory, title) -> SpellTableMenu.laid(inventory.player).is(MagicContent.SCROLL)
                        ? new ScrollScreen(menu, inventory, title) : new RuneScreen(menu, inventory, title));
        BlockEntityRenderers.register((WritableRegistry<BlockEntityRendererProvider<?, ?>>) BuiltInClientRegistries.BLOCK_ENTITY_RENDERER,
                MagicContent.SPELL_TABLE_ENTITY, SpellTableRenderer::new);
        Registry.register(BuiltInClientRegistries.RANGE_SELECT_ITEM_MODEL_PROPERTY_TYPE, PangchMagicMod.id("book_openness"), BookOpenness.CODEC);
        Registry.register(BuiltInClientRegistries.ITEM_TINT_SOURCE_TYPE, PangchMagicMod.id("element"), ElementTint.CODEC);
    }
}
