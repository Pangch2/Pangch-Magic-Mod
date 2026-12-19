package pangch.pangchMagicMod.client;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import pangch.pangchMagicMod.meditation.PlayerMeditation;

/** 실제 키로 명상을 시작하고 걸어서 끝낸다. 앉은 모습은 스크린샷으로 남긴다. */
public class MeditationClientTest implements FabricClientGameTest {

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getServer().runCommand("execute as @a at @s run tp @s ~ ~ ~ 30 10");
            context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
            context.waitTicks(20);
            context.getInput().holdKey(options -> options.keyShift);
            context.waitTicks(5);
            context.getInput().pressKey(PangchMagicModClient.MEDITATE);
            context.waitTicks(5);
            context.getInput().releaseKey(options -> options.keyShift);
            context.waitTicks(20);
            context.takeScreenshot("meditation");
            check(context, true);
            context.getInput().holdKeyFor(options -> options.keyUp, 5);
            context.waitTicks(5);
            check(context, false);
            context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
        }
    }

    private static void check(ClientGameTestContext context, boolean expected) {
        if (context.computeOnClient(client -> client.player.hasAttached(PlayerMeditation.SEAT)) != expected) throw new AssertionError("meditating should be " + expected);
    }
}
