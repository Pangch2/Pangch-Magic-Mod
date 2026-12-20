package pangch.pangchMagicMod.spell;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.GameType;
import pangch.pangchMagicMod.spell.CastGameTest.Bench;

import static pangch.pangchMagicMod.spell.CastGameTest.finish;

/** 속성을 겪고 이해해 룬을 깨닫는지 확인한다. */
public class LessonGameTest {

    /** 다시 셀 수 있을 만큼 시간이 지난 것처럼 되풀이한다. */
    private static void repeat(Growth growth, Lesson lesson, int times) {
        growth.understanding[lesson.element.ordinal()] += lesson.worth(growth.lessons.merge(lesson, times, Integer::sum)) - lesson.worth(growth.lessons.get(lesson) - times);
    }

    @GameTest
    public void variedExperienceTeachesTheElement(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        bench.caster.setGameMode(GameType.SURVIVAL);
        Growth growth = Growth.of(bench.caster);
        growth.practice = 10_000;
        bench.caster.setAttached(Growth.SLOTS, Growth.MAX_SLOTS);
        helper.assertTrue(Growth.knows(bench.caster, Rune.REFLECT) && !Growth.knows(bench.caster, Rune.FIRE), "precision alone should not teach an element");

        repeat(growth, Lesson.IGNITE, 30);
        Growth.experience(bench.caster, Lesson.IGNITE);
        helper.assertFalse(Growth.knows(bench.caster, Rune.FIRE), "one kind of experience should not be enough");
        double before = growth.understanding[Element.FIRE.ordinal()];
        Growth.experience(bench.caster, Lesson.IGNITE);
        helper.assertTrue(growth.understanding[Element.FIRE.ordinal()] == before, "the same experience should not count twice at once");

        double control = Growth.control(bench.caster, Element.FIRE);
        helper.assertTrue(control < Growth.control(bench.caster, Element.ICE), "understanding should help only its own element");
        bench.caster.hurtServer(helper.getLevel(), helper.getLevel().damageSources().lava(), 1);
        helper.assertTrue(growth.lessons.containsKey(Lesson.LAVA), "being burnt by lava should teach");
        helper.assertTrue(Growth.knows(bench.caster, Rune.FIRE) && !Growth.knows(bench.caster, Rune.ICE), "a second kind should teach fire only");
        finish(helper, bench.caster);
    }

    /** 이해도가 없던 때의 기록도 읽고, 새 기록과 구별한다. */
    @GameTest
    public void oldRecordsAreStillRead(GameTestHelper helper) {
        Growth old = Growth.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"practice\":300.0,\"runes\":{\"fire\":3},\"spells\":{}}")).getOrThrow();
        helper.assertTrue(old.beforeLessons && old.practice == 300, "an old record should be recognized");
        repeat(old, Lesson.GLIDE, 2);
        Growth saved = Growth.CODEC.parse(JsonOps.INSTANCE, Growth.CODEC.encodeStart(JsonOps.INSTANCE, old).getOrThrow()).getOrThrow();
        helper.assertTrue(!saved.beforeLessons && saved.lessons.get(Lesson.GLIDE) == 2, "lessons should be saved");
        helper.assertTrue(Math.abs(saved.understanding[Element.WIND.ordinal()] - Lesson.GLIDE.worth(2)) < 1e-9, "understanding should be restored");
        helper.succeed();
    }
}
