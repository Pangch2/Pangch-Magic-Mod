package pangch.pangchMagicMod.client;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.world.entity.monster.zombie.Husk;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.spell.PlayerCasts;
import pangch.pangchMagicMod.vitals.PlayerVitals;

/** 실제 키로 마법을 시전하고 취소하고, 마나가 바닥나 죽는다. 영창과 이펙트는 스크린샷으로 남긴다. */
public class CastClientTest implements FabricClientGameTest {

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            // 최대 마나가 무작위라 서바이벌에서는 시전하다 죽을 수 있다.
            world.getServer().runCommand("gamemode creative @a");
            world.getServer().runCommand("give @a pangch-magic-mod:spell_book[pangch-magic-mod:runes=[[self,damage],[shoot,damage,push]]]");
            world.getServer().runOnServer(server -> world.getConnection().getServerPlayer().setAttached(Growth.SLOTS, 3));
            world.getServer().runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 25");
            world.getServer().runCommand("execute at @p run summon husk ~ ~ ~10 {NoAI:1b,PersistenceRequired:1b}");
            context.waitTicks(20);

            context.getInput().pressKey(PangchMagicModClient.SELECT);
            context.waitForScreen(SlotScreen.class);
            context.waitTicks(2);
            context.takeScreenshot("slot-screen");
            RuneScreenClientTest.click(context, 1);
            check("choosing a spell should close the screen", context.computeOnClient(client -> client.gui.screen() == null));
            context.takeScreenshot("closed-book");
            context.getInput().pressKey(PangchMagicModClient.CAST);
            context.waitTicks(10);
            context.takeScreenshot("chant-first-person-start");
            context.waitTicks(20);
            context.takeScreenshot("chant-first-person");
            context.getInput().pressKey(PangchMagicModClient.CANCEL);
            context.waitTicks(70);
            assertHuskHealth(world, 20);
            check("effects without a spell", SpellEffects.PARTICLES.count == 0);

            world.getServer().runCommand("execute as @a at @s run tp @s ~ ~ ~ 12 5");
            // 마법진이 유리를 지우지 않는지 스크린샷으로 본다.
            world.getServer().runCommand("execute at @p run fill ~-3 ~-1 ~-3 ~3 ~-1 ~3 minecraft:glass");
            context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
            context.getInput().pressKey(PangchMagicModClient.CAST);
            context.waitTicks(50);
            context.takeScreenshot("chant-third-person");
            context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
            context.waitTicks(2);
            context.takeScreenshot("chant-front");
            context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
            context.waitFor(client -> MagicCircle.finished(client.player.getAttached(PlayerCasts.CIRCLE)));
            context.waitTicks(5);
            context.takeScreenshot("bolt");
            context.waitTicks(6);
            context.takeScreenshot("hit");
            context.waitFor(client -> SpellEffects.PARTICLES.count == 0);
            assertHuskHealth(world, 16);

            world.getServer().runCommand("gamemode survival @a");
            context.waitTicks(5);
            world.getServer().runOnServer(server -> PlayerVitals.VITALS.mana[PlayerVitals.id(world.getConnection().getServerPlayer())] = 0);
            context.waitForScreen(DeathScreen.class);
            for (int i = 0; i < 4; i++) {
                context.waitTicks(5);
                context.takeScreenshot("aging-death-" + i);
            }
            context.waitFor(client -> SpellEffects.PARTICLES.count == 0);
            context.clickScreenButton("deathScreen.respawn");
            context.waitFor(client -> client.player != null && client.player.isAlive());
            context.waitTicks(5);
            check("aging must not carry over to the next life", context.computeOnClient(client -> !client.player.hasAttached(PlayerVitals.AGED)));
            check("slots must carry over to the next life", context.computeOnClient(client -> Growth.slots(client.player) == 3));
        }
    }

    private static void check(String what, boolean passed) {
        if (!passed) throw new AssertionError(what);
    }

    private static void assertHuskHealth(TestSingleplayerContext world, float expected) {
        float health = world.getServer().computeOnServer(server -> {
            for (var entity : server.overworld().getAllEntities()) if (entity instanceof Husk husk) return husk.getHealth();
            return Float.NaN;
        });
        if (health != expected) throw new AssertionError("husk health " + health + ", expected " + expected);
    }
}
