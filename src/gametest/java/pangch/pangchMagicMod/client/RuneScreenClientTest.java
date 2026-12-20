package pangch.pangchMagicMod.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Util;
import pangch.pangchMagicMod.craft.MagicContent;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.spell.Rune;

import java.util.List;
import java.util.Map;

/** 실제 클라이언트로 제작대를 열어 룬을 놓고 저장한다. 화면은 스크린샷으로 남긴다. */
public class RuneScreenClientTest implements FabricClientGameTest {

    @Override
    public void runTest(ClientGameTestContext context) {
        context.runOnClient(client -> client.getLanguageManager().setSelected("ko_kr"));
        context.runOnClient(client -> client.reloadResourcePacks());
        TestWorldSave save;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            BlockPos table = context.computeOnClient(client -> client.player.blockPosition().offset(0, 0, 2));
            world.getServer().runCommand("setblock %d %d %d pangch-magic-mod:spell_table".formatted(table.getX(), table.getY(), table.getZ()));
            world.getServer().runCommand("setblock %d %d %d pangch-magic-mod:spell_table[right=true]".formatted(table.getX() - 1, table.getY(), table.getZ()));
            world.getServer().runCommand("give @a pangch-magic-mod:spell_book");
            world.getServer().runCommand("give @a pangch-magic-mod:spell_table");
            world.getConnection().waitForClientboundPackets();
            context.getInput().lookAt(table);
            context.waitTicks(40);
            context.takeScreenshot("spell-table-block");
            context.getInput().pressKey(InputConstants.KEY_2);
            context.waitTicks(10);
            context.takeScreenshot("spell-table-item");
            context.getInput().pressKey(InputConstants.KEY_1);
            context.waitTicks(10);

            world.getServer().runOnServer(server -> world.getConnection().getServerPlayer().setAttached(Growth.SLOTS, 2));
            world.getServer().runOnServer(server -> Growth.learn(world.getConnection().getServerPlayer(), List.of(Rune.LIMIT)));
            world.getConnection().waitForClientboundPackets();
            settle(context);
            context.takeScreenshot("awakening-ink");
            settle(context);
            context.takeScreenshot("awakening");
            open(context);
            context.takeScreenshot("book-opening");
            for (Rune rune : List.of(Rune.SELF, Rune.PULL, Rune.SHOOT, Rune.DAMAGE, Rune.PUSH, Rune.WAIT)) click(context, rune.ordinal());
            click(context, Rune.values().length + 1);
            click(context, Rune.values().length + 20);
            settle(context);
            context.takeScreenshot("rune-screen");
            // 단추 두 개 뒤에 책갈피가 있다.
            click(context, Rune.values().length + Rune.MAX_RUNES + 3);
            click(context, Rune.GAZE.ordinal());
            click(context, Rune.PULL.ordinal());
            click(context, Rune.REPEAT.ordinal());
            click(context, Rune.LIMIT.ordinal());
            context.clickScreenButton("gui.pangch-magic-mod.save");
            context.waitTicks(3);
            context.takeScreenshot("rune-screen-saved");
            context.waitForScreen(null);
            world.getConnection().waitForServerboundPackets();
            List<List<Rune>> saved = world.getServer().computeOnServer(server -> world.getConnection().getServerPlayer().getMainHandItem().get(MagicContent.RUNES));
            if (!saved.equals(List.of(List.of(Rune.SELF, Rune.SHOOT, Rune.DAMAGE, Rune.PUSH, Rune.WAIT), List.of(Rune.GAZE, Rune.PULL, Rune.LIMIT)))) {
                throw new AssertionError("saved " + saved);
            }

            world.getConnection().waitForClientboundPackets();
            open(context);
            settle(context);
            context.takeScreenshot("rune-screen-reopened");
            context.clickScreenButton("gui.pangch-magic-mod.write_chant");
            settle(context);
            context.takeScreenshot("chant-screen-unfamiliar");
            context.clickScreenButton("gui.done");
            context.waitForScreen(RuneScreen.class);
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(null);

            // 크리에이티브에서는 익숙하지 않은 룬의 구절도 쓸 수 있다.
            world.getServer().runCommand("gamemode creative @a");
            context.waitTicks(5);
            open(context);
            context.clickScreenButton("gui.pangch-magic-mod.write_chant");
            context.waitTick();
            click(context, 1);
            context.getInput().typeChars("별빛이여, 길을 열어라");
            settle(context);
            context.takeScreenshot("chant-screen");
            context.clickScreenButton("gui.done");
            context.waitForScreen(RuneScreen.class);
            context.clickScreenButton("gui.pangch-magic-mod.save");
            context.waitForScreen(null);
            world.getConnection().waitForServerboundPackets();
            List<Map<Rune, String>> phrases = world.getServer().computeOnServer(server -> world.getConnection().getServerPlayer().getMainHandItem().get(MagicContent.PHRASES));
            if (!List.of(Map.of(Rune.SHOOT, "별빛이여, 길을 열어라")).equals(phrases)) throw new AssertionError("phrases " + phrases);
            context.waitTicks(5);
            context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
            context.getInput().pressKey(PangchMagicModClient.CAST);
            context.waitTicks(30);
            context.takeScreenshot("written-chant");
            context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
            world.getServer().runCommand("gamemode survival @a");
            context.waitTicks(2);
            save = world.getWorldSave();
        }
        try (TestSingleplayerContext world = save.open()) {
            world.getConnection().waitForClientboundPackets();
            if (!context.computeOnClient(client -> Growth.knows(client.player, Rune.LIMIT))) throw new AssertionError("learned rune must be known after rejoining");
        }
    }

    /** 화면에 놓인 순서로 센 칸을 실제 마우스로 누른다. */
    static void click(ClientGameTestContext context, int index) {
        double[] cursor = context.computeOnClient(client -> {
            AbstractWidget cell = (AbstractWidget) client.gui.screen().children().get(index);
            double scale = client.getWindow().getGuiScale();
            return new double[]{(cell.getX() + cell.getWidth() / 2.0) * scale, (cell.getY() + cell.getHeight() / 2.0) * scale};
        });
        context.getInput().setCursorPos(cursor[0], cursor[1]);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
    }

    /** 화면의 움직임은 틱이 아니라 실제 시간을 따르므로 끝날 때까지 기다린다. */
    static void settle(ClientGameTestContext context) {
        long start = Util.getMillis();
        context.waitFor(client -> Util.getMillis() - start > 400);
    }

    static void open(ClientGameTestContext context) {
        context.getInput().pressKey(options -> options.keyUse);
        context.waitForScreen(RuneScreen.class);
    }
}
