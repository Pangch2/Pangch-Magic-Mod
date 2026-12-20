package pangch.pangchMagicMod.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import pangch.pangchMagicMod.craft.MagicContent;
import pangch.pangchMagicMod.craft.ScrollItem;
import pangch.pangchMagicMod.craft.SpellBookItem;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.spell.Magic;
import pangch.pangchMagicMod.spell.Memo;
import pangch.pangchMagicMod.spell.Node;
import pangch.pangchMagicMod.spell.Node.Kind;
import pangch.pangchMagicMod.spell.Rune;

import java.util.Arrays;
import java.util.List;

import static pangch.pangchMagicMod.client.RuneScreenClientTest.click;
import static pangch.pangchMagicMod.client.RuneScreenClientTest.open;
import static pangch.pangchMagicMod.client.RuneScreenClientTest.settle;

/** 실제 클라이언트로 노드를 잇고 코드를 써서 시전한다. 화면은 스크린샷으로 남긴다. */
public class MethodScreenClientTest implements FabricClientGameTest {

    /** 노드 화면에서 조각 이름 뒤에 값, 지우기, 완료가 있고 그 뒤에 놓인 조각이 있다. */
    private static final int AMOUNT = Kind.STOP.ordinal();
    private static final int CARDS = AMOUNT + 3;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext testContext) {
        context = testContext;
        context.runOnClient(client -> client.getLanguageManager().setSelected("ko_kr"));
        context.runOnClient(client -> client.reloadResourcePacks());
        try (TestSingleplayerContext opened = context.worldBuilder().create()) {
            world = opened;
            BlockPos table = context.computeOnClient(client -> client.player.blockPosition().offset(0, 0, 2));
            command("gamerule send_command_feedback false");
            command("setblock %d %d %d pangch-magic-mod:spell_table".formatted(table.getX(), table.getY(), table.getZ()));
            command("setblock %d %d %d pangch-magic-mod:spell_table[right=true]".formatted(table.getX() - 1, table.getY(), table.getZ()));
            command("gamemode creative @a");
            command("give @a pangch-magic-mod:spell_book");
            world.getConnection().waitForClientboundPackets();
            context.getInput().lookAt(table);
            context.waitTicks(10);
            weave();
            command("setblock %d %d %d air".formatted(table.getX(), table.getY(), table.getZ()));
            command("summon husk %d %d %d {NoAI:1b,Silent:1b}".formatted(table.getX(), table.getY(), table.getZ() + 4));
            context.getInput().lookAt(table.offset(0, 1, 4));
            world.getConnection().waitForClientboundPackets();
            cast("nodes");
            command("clear @a");
            world.getConnection().waitForClientboundPackets();
            write();
            cast("code");
            readOtherPages(table);
            readScroll();
        }
    }

    /** 세 번 쏘아 맞을 때마다 피해를 주는 마법을 짠 뒤, 선을 끊었다가 다시 잇는다. */
    private void weave() {
        open(context);
        settle(context);
        context.takeScreenshot("rune-screen-creative");
        context.clickScreenButton("gui.pangch-magic-mod.weave_nodes");
        context.waitForScreen(NodeScreen.class);
        for (Kind kind : List.of(Kind.LOOP, Kind.SHOOT, Kind.HIT, Kind.DAMAGE)) click(context, kind.ordinal() - 1);
        click(context, AMOUNT);
        context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
        context.getInput().typeChars("2");
        context.waitTicks(2);
        context.takeScreenshot("node-screen");
        // 시작을 발사에 바로 이으면 반복이 떨어져 나간다.
        drag(1, false, 3);
        context.takeScreenshot("node-screen-unlinked");
        drag(1, false, 2);
        drag(2, true, 3);
        // 자기 앞의 조각으로는 이을 수 없다.
        drag(4, true, 2);
        // 고른 조각은 아직 피해이므로 그 뒤에 이어진다.
        click(context, Kind.STOP.ordinal() - 1);
        context.getInput().setCursorPos(1, 1);
        context.waitTicks(2);
        context.takeScreenshot("node-screen-relinked");
        context.clickScreenButton("gui.done");
        context.waitForScreen(RuneScreen.class);
        settle(context);
        context.takeScreenshot("rune-screen-nodes");
        context.clickScreenButton("gui.pangch-magic-mod.save");
        context.waitForScreen(null);
        world.getConnection().waitForServerboundPackets();
        List<Node> nodes = world.getServer().computeOnServer(server -> SpellBookItem.nodes(player().getMainHandItem(), 0));
        String woven = String.join(" ", nodes.stream().map(node -> node.kind() + ":" + node.amount() + ":" + node.next() + ":" + node.inside()).toList());
        if (!woven.equals("START:0:1:-1 LOOP:3:-1:2 SHOOT:20:3:-1 HIT:0:-1:4 DAMAGE:2:5:-1 STOP:0:-1:-1")) throw new AssertionError("woven " + woven);
        world.getConnection().waitForClientboundPackets();
    }

    /** 순서로 센 조각의 매듭에서 다른 조각까지 선을 끈다. 1이 시작이다. */
    private void drag(int from, boolean inside, int to) {
        double[] start = point(from, inside ? 1 : 0.5, inside ? 0.5 : 1);
        double[] end = point(to, 0.3, 0.5);
        context.getInput().setCursorPos(start[0], start[1]);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
        context.getInput().setCursorPos(end[0], end[1]);
        context.waitTick();
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
    }

    private double[] point(int card, double x, double y) {
        return context.computeOnClient(client -> {
            AbstractWidget widget = (AbstractWidget) client.gui.screen().children().get(CARDS + card - 1);
            double scale = client.getWindow().getGuiScale();
            return new double[]{(widget.getX() + widget.getWidth() * x) * scale, (widget.getY() + widget.getHeight() * y) * scale};
        });
    }

    /** 빈손으로 코드를 써서 기억한다. */
    private void write() {
        context.getInput().pressKey(PangchMagicModClient.SELECT);
        context.waitForScreen(SlotScreen.class);
        context.waitTick();
        click(context, 0);
        context.waitForScreen(CodeScreen.class);
        context.getInput().typeChars("enemy = look(20)");
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.getInput().typeChars("for i in range(2):");
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.getInput().typeChars("damage(enemy, i + x)");
        context.getInput().setCursorPos(700, 120);
        context.waitTicks(2);
        context.takeScreenshot("code-screen-mistake");
        for (int i = 0; i < 2; i++) context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
        context.getInput().typeChars("0.5)");
        context.waitTicks(2);
        context.takeScreenshot("code-screen");
        context.clickScreenButton("gui.pangch-magic-mod.memorize_code");
        context.waitForScreen(null);
        world.getConnection().waitForServerboundPackets();
        Memo memo = world.getServer().computeOnServer(server -> Memo.of(player(), 0));
        if (!memo.equals(new Memo("마법 1", "enemy = look(20)\nfor i in range(2):\n    damage(enemy, i + 0.5)"))) throw new AssertionError("memorized " + memo);
        world.getConnection().waitForClientboundPackets();
        context.getInput().pressKey(PangchMagicModClient.SELECT);
        context.waitForScreen(SlotScreen.class);
        context.waitTicks(2);
        context.takeScreenshot("slot-screen-memorized");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(null);
    }

    /** 두 마법 모두 피해를 2 준다. 노드는 처음 맞힌 뒤 끝내고, 코드는 0.5와 1.5를 나누어 준다. */
    private void cast(String name) {
        world.getServer().runOnServer(server -> zombie().setHealth(20));
        context.getInput().pressKey(PangchMagicModClient.CAST);
        context.waitTicks(20);
        context.takeScreenshot("cast-" + name);
        context.waitTicks(180);
        float lost = 20 - world.getServer().computeOnServer(server -> zombie().getHealth());
        if (lost != 2) throw new AssertionError(name + " dealt " + lost);
    }

    private Zombie zombie() {
        return player().level().getEntitiesOfClass(Zombie.class, player().getBoundingBox().inflate(16)).getFirst();
    }

    /** 룬이 열 종류를 넘으면 영창 쓰기의 장이 나뉜다. 적힌 마법은 코드로 옮겨진다. */
    private void readOtherPages(BlockPos table) {
        command("setblock %d %d %d pangch-magic-mod:spell_table".formatted(table.getX(), table.getY(), table.getZ()));
        world.getServer().runOnServer(server -> {
            ItemStack book = new ItemStack(MagicContent.SPELL_BOOK);
            book.set(MagicContent.RUNES, List.of(Arrays.asList(Rune.values()).subList(0, 14)));
            player().getInventory().setItem(0, book);
            Memo.save(player(), 0, new Memo("", ""));
        });
        world.getConnection().waitForClientboundPackets();
        context.getInput().lookAt(table);
        context.waitTicks(5);
        open(context);
        context.clickScreenButton("gui.pangch-magic-mod.write_chant");
        settle(context);
        context.clickScreenButton("gui.pangch-magic-mod.next_page");
        settle(context);
        context.takeScreenshot("chant-screen-second-page");
        context.clickScreenButton("gui.done");
        context.waitForScreen(RuneScreen.class);
        context.clickScreenButton("gui.pangch-magic-mod.weave_nodes");
        context.waitTicks(3);
        context.takeScreenshot("node-screen-converted");
        context.clickScreenButton("gui.done");
        context.waitForScreen(RuneScreen.class);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(null);
        context.getInput().pressKey(PangchMagicModClient.SELECT);
        context.waitForScreen(SlotScreen.class);
        context.waitTick();
        // 슬롯 하나 뒤에 코드 쓰기 단추가 있다.
        click(context, 1);
        context.waitForScreen(CodeScreen.class);
        context.waitTicks(2);
        context.takeScreenshot("code-screen-converted");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(null);
    }

    /** 스크롤을 들고 제작대를 누르면 펼쳐진다. 경지가 오르면 노드와 코드로도 볼 수 있지만 고칠 수는 없다. */
    private void readScroll() {
        command("gamemode survival @a");
        unroll(Magic.FIREBALL, 5);
        context.takeScreenshot("scroll-screen-runes-only");
        if (context.computeOnClient(client -> button(client, 1).active || button(client, 2).active)) throw new AssertionError("nodes and code should be locked");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(null);

        unroll(Magic.FIREBALL, 11);
        context.takeScreenshot("scroll-screen");
        click(context, 1);
        context.waitForScreen(NodeScreen.class);
        // 값과 지우기, 완료 뒤에 시작 조각과 첫 조각이 있다.
        click(context, 4);
        context.getInput().pressKey(InputConstants.KEY_DELETE);
        context.waitTicks(2);
        context.takeScreenshot("scroll-nodes");
        int cards = context.computeOnClient(client -> client.gui.screen().children().size() - 3);
        if (cards != ScrollItem.nodes(ScrollItem.of(Magic.FIREBALL)).size()) throw new AssertionError("the scroll shows " + cards + " pieces");
        context.clickScreenButton("gui.done");
        context.waitForScreen(ScrollScreen.class);
        click(context, 2);
        context.waitForScreen(ScrollCodeScreen.class);
        context.waitTicks(2);
        context.takeScreenshot("scroll-code");
        context.clickScreenButton("gui.done");
        context.waitForScreen(ScrollScreen.class);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(null);
        if (world.getServer().computeOnServer(server -> player().getMainHandItem().getCount()) != 1) throw new AssertionError("the scroll was used up");

        // 이름이 길고 단계가 많은 마법
        unroll(Magic.ENERGY_MISSILE_HOMING, 11);
        context.takeScreenshot("scroll-screen-long");
        click(context, 1);
        context.waitForScreen(NodeScreen.class);
        context.waitTicks(2);
        context.takeScreenshot("scroll-nodes-long");
        context.clickScreenButton("gui.done");
        context.waitForScreen(ScrollScreen.class);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(null);
    }

    private void unroll(Magic magic, int slots) {
        world.getServer().runOnServer(server -> {
            player().getInventory().setItem(0, ScrollItem.of(magic));
            player().setAttached(Growth.SLOTS, slots);
        });
        world.getConnection().waitForClientboundPackets();
        context.waitTicks(5);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitForScreen(ScrollScreen.class);
        settle(context);
    }

    private static AbstractWidget button(Minecraft client, int index) {
        return (AbstractWidget) client.gui.screen().children().get(index);
    }

    private ServerPlayer player() {
        return world.getConnection().getServerPlayer();
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }
}
