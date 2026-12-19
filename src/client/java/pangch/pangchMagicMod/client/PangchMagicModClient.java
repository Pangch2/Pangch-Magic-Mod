package pangch.pangchMagicMod.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.WritableRegistry;
import net.minecraft.network.chat.Component;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.craft.CastPayload;
import pangch.pangchMagicMod.craft.MagicContent;
import pangch.pangchMagicMod.craft.SpellBookItem;
import pangch.pangchMagicMod.meditation.MeditatePayload;

public class PangchMagicModClient implements ClientModInitializer {

    private static final KeyMapping.Category KEYS = KeyMapping.Category.register(PangchMagicMod.id("main"));
    static final KeyMapping CAST = new KeyMapping("key.pangch-magic-mod.cast", InputConstants.KEY_R, KEYS);
    static final KeyMapping CANCEL = new KeyMapping("key.pangch-magic-mod.cancel", InputConstants.KEY_X, KEYS);
    static final KeyMapping SELECT = new KeyMapping("key.pangch-magic-mod.select", InputConstants.KEY_V, KEYS);
    static final KeyMapping MEDITATE = new KeyMapping("key.pangch-magic-mod.meditate", InputConstants.KEY_Z, KEYS);

    @Override
    public void onInitializeClient() {
        SpellEffects.init();
        AgingDeath.init();
        KeyMappingHelper.registerKeyMapping(CAST, KeyMappingContext.IN_GAME);
        KeyMappingHelper.registerKeyMapping(CANCEL, KeyMappingContext.IN_GAME);
        KeyMappingHelper.registerKeyMapping(SELECT, KeyMappingContext.IN_GAME);
        KeyMappingHelper.registerKeyMapping(MEDITATE, KeyMappingContext.IN_GAME);
        ClientTickEvents.END_LEVEL_TICK.register(level -> {
            while (CAST.consumeClick()) ClientPlayNetworking.send(new CastPayload(SlotScreen.selected));
            while (CANCEL.consumeClick()) ClientPlayNetworking.send(CastPayload.CANCEL);
            while (MEDITATE.consumeClick()) ClientPlayNetworking.send(new MeditatePayload());
            while (SELECT.consumeClick()) {
                Minecraft client = Minecraft.getInstance();
                if (SpellBookItem.held(client.player).isEmpty()) {
                    client.player.sendOverlayMessage(Component.translatable("message.pangch-magic-mod.need_spell_book"));
                } else {
                    client.gui.setScreen(new SlotScreen());
                }
            }
        });
        MenuScreens.register((WritableRegistry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN,
                MagicContent.SPELL_TABLE_MENU, RuneScreen::new);
    }
}
