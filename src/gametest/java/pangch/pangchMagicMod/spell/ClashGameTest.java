package pangch.pangchMagicMod.spell;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import pangch.pangchMagicMod.spell.CastGameTest.Bench;

import java.util.Arrays;
import java.util.UUID;

import static pangch.pangchMagicMod.TestPlayers.join;
import static pangch.pangchMagicMod.spell.CastGameTest.finish;
import static pangch.pangchMagicMod.spell.CastGameTest.spell;

/** 마법끼리, 마법과 막이 부딪혔을 때를 확인한다. */
public class ClashGameTest {

    /** 벤치의 시전자를 마주 보는 상대 */
    private static ServerPlayer rival(GameTestHelper helper) {
        ServerPlayer rival = join(helper, new GameProfile(UUID.randomUUID(), "rival"));
        rival.snapTo(helper.absoluteVec(new Vec3(1.5, 1, 7.5)), 180, 0);
        return rival;
    }

    private static Spell bolt(Element element, double damage) {
        return spell(CraftMethod.TEXT, Op.ELEMENT, element.ordinal(), Op.SHOOT, 10, Op.DAMAGE, damage);
    }

    /** 마주 보고 쏜 두 마법을 부딪힐 때까지 날린다. 0은 벤치의 마법, 1은 상대의 마법이다. */
    private static void duel(Bench bench, ServerPlayer rival, Spell mine, Spell theirs) {
        for (int id = 0; id < bench.casts.spell.length; id++) bench.casts.release(id);
        bench.cast(mine, 1);
        bench.casts.start(rival, theirs, 0, 1);
        for (int i = 0; i < 8; i++) {
            bench.tick(1);
            CollisionSystem.tick(bench.casts);
        }
    }

    @GameTest
    public void oppositesCancelAndTheStrongerRemains(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        ServerPlayer rival = rival(helper);
        double[] might = bench.casts.might;
        duel(bench, rival, bolt(Element.FIRE, 12), bolt(Element.ICE, 4));
        helper.assertTrue(might[0] > 0.2 && might[0] < 0.9, "the stronger fire should be weakened: " + might[0]);
        helper.assertTrue(bench.casts.spell[1] == null, "the weaker ice should vanish");

        duel(bench, rival, bolt(Element.MANA, 4), bolt(Element.MANA, 4));
        helper.assertTrue(bench.casts.spell[0] == null && bench.casts.spell[1] == null, "equal mana should cancel out");

        duel(bench, rival, bolt(Element.LIGHTNING, 4), bolt(Element.NATURE, 4));
        helper.assertTrue(might[0] == 1 && might[1] == 1, "unrelated elements should pass each other");

        duel(bench, rival, bolt(Element.WIND, 20), bolt(Element.LIGHTNING, 4));
        helper.assertTrue(might[1] == 1 && bench.casts.drift[1] >= 0.2f, "wind should scatter without weakening");

        duel(bench, bench.caster, bolt(Element.FIRE, 4), bolt(Element.ICE, 4));
        helper.assertTrue(might[0] == 1 && might[1] == 1, "one's own spells should not cancel");
        finish(helper, rival);
        finish(helper, bench.caster);
    }

    private static int raise(Bench bench, ServerPlayer owner, Spell spell) {
        bench.casts.start(owner, spell, 0, 1);
        bench.tick(1);
        Barriers b = PlayerCasts.BARRIERS;
        for (int id = 0; id < b.ticks.length; id++) if (b.ticks[id] > 0 && b.owner[id] == owner) return id;
        return -1;
    }

    @GameTest
    public void barriersWearOutAndThinOnesBreakSooner(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        ServerPlayer rival = rival(helper);
        Barriers b = PlayerCasts.BARRIERS;
        Spell shot = spell(CraftMethod.TEXT, Op.SHOOT, 60, Op.DAMAGE, 10);

        int plain = raise(bench, rival, spell(CraftMethod.TEXT, Op.WALL, 3));
        double full = b.durability[plain];
        bench.cast(shot, 1);
        bench.tick(5);
        helper.assertTrue(b.durability[plain] < full && b.ticks[plain] > 0, "a plain wall should wear but hold");
        helper.assertValueEqual(rival.getHealth(), 20f, "health behind the wall");
        BarrierSystem.drop(b, plain);

        int thin = raise(bench, rival, spell(CraftMethod.TEXT, Op.THICKNESS, 0.05, Op.LENGTH, 1, Op.WIDTH, 1, Op.WALL, 3));
        helper.assertTrue(b.durability[thin] < full / 2, "a thin wall should be weak: " + b.durability[thin]);
        b.durability[thin] = 4;
        bench.cast(shot, 1);
        bench.tick(5);
        helper.assertTrue(b.ticks[thin] == 0 || b.owner[thin] != rival, "the thin wall should break");
        helper.assertTrue(rival.getHealth() < 20 && rival.getHealth() > 10, "only the rest should go through: " + rival.getHealth());

        float[] form = new float[Form.SIZE * 2];
        Arrays.fill(form, Form.NATURAL);
        Form.set(form, 1, Op.THICKNESS, 1.5);
        helper.assertTrue(Form.scale(Op.WALL, form, 1, Element.MANA, 1) > 3 * Form.scale(Op.WALL, form, 0, Element.MANA, 1), "a thick wall should cost more");
        finish(helper, rival);
        finish(helper, bench.caster);
    }

    /** 넓은 범위는 멀리 닿고 약하며, 좁은 범위는 가까이만 닿고 강하다. */
    @GameTest
    public void areasTradeReachForForce(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        bench.cast(spell(CraftMethod.TEXT, Op.FORM, 2, Op.AREA, 3, Op.WAIT, 1), 1);
        bench.cast(spell(CraftMethod.TEXT, Op.FORM, 0, Op.AREA, 3, Op.WAIT, 1), 1);
        bench.cast(spell(CraftMethod.TEXT, Op.AREA, 3, Op.WAIT, 1), 1);
        bench.tick(1);
        helper.assertTrue(Form.spread(bench.casts, 0) > 1.2 && bench.casts.force[0] < 1, "a sphere should be wide and weak");
        helper.assertTrue(Form.spread(bench.casts, 1) < 0.8 && bench.casts.force[1] > 1, "a spear should be narrow and strong");
        helper.assertTrue(Form.spread(bench.casts, 2) == 1 && bench.casts.force[2] == 1, "an unshaped area should stay as written");
        finish(helper, bench.caster);
    }
}
