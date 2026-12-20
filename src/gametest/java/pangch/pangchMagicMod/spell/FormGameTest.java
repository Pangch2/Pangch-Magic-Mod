package pangch.pangchMagicMod.spell;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.phys.Vec3;
import pangch.pangchMagicMod.spell.CastGameTest.Bench;

import java.util.List;
import java.util.Map;

import static pangch.pangchMagicMod.spell.CastGameTest.assertClose;
import static pangch.pangchMagicMod.spell.CastGameTest.finish;
import static pangch.pangchMagicMod.spell.CastGameTest.spell;

/** 모양이 마법의 성능과 비용을 바꾸는지 확인한다. */
public class FormGameTest {

    private static final int SPEAR = 0;
    private static final int BLADE = 1;
    private static final int SPHERE = 2;

    private static Zombie zombie(GameTestHelper helper, double x, double z) {
        return helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(x, 1, z));
    }

    private static Spell shot(int form) {
        return spell(CraftMethod.TEXT, Op.FORM, form, Op.SHOOT, 20, Op.DAMAGE, 4);
    }

    @GameTest
    public void spearsPierceAndBladesCutWide(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        Zombie front = zombie(helper, 1.5, 4.5), behind = zombie(helper, 1.5, 6.5), beside = zombie(helper, 2.6, 4.5);
        bench.cast(shot(SPEAR), 1);
        bench.tick(20);
        helper.assertTrue(front.getHealth() < 20 && behind.getHealth() < 20, "a spear should pierce the first zombie");
        helper.assertValueEqual(beside.getHealth(), 20f, "a spear should be narrow");
        helper.assertTrue(bench.casts.spell[0] == null && bench.casts.spell[1] == null, "piercing branches should end");

        front.setHealth(20);
        behind.setHealth(20);
        bench.cast(shot(SPHERE), 1);
        bench.tick(20);
        helper.assertTrue(front.getHealth() < 20, "a sphere should hit the first zombie");
        helper.assertValueEqual(behind.getHealth(), 20f, "a sphere should not pierce");

        front.setHealth(20);
        behind.discard();
        double before = bench.vitals.mana[0];
        bench.cast(shot(BLADE), 1);
        bench.tick(4);
        helper.assertTrue(front.getHealth() < 20 && beside.getHealth() < 20, "a blade should cut both");
        helper.assertTrue(front.getHealth() > 16, "a blade should hurt less");
        helper.assertTrue(before - bench.vitals.mana[0] < 5, "hitting two at once should cost one hit");
        finish(helper, bench.caster);
    }

    /** 꿰뚫은 갈래는 맞은 생물에게 할 일만 하고, 마법을 처음부터 되풀이하지 않는다. */
    @GameTest
    public void piercingDoesNotRepeatTheWholeSpell(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        Zombie front = zombie(helper, 1.5, 4.5), behind = zombie(helper, 1.5, 6.5);
        bench.cast(spell(CraftMethod.TEXT, Op.FORM, SPEAR, Op.SHOOT, 20, Op.HIT, 0, Op.DAMAGE, 1, Op.SELF, 0, Op.DAMAGE, 1, Op.LIMIT, 2, Op.REPEAT, 0), 1);
        bench.tick(60);
        float left = 20 - 2 * (float) (1 / 1.15);
        helper.assertTrue(Math.abs(front.getHealth() - left) < 0.01, "first zombie has " + front.getHealth());
        helper.assertTrue(Math.abs(behind.getHealth() - left) < 0.01, "second zombie has " + behind.getHealth());
        helper.assertValueEqual(bench.caster.getHealth(), 18f, "only the main spell should return to the caster");
        finish(helper, bench.caster);
    }

    @GameTest
    public void unfitShapesCostMoreAndScatter(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        double mana = cost(bench, Element.MANA, SPEAR, 0), lightning = cost(bench, Element.LIGHTNING, SPEAR, 0), fire = cost(bench, Element.FIRE, SPEAR, 0);
        helper.assertTrue(mana < 1.15 && lightning < 1.15, "spears should suit mana and lightning: " + mana + ", " + lightning);
        helper.assertTrue(fire > 2, "fire should resist being a spear: " + fire);
        helper.assertTrue(cost(bench, Element.FIRE, SPHERE, 0) < 1.6, "fire should accept a sphere");
        helper.assertTrue(cost(bench, Element.LIGHTNING, SPHERE, 0) > 3, "lightning should resist a sphere");

        // 하늘로 쏘아 흐트러지는 정도만 본다.
        bench.caster.setXRot(-90);
        bench.cast(spell(CraftMethod.TEXT, Op.ELEMENT, Element.FIRE.ordinal(), Op.FORM, SPEAR, Op.SHOOT, 10, Op.DAMAGE, 1), 1);
        bench.tick(2);
        int pierce = Form.pierce(bench.casts, 0);
        bench.tick(15);
        helper.assertTrue(pierce > 1 && Form.pierce(bench.casts, 0) == 0, "a fire spear should loosen into a flame");
        bench.casts.release(0);
        bench.cast(spell(CraftMethod.TEXT, Op.ELEMENT, Element.FIRE.ordinal(), Op.FORM, SPEAR, Op.BIND, 4, Op.SHOOT, 10, Op.DAMAGE, 1), 1);
        bench.tick(17);
        helper.assertValueEqual(bench.casts.drift[0], 0f, "a bound spear should keep its shape");
        helper.assertTrue(cost(bench, Element.FIRE, SPEAR, 4) > fire, "binding should cost mana");
        bench.casts.release(0);

        bench.cast(spell(CraftMethod.TEXT, Op.ELEMENT, Element.NATURE.ordinal(), Op.SHOOT, 10, Op.DAMAGE, 1), 1);
        bench.tick(1);
        float sprout = Form.now(bench.casts, 0, Form.LENGTH);
        bench.tick(20);
        helper.assertTrue(Form.now(bench.casts, 0, Form.LENGTH) > sprout * 2, "nature should grow while flying");
        finish(helper, bench.caster);
    }

    private static double cost(Bench bench, Element element, int form, double bind) {
        float[] shape = new float[Form.SIZE];
        Form.set(shape, 0, Op.FORM, form);
        Form.set(shape, 0, Op.BIND, bind);
        return Form.cost(shape, 0, element, Growth.control(bench.caster, element));
    }

    /** 무기는 때려도 손에 남고, 던지면 사라진다. 쥐고 있는 동안 마나가 든다. */
    @GameTest
    public void heldSpearThrustsAndIsThrown(GameTestHelper helper) throws Code.CodeException {
        Bench bench = new Bench(helper, 1000);
        Zombie near = zombie(helper, 1.5, 4.5), far = zombie(helper, 1.5, 7.5);
        List<Spell> spells = List.of(
                Rune.compile(List.of(Rune.SPEAR, Rune.WIELD, Rune.SHOOT, Rune.DAMAGE)),
                spell(CraftMethod.TEXT, Op.FORM, SPEAR, Op.WIELD, 10, Op.DAMAGE, 4),
                Node.compile(Node.fromRunes(List.of(Rune.SPEAR, Rune.WIELD, Rune.DAMAGE))),
                Code.compile("shape('창')\nenemy = wield(10)\ndamage(enemy, 4)", name -> null, rune -> true),
                Code.compile("shape('창')\nwield(10)\nenemy = shoot(aim(16))\nif enemy: damage(enemy, 4)", name -> null, rune -> true));
        for (Spell spell : spells) {
            near.setHealth(20);
            far.setHealth(20);
            bench.cast(spell, 1);
            bench.tick(5);
            helper.assertTrue(bench.caster.getAttached(Weapon.HELD) != null, "the weapon should be in the hand");
            double mana = bench.vitals.mana[0];
            bench.tick(20);
            helper.assertTrue(bench.vitals.mana[0] < mana - 0.2, "holding should drain mana");
            CastWeapons.strike(bench.casts, bench.caster);
            CastWeapons.strike(bench.casts, bench.caster);
            bench.tick(4);
            helper.assertTrue(near.getHealth() < 17 && near.getHealth() > 14, "one thrust should hit the near zombie once: " + near.getHealth());
            helper.assertValueEqual(far.getHealth(), 20f, "the far zombie is out of reach");
            helper.assertTrue(CastWeapons.release(bench.casts, bench.caster), "the weapon should be thrown");
            helper.assertTrue(bench.caster.getAttached(Weapon.HELD) == null, "a thrown weapon should leave the hand");
            bench.tick(20);
            helper.assertTrue(far.getHealth() < 17, "the thrown spear should pierce to the far zombie");
            for (Spell left : bench.casts.spell) helper.assertTrue(left == null, "nothing should be left after the throw");
        }
        finish(helper, bench.caster);
    }

    @GameTest
    public void heldBladeSwingsWideAndScattersWhenHurt(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        Zombie left = zombie(helper, 2.8, 3.5), right = zombie(helper, 0.6, 3.5);
        bench.cast(spell(CraftMethod.TEXT, Op.FORM, BLADE, Op.WIELD, 3, Op.DAMAGE, 4), 1);
        bench.tick(1);
        CastWeapons.strike(bench.casts, bench.caster);
        bench.tick(1);
        helper.assertTrue(left.getHealth() < 20 && right.getHealth() < 20, "a swing should hit both sides");
        int hits = 0;
        while (CastWeapons.endure(bench.casts, 0)) hits++;
        helper.assertValueEqual(hits, 4, "hits the weapon endures");
        bench.tick(60);
        helper.assertTrue(bench.casts.spell[0] == null && bench.caster.getAttached(Weapon.HELD) == null, "the weapon should vanish in time");

        bench.cast(spell(CraftMethod.TEXT, Op.WIELD, 3), 1);
        bench.cast(spell(CraftMethod.TEXT, Op.ELEMENT, Element.FIRE.ordinal(), Op.WIELD, 3), 1);
        bench.tick(1);
        helper.assertTrue(Form.upkeep(bench.casts, 1) > 3 * Form.upkeep(bench.casts, 0), "fire should be harder to hold than mana");
        finish(helper, bench.caster);
    }

    @GameTest
    public void codeAndRunesShareShapes(GameTestHelper helper) throws Code.CodeException {
        Spell code = Code.compile("shape('창')\nlength(4)\nshoot(None)", name -> null, rune -> true);
        helper.assertTrue(Rune.glyphs(code).contains(Rune.SPEAR), "code should be chanted with the spear rune");
        Bench bench = new Bench(helper, 1000);
        bench.caster.setXRot(-90);
        bench.cast(code, 1);
        bench.tick(6);
        assertClose(helper, 4, Form.now(bench.casts, 0, Form.LENGTH), "length written in code");
        assertClose(helper, 0.15, Form.now(bench.casts, 0, Form.WIDTH), "width of a spear");
        try {
            Code.compile("shape('상자')", Map.<String, String>of()::get, rune -> true);
            helper.fail("accepted an unknown shape");
        } catch (Code.CodeException expected) {
            finish(helper, bench.caster);
        }
    }
}
