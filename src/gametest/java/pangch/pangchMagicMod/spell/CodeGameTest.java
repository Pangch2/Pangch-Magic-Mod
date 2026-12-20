package pangch.pangchMagicMod.spell;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import pangch.pangchMagicMod.TestPlayers;
import pangch.pangchMagicMod.spell.CastGameTest.Bench;
import pangch.pangchMagicMod.spell.Node.Kind;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static pangch.pangchMagicMod.spell.CastGameTest.finish;

/** 코드와 노드가 연산으로 바뀌어 뜻대로 실행되는지 확인한다. */
public class CodeGameTest {

    private static Spell compile(GameTestHelper helper, String source, Map<String, String> remembered) {
        try {
            return Code.compile(source, remembered::get, rune -> true);
        } catch (Code.CodeException e) {
            helper.fail(e.reason().getString() + " " + Arrays.toString(((TranslatableContents) e.reason().getContents()).getArgs()) + "\n" + source);
            throw new IllegalStateException(e);
        }
    }

    @GameTest
    public void codeCalculatesLikePython(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        bench.cast(compile(helper, """
                # 함수, 반복, 조건, 변수
                def twice(x):
                    y = x * 2
                    return y

                def depth(n):
                    if n <= 0: return bonus
                    return depth(n - 1) + 1

                bonus = 0
                total = 0
                for i in range(1, 10, 3):
                    if i == 4:
                        continue
                    total += twice(i)        # 2 + 14
                while True:
                    total -= 1
                    if total < 11 and not total > 100 or False:
                        break                # 10
                for i in range(3, 0, -1):
                    bonus += i               # 6
                if total == 11: total = 0
                elif total != 10: total = 1
                else:
                    total = total + depth(4) # 20
                wait((total + -2 % 6 +
                      1) / 10)               # 2.5초
                """, Map.of()), 1);
        for (int i = 0; i < 20 && bench.casts.waitTicks[0] == 0; i++) bench.tick(1);
        helper.assertValueEqual(bench.casts.waitTicks[0], 50, "ticks calculated by the code");
        finish(helper, bench.caster);
    }

    @GameTest
    public void brokenCodeNamesTheLine(GameTestHelper helper) {
        Map<String, Integer> broken = Map.ofEntries(
                Map.entry("x = 1\nwait(y)", 2), Map.entry("wait(1", 1), Map.entry("if True:\nwait(1)", 2), Map.entry("wait(1)\n  wait(1)", 2),
                Map.entry("while True: wait(1) wait(2)", 1), Map.entry("wait(61)", 1), Map.entry("\n\nfly(3)", 3), Map.entry("break", 1),
                Map.entry("def f(a): pass\nf()", 2), Map.entry("return 1", 1), Map.entry("x = 3", 1), Map.entry("element('물')", 1),
                Map.entry("cast('없는 마법')", 1), Map.entry("damage()", 1), Map.entry("wait = 3", 1), Map.entry("1 < 2 < 3", 1),
                Map.entry("wait(" + "(".repeat(900) + "1" + ")".repeat(900) + ")", 1), Map.entry("wait(1)\n".repeat(200) + "x", 201), Map.entry("import os", 1));
        broken.forEach((source, line) -> {
            try {
                Code.compile(source, name -> null, rune -> true);
            } catch (Code.CodeException e) {
                helper.assertValueEqual(((TranslatableContents) e.reason().getContents()).getArgs()[0], line, "line of the mistake in " + source);
                return;
            }
            helper.fail("accepted " + source);
        });
        try {
            Code.compile("wait(1)\nreflect()", name -> null, rune -> rune != Rune.REFLECT);
            helper.fail("accepted an unlearned rune");
        } catch (Code.CodeException e) {
            helper.assertValueEqual(((TranslatableContents) e.reason().getContents()).getArgs()[0], 2, "line of the unlearned rune");
        }
        helper.succeed();
    }

    /** 부딪히면 함수가 불리고, 여러 발을 쏘아도 한 시전이므로 반복할수록 비싸진다. */
    @GameTest
    public void shotsCallBackAndShareTheirCost(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(1.5, 1, 5.5));
        Spell burst = compile(helper, """
                def on_hit(enemy):
                    if enemy: damage(enemy, 2)

                target = look(10)
                for i in range(3):
                    shoot(target, on_hit)
                """, Map.of());
        bench.cast(burst, 1);
        bench.tick(10);
        helper.assertValueEqual(zombie.getHealth(), 14f, "health after three shots");
        double effects = 0.5 + 10 * 0.01 + (1.4 + 1.1) * (1 + 1.2 + 1.44);
        double spent = 1000 - bench.vitals.mana[0];
        helper.assertTrue(spent > effects && spent < effects + 1.5, "spent " + spent + ", expected a little more than " + effects);

        helper.setBlock(new BlockPos(1, 2, 3), Blocks.STONE);
        bench.cast(compile(helper, """
                def boom(hit):
                    if not hit: damage(area(hit, 4), 3)
                shoot(None, boom)
                """, Map.of()), 1);
        bench.tick(10);
        helper.assertValueEqual(zombie.getHealth(), 11f, "health after an explosion at the wall");
        for (Spell left : bench.casts.spell) helper.assertTrue(left == null, "every branch should end");
        finish(helper, bench.caster);
    }

    @GameTest
    public void codeCanRecallOtherSpellsAndStopBySpentMana(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        Map<String, String> remembered = Map.of("상처", "for i in range(2):\n    damage(me(), 1)", "메아리", "cast('메아리')\nwait(1)");
        bench.cast(compile(helper, "i = 3\ncast('상처')\ncast('상처')\ndamage(me(), i)", remembered), 1);
        bench.tick(10);
        helper.assertValueEqual(bench.caster.getHealth(), 13f, "health after the recalled spells");
        bench.caster.setHealth(20);

        double before = bench.vitals.mana[0];
        bench.cast(compile(helper, "while True:\n    if spent() > 5: stop()\n    push(me(), 0)", Map.of()), 1);
        bench.tick(100);
        helper.assertTrue(bench.casts.spell[0] == null, "spell should stop by itself");
        helper.assertTrue(before - bench.vitals.mana[0] > 5 && before - bench.vitals.mana[0] < 9, "spent " + (before - bench.vitals.mana[0]));

        bench.cast(compile(helper, "cast('메아리')", remembered), 1);
        bench.tick(10);
        helper.assertTrue(bench.casts.spell[0] == null, "endless recursion should end the spell");
        finish(helper, bench.caster);
    }

    /** 끝나지 않는 계산도 한 틱을 독차지하지 못하고, 마나가 바닥나면 끝난다. */
    @GameTest
    public void endlessCodeDrainsMana(GameTestHelper helper) {
        Bench bench = new Bench(helper, 3);
        bench.cast(compile(helper, "while True: pass\nwait(1)", Map.of()), 1);
        bench.tick(1);
        helper.assertTrue(bench.vitals.mana[0] > 2, "one tick should not run everything");
        bench.tick(10);
        helper.assertValueEqual(bench.vitals.mana[0], 0.0, "mana after an endless loop");
        finish(helper, bench.caster);
    }

    private static List<Node> chain(Kind... kinds) {
        List<Node> nodes = new ArrayList<>(List.of(Node.of(Kind.START, 0, 0).linked(1, -1)));
        for (int i = 0; i < kinds.length; i++) nodes.add(Node.of(kinds[i], 0, 0).linked(i == kinds.length - 1 ? -1 : i + 2, -1));
        return nodes;
    }

    @GameTest
    public void nodesRepeatAndBranch(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(1.5, 1, 5.5));
        // 세 번 쏘아 맞을 때마다 피해를 주고, 끝나면 자신에게 피해를 준다.
        List<Node> nodes = List.of(
                Node.of(Kind.START, 0, 0).linked(1, -1),
                Node.of(Kind.LOOP, 0, 0).linked(5, 2),
                Node.of(Kind.SHOOT, 0, 0).linked(3, -1),
                Node.of(Kind.HIT, 0, 0).linked(-1, 4),
                Node.of(Kind.DAMAGE, 0, 0),
                Node.of(Kind.SELF, 0, 0).linked(6, -1),
                Node.of(Kind.DAMAGE, 0, 0).withValue(1));
        helper.assertTrue(Node.isValid(nodes), "nodes should be valid");
        bench.cast(Node.compile(nodes), 1);
        bench.tick(40);
        helper.assertValueEqual(zombie.getHealth(), 8f, "zombie after three hits");
        helper.assertValueEqual(bench.caster.getHealth(), 19f, "caster after the loop");

        zombie.setHealth(20);
        bench.cast(compile(helper, Node.toCode(nodes, true), Map.of()), 1);
        bench.tick(40);
        helper.assertValueEqual(zombie.getHealth(), 8f, "zombie after the same spell in code");
        helper.assertValueEqual(bench.caster.getHealth(), 18f, "caster after the same spell in code");

        zombie.setHealth(20);
        List<Node> converted = Node.fromRunes(List.of(Rune.SHOOT, Rune.HIT, Rune.DAMAGE, Rune.LIMIT, Rune.REPEAT, Rune.SELF, Rune.DAMAGE));
        helper.assertTrue(Node.isValid(converted), "converted nodes should be valid");
        bench.cast(Node.compile(converted), 1);
        bench.tick(40);
        helper.assertValueEqual(zombie.getHealth(), 8f, "zombie after the same spell in runes");
        helper.assertValueEqual(bench.caster.getHealth(), 14f, "caster after the same spell in runes");
        finish(helper, bench.caster);
    }

    /** 모든 조각과 룬이 다음 방식으로 바뀌고, 그 결과가 올바른 마법이다. */
    @GameTest
    public void everythingConvertsToTheNextMethod(GameTestHelper helper) {
        for (Kind kind : Kind.values()) if (kind != Kind.START) compile(helper, Node.toCode(chain(kind, Kind.WAIT), true), Map.of());
        for (Rune rune : Rune.values()) {
            List<Node> nodes = Node.fromRunes(List.of(rune, Rune.WAIT));
            helper.assertTrue(Node.isValid(nodes), rune + " should convert");
            Node.compile(nodes);
        }
        List<Node> longest = Node.fromRunes(Collections.nCopies(Rune.MAX_RUNES, Rune.SHOOT));
        helper.assertTrue(Node.isValid(longest), "the longest rune spell should convert");
        compile(helper, Node.toCode(longest, true), Map.of());
        helper.succeed();
    }

    /** 스크롤의 마법을 코드로 옮겨도 같은 연산을 같은 순서로 실행한다. */
    @GameTest
    public void namedMagicKeepsItsOpsInCode(GameTestHelper helper) {
        for (Magic magic : Magic.values()) {
            // 스크롤을 만드는 연산은 함수가 없다.
            if (magic == Magic.SONG_OF_MANA) continue;
            Spell code = compile(helper, Node.toCode(Node.from(magic.spell()), false), Map.of());
            helper.assertValueEqual(effects(code), effects(magic.spell()), "ops of " + magic);
        }
        helper.succeed();
    }

    /** 흐름과 계산을 뺀 연산. 마력은 처음부터 마력이므로 입히지 않아도 같다. */
    private static List<String> effects(Spell spell) {
        List<String> effects = new ArrayList<>();
        for (int i = 0; i < spell.ops().length; i++) {
            byte op = spell.ops()[i];
            double arg = spell.args()[i];
            if (Op.isMath(op) || op == Op.CHECK || op == Op.HIT || op == Op.REPEAT || op == Op.LIMIT || op == Op.ELEMENT && arg == Element.MANA.ordinal()) continue;
            effects.add(op + ":" + arg);
        }
        return effects;
    }

    @GameTest
    public void tangledNodesAreRejected(GameTestHelper helper) {
        List<List<Node>> broken = List.of(
                List.of(Node.of(Kind.WAIT, 0, 0)),
                List.of(Node.of(Kind.START, 0, 0).linked(1, -1), Node.of(Kind.WAIT, 0, 0).linked(1, -1)),
                List.of(Node.of(Kind.START, 0, 0).linked(1, -1), Node.of(Kind.LOOP, 0, 0).linked(2, 2), Node.of(Kind.WAIT, 0, 0)),
                List.of(Node.of(Kind.START, 0, 0).linked(7, -1)),
                List.of(Node.of(Kind.START, 0, 0).linked(1, -1), Node.of(Kind.DAMAGE, 0, 0).withValue(Double.NaN)),
                List.of(Node.of(Kind.START, 0, 0).linked(1, -1), Node.of(Kind.FIRE, 0, 0).withValue(40)),
                // 스크롤의 마법을 볼 때만 나오는 조각
                List.of(Node.of(Kind.START, 0, 0).linked(1, -1), Node.of(Kind.BLAST, 0, 0)));
        for (List<Node> nodes : broken) {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            Node.LIST_STREAM_CODEC.encode(buf, nodes);
            try {
                Node.LIST_STREAM_CODEC.decode(buf);
            } catch (DecoderException expected) {
                continue;
            }
            helper.fail("accepted " + nodes);
        }
        helper.succeed();
    }

    /** 방식은 고대 마법서로 차례로 깨닫고, 기억한 코드는 책 없이 그 슬롯에서 나간다. */
    @GameTest
    public void methodsUnlockInOrder(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.join(helper, new GameProfile(UUID.randomUUID(), "scholar"));
        Memo memo = new Memo("상처", "damage(me(), 3)");
        Memo.save(player, 0, memo);
        helper.assertTrue(Memo.of(player, 0).isEmpty(), "code saved before learning the method");
        helper.assertFalse(Growth.study(player), "a beginner should not understand the book");
        Growth.of(player).practice = 10_000;
        helper.assertTrue(Growth.study(player) && Growth.knows(player, CraftMethod.NODE) && !Growth.knows(player, CraftMethod.TEXT), "nodes come first");
        helper.assertTrue(Growth.study(player) && Growth.knows(player, CraftMethod.TEXT), "code comes next");
        helper.assertFalse(Growth.study(player), "nothing is left to learn");

        Memo.save(player, 1, memo);
        helper.assertTrue(Memo.of(player, 1).isEmpty(), "code saved in a locked slot");
        Memo.save(player, 0, new Memo("틀림", "damage("));
        helper.assertTrue(Memo.of(player, 0).isEmpty(), "broken code was saved");
        Memo.save(player, 0, memo);
        helper.assertValueEqual(Memo.of(player, 0), memo, "remembered code");
        Memo.save(player, 0, new Memo("", ""));
        helper.assertTrue(Memo.of(player, 0).isEmpty(), "forgotten code");
        finish(helper, player);
    }
}
