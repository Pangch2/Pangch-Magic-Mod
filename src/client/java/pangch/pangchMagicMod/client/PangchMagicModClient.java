package pangch.pangchMagicMod.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.WritableRegistry;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.craft.CastPayload;
import pangch.pangchMagicMod.craft.MagicContent;

public class PangchMagicModClient implements ClientModInitializer {

    private static final KeyMapping.Category KEYS = KeyMapping.Category.register(PangchMagicMod.id("main"));
    static final KeyMapping CAST = new KeyMapping("key.pangch-magic-mod.cast", InputConstants.KEY_R, KEYS);
    static final KeyMapping CANCEL = new KeyMapping("key.pangch-magic-mod.cancel", InputConstants.KEY_X, KEYS);

    @Override
    public void onInitializeClient() {
        SpellEffects.init();
        AgingDeath.init();
        KeyMappingHelper.registerKeyMapping(CAST, KeyMappingContext.IN_GAME);
        KeyMappingHelper.registerKeyMapping(CANCEL, KeyMappingContext.IN_GAME);
        ClientTickEvents.END_LEVEL_TICK.register(level -> {
            while (CAST.consumeClick()) ClientPlayNetworking.send(new CastPayload(true));
            while (CANCEL.consumeClick()) ClientPlayNetworking.send(new CastPayload(false));
        });
        MenuScreens.register((WritableRegistry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN,
                MagicContent.SPELL_TABLE_MENU, RuneScreen::new);
    }
}
