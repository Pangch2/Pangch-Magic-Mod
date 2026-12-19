package pangch.pangchMagicMod.meditation;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import pangch.pangchMagicMod.MagicConfig;
import pangch.pangchMagicMod.spell.PlayerCasts;
import pangch.pangchMagicMod.spell.Rune;
import pangch.pangchMagicMod.vitals.PlayerVitals;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static pangch.pangchMagicMod.TestPlayers.join;
import static pangch.pangchMagicMod.TestPlayers.players;

public class MeditationGameTest {

    @GameTest
    public void startsOnlyCrouchingAndEndsWhenDisturbed(GameTestHelper helper) {
        ServerPlayer player = join(helper, new GameProfile(UUID.randomUUID(), "monk"));
        player.snapTo(helper.absoluteVec(new Vec3(1.5, 1, 1.5)), 0, 0);
        player.setOnGround(true);
        PlayerMeditation.toggle(player);
        helper.assertFalse(player.hasAttached(PlayerMeditation.SEAT), "meditation should not start while standing");

        start(helper, player);
        PlayerMeditation.tick(helper.getLevel().getServer());
        helper.assertTrue(PlayerVitals.VITALS.meditating[PlayerVitals.id(player)], "vitals should know about the meditation");
        player.setYRot(90);
        assertEnds(helper, player, false, "looking around");
        player.setPos(player.position().add(0.5, 0, 0));
        assertEnds(helper, player, true, "moving");
        helper.assertFalse(PlayerVitals.VITALS.meditating[PlayerVitals.id(player)], "vitals should know about the end");

        start(helper, player);
        player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 1);
        helper.assertFalse(player.hasAttached(PlayerMeditation.SEAT), "a hit should end the meditation");
        start(helper, player);
        PlayerMeditation.toggle(player);
        helper.assertFalse(player.hasAttached(PlayerMeditation.SEAT), "the key should end the meditation");

        start(helper, player);
        ItemStack book = new ItemStack(Items.BOOK);
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        PlayerCasts.chant(player, book, List.of(Rune.WAIT), Map.of(), new MagicConfig());
        assertEnds(helper, player, true, "casting");
        PlayerMeditation.toggle(player);
        helper.assertFalse(player.hasAttached(PlayerMeditation.SEAT), "meditation should not start during a chant");
        PlayerCasts.cancel(player);
        players(helper).remove(player);
        helper.succeed();
    }

    private static void start(GameTestHelper helper, ServerPlayer player) {
        player.setShiftKeyDown(true);
        PlayerMeditation.toggle(player);
        player.setShiftKeyDown(false);
        helper.assertTrue(player.hasAttached(PlayerMeditation.SEAT), "meditation should start while crouching");
    }

    private static void assertEnds(GameTestHelper helper, ServerPlayer player, boolean ends, String cause) {
        PlayerMeditation.tick(helper.getLevel().getServer());
        helper.assertValueEqual(!player.hasAttached(PlayerMeditation.SEAT), ends, "meditation ended by " + cause);
    }
}
