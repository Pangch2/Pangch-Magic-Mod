package pangch.pangchMagicMod;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import pangch.pangchMagicMod.craft.MagicContent;
import pangch.pangchMagicMod.meditation.PlayerMeditation;
import pangch.pangchMagicMod.spell.PlayerCasts;
import pangch.pangchMagicMod.vitals.PlayerVitals;

public class PangchMagicMod implements ModInitializer {

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("pangch-magic-mod", path);
    }

    @Override
    public void onInitialize() {
        MagicConfig config = MagicConfig.load(FabricLoader.getInstance().getConfigDir().resolve("pangch-magic-mod.json"));
        MagicContent.init(config);
        PlayerVitals.init();
        PlayerCasts.init(config);
        PlayerMeditation.init();
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            // 마법이 먼저 마나를 쓰고, 고갈됐으면 같은 틱에 죽는다.
            PlayerCasts.tick(config);
            PlayerMeditation.tick(server);
            PlayerVitals.tick(server);
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> PangchCommand.register(dispatcher));
    }
}
