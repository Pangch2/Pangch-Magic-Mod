package pangch.pangchMagicMod.spell;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import pangch.pangchMagicMod.MagicConfig;
import pangch.pangchMagicMod.vitals.PlayerVitals;
import pangch.pangchMagicMod.vitals.Vitals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.UUID;

import static pangch.pangchMagicMod.TestPlayers.join;
import static pangch.pangchMagicMod.TestPlayers.players;
import static pangch.pangchMagicMod.vitals.PlayerVitals.VITALS;

public class CastGameTest {

    private static final Spell BOLT = spell(CraftMethod.TEXT, Op.SHOOT, 20, Op.DAMAGE, 4, Op.PUSH, 1);

    /** 실제 서버 틱과 상관없이 직접 한 틱씩 진행하는 시전 */
    static final class Bench {
        final Casts casts = new Casts();
        final Vitals vitals = new Vitals();
        final ServerPlayer caster;

        Bench(GameTestHelper helper, double mana) {
            caster = join(helper, new GameProfile(UUID.randomUUID(), "caster"));
            caster.snapTo(helper.absoluteVec(new Vec3(1.5, 1, 1.5)), 0, 0);
            vitals.maxMana[0] = vitals.mana[0] = vitals.maxLife[0] = vitals.life[0] = mana;
        }

        void cast(Spell spell, double costScale) {
            casts.start(caster, spell, 0, costScale);
        }

        ItemStack chant(Rune... runes) {
            return chant(Map.of(), runes);
        }

        ItemStack chant(Map<Rune, String> phrases, Rune... runes) {
            ItemStack book = new ItemStack(Items.BOOK);
            caster.setItemInHand(InteractionHand.MAIN_HAND, book);
            casts.startChant(casts.start(caster, Rune.compile(List.of(runes)), 0, 1), List.of(runes), phrases, book);
            return book;
        }

        void tick(int times) {
            for (int i = 0; i < times; i++) CastSystem.tick(casts, vitals, 1.2);
        }
    }

    @GameTest
    public void repeatedOpsCostMoreAndSpreadOverTicks(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        bench.cast(spell(CraftMethod.RUNE, Op.SELF, 0, Op.SELF, 0, Op.SELF, 0, Op.SELF, 0, Op.SELF, 0, Op.LOOK, 10), 2);
        bench.tick(1);
        assertClose(helper, 1000 - 2 * 0.1 * (1 + 1.2 + 1.44 + 1.728), bench.vitals.mana[0], "mana after four ops");
        bench.tick(1);
        assertClose(helper, 1000 - 2 * 0.1 * (1 + 1.2 + 1.44 + 1.728 + 2.0736) - 2 * 0.6, bench.vitals.mana[0], "mana after all ops");
        helper.assertTrue(bench.casts.spell[0] == null, "finished spell should be released");
        finish(helper, bench.caster);
    }

    /** 범위가 큰 마법이 다른 테스트에 닿지 않게 높은 하늘에서 쓴다. */
    @GameTest
    public void everyScrollSpellRunsToItsEnd(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1);
        Vec3 sky = new Vec3(1.5, 150, 1.5);
        Set<Magic> bolts = EnumSet.of(Magic.RUBY_DREAM, Magic.FIREBALL, Magic.ICE_BOLT, Magic.CONE_FROST, Magic.REVENDA, Magic.MANA_SHOWER);
        for (Magic magic : Magic.values()) {
            bench.caster.snapTo(helper.absoluteVec(sky), 0, 0);
            bench.caster.setHealth(20);
            Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, sky.add(0, 0, 3));
            int id = bench.casts.start(bench.caster, magic.spell(), 0, 1);
            bench.casts.scroll[id] = true;
            bench.tick(1300);
            for (Spell left : bench.casts.spell) helper.assertTrue(left == null, magic + " should end");
            helper.assertValueEqual(bench.vitals.mana[0], 1.0, "caster mana after " + magic);
            if (bolts.contains(magic)) helper.assertTrue(zombie.getHealth() < 20, magic + " should hurt the zombie");
            zombie.discard();
        }
        finish(helper, bench.caster);
    }

    @GameTest
    public void creativeCastsForFree(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1);
        bench.caster.setGameMode(GameType.CREATIVE);
        bench.cast(spell(CraftMethod.TEXT, Op.SELF, 0, Op.DAMAGE, 1000), 1);
        bench.tick(1);
        helper.assertValueEqual(bench.vitals.mana[0], 1.0, "creative mana");
        finish(helper, bench.caster);
    }

    @GameTest
    public void boltHitsAfterFlying(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(1.5, 1, 5.5));
        bench.cast(BOLT, 1);
        bench.tick(3);
        helper.assertValueEqual(zombie.getHealth(), 20f, "health while the bolt is flying");
        bench.tick(3);
        helper.assertValueEqual(zombie.getHealth(), 16f, "health after the hit");
        helper.assertTrue(zombie.getDeltaMovement().z > 0.5, "zombie should be pushed away");
        helper.assertTrue(bench.casts.spell[0] == null, "finished spell should be released");
        finish(helper, bench.caster);
    }

    @GameTest
    public void boltStopsAtWall(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(1.5, 1, 5.5));
        helper.setBlock(new BlockPos(1, 2, 3), Blocks.STONE);
        bench.cast(BOLT, 1);
        bench.tick(10);
        helper.assertValueEqual(zombie.getHealth(), 20f, "health behind the wall");
        assertClose(helper, 1000 - 1.4, bench.vitals.mana[0], "only the shot should cost mana");
        helper.assertTrue(bench.casts.spell[0] == null, "missed spell should be released");
        finish(helper, bench.caster);
    }

    @GameTest
    public void lookTargetsAndPullsWithoutFlying(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(1.5, 1, 5.5));
        bench.cast(spell(CraftMethod.TEXT, Op.LOOK, 2, Op.PULL, 1), 1);
        bench.tick(1);
        helper.assertTrue(zombie.getDeltaMovement().z > -0.1, "zombie is out of range");
        bench.cast(spell(CraftMethod.TEXT, Op.LOOK, 10, Op.PULL, 1), 1);
        bench.tick(1);
        helper.assertTrue(zombie.getDeltaMovement().z < -0.5, "zombie should be pulled in");
        finish(helper, bench.caster);
    }

    @GameTest
    public void runesExpandInOrder(GameTestHelper helper) {
        Spell spell = Rune.compile(List.of(Rune.SHOOT, Rune.DAMAGE, Rune.PUSH));
        helper.assertValueEqual(spell.method(), CraftMethod.RUNE, "craft method");
        helper.assertValueEqual(Arrays.toString(spell.ops()),
                Arrays.toString(new byte[]{Op.AIM, Op.SHOOT, Op.CHECK, Op.DAMAGE, Op.CHECK, Op.PUSH}), "ops");
        helper.assertValueEqual(Arrays.toString(spell.args()), Arrays.toString(new double[]{16, 20, 0, 4, 0, 1}), "args");
        for (Rune rune : Rune.values()) Rune.compile(List.of(rune));
        helper.succeed();
    }

    @GameTest
    public void shootRuneAimsAutomatically(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(2.5, 1, 5.5));
        bench.cast(BOLT, 1);
        bench.tick(20);
        helper.assertValueEqual(zombie.getHealth(), 20f, "health after an unaimed shot");

        Spell rune = Rune.compile(List.of(Rune.SHOOT, Rune.DAMAGE));
        for (int y = 1; y <= 3; y++) for (int x = 1; x <= 2; x++) helper.setBlock(new BlockPos(x, y, 3), Blocks.STONE);
        bench.cast(rune, 1);
        bench.tick(1);
        helper.assertTrue(CastAim.target(bench.casts, 0) == null, "hidden zombie must not be targeted");
        bench.casts.release(0);

        for (int y = 1; y <= 3; y++) for (int x = 1; x <= 2; x++) helper.setBlock(new BlockPos(x, y, 3), Blocks.AIR);
        bench.cast(rune, 1);
        bench.tick(10);
        helper.assertValueEqual(zombie.getHealth(), 16f, "health after an aimed shot");
        finish(helper, bench.caster);
    }

    @GameTest
    public void damageRunesStack(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(1.5, 1, 5.5));
        bench.cast(Rune.compile(List.of(Rune.GAZE, Rune.DAMAGE, Rune.DAMAGE)), 1);
        bench.tick(2);
        helper.assertValueEqual(zombie.getHealth(), 12f, "health after two damage runes");
        finish(helper, bench.caster);
    }

    @GameTest
    public void checkEndsSpellWithoutTarget(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        bench.cast(Rune.compile(List.of(Rune.GAZE, Rune.DAMAGE, Rune.PUSH)), 1);
        bench.tick(1);
        assertClose(helper, 1000 - 0.7 - 0.2, bench.vitals.mana[0], "only the look and the check should cost mana");
        helper.assertTrue(bench.casts.spell[0] == null, "spell without target should end");
        finish(helper, bench.caster);
    }

    @GameTest
    public void waitDelaysNextOp(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        bench.cast(spell(CraftMethod.TEXT, Op.WAIT, 0.5, Op.SELF, 0, Op.DAMAGE, 1), 1);
        bench.tick(10);
        helper.assertValueEqual(bench.caster.getHealth(), 20f, "health while waiting");
        bench.tick(1);
        helper.assertValueEqual(bench.caster.getHealth(), 19f, "health after waiting");
        finish(helper, bench.caster);
    }

    @GameTest
    public void spellRunsAfterChant(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(1.5, 1, 5.5));
        bench.chant(Rune.GAZE, Rune.DAMAGE);
        bench.tick(1);
        helper.assertValueEqual(circle(bench).line(), Rune.GAZE.phrase(false), "first phrase");
        helper.assertValueEqual(circle(bench).ticks(), CastSystem.TICKS_PER_PHRASE, "time to write the first phrase");
        helper.assertValueEqual(circle(bench).phrase(), 0, "first glyph");
        bench.tick(CastSystem.TICKS_PER_PHRASE);
        helper.assertValueEqual(circle(bench).line(), Rune.DAMAGE.phrase(false), "second phrase");
        bench.tick(CastSystem.TICKS_PER_PHRASE - 1);
        helper.assertValueEqual(zombie.getHealth(), 20f, "health during the chant");
        helper.assertValueEqual(bench.vitals.mana[0], 1000.0, "mana during the chant");
        bench.tick(1);
        helper.assertValueEqual(zombie.getHealth(), 16f, "health after the chant");
        helper.assertValueEqual(circle(bench).line().getString(), "", "phrase should disappear after the chant");
        helper.assertValueEqual(circle(bench).phrase(), 2, "finished circle");
        finish(helper, bench.caster);
    }

    private static CastCircle circle(Bench bench) {
        return bench.caster.getAttached(PlayerCasts.CIRCLE);
    }

    @GameTest
    public void writtenPhrasesReplaceTheUsualOnes(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        bench.chant(Map.of(Rune.SELF, "%s 나를 보라"), Rune.SELF, Rune.WAIT);
        bench.tick(1);
        Component written = circle(bench).line();
        helper.assertValueEqual(written.getString(), "%s 나를 보라", "written phrase");
        helper.assertValueEqual(written.getStyle(), Rune.SELF.phrase(false).getStyle(), "written phrase keeps the color of its rune");
        bench.tick(CastSystem.TICKS_PER_PHRASE);
        helper.assertValueEqual(circle(bench).line(), Rune.WAIT.phrase(false), "phrase that was not written");
        bench.casts.release(0);
        finish(helper, bench.caster);
    }

    @GameTest
    public void chantNeedsTheBookInEitherHand(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        ItemStack book = bench.chant(Rune.SELF, Rune.WAIT);
        bench.tick(1);
        bench.caster.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        bench.caster.setItemInHand(InteractionHand.OFF_HAND, book);
        bench.tick(1);
        helper.assertTrue(bench.casts.spell[0] != null, "moving the book to the other hand should be fine");
        bench.caster.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        bench.tick(1);
        helper.assertTrue(bench.casts.spell[0] == null, "putting the book away should stop the chant");
        helper.assertFalse(bench.caster.hasAttached(PlayerCasts.CIRCLE), "circle should vanish when the chant stops");
        finish(helper, bench.caster);
    }

    @GameTest(maxTicks = 60)
    public void onlyOneChantAtATime(GameTestHelper helper) {
        ServerPlayer caster = join(helper, new GameProfile(UUID.randomUUID(), "hasty"));
        caster.snapTo(helper.absoluteVec(new Vec3(1.5, 1, 1.5)), 0, 0);
        VITALS.maxMana[PlayerVitals.id(caster)] = VITALS.mana[PlayerVitals.id(caster)] = 1000;
        ItemStack book = new ItemStack(Items.BOOK);
        caster.setItemInHand(InteractionHand.MAIN_HAND, book);
        for (int i = 0; i < 3; i++) PlayerCasts.chant(caster, book, List.of(Rune.SELF, Rune.DAMAGE), Map.of(), new MagicConfig());
        helper.runAfterDelay(CastSystem.TICKS_PER_PHRASE * 2 + 5, () -> {
            helper.assertValueEqual(caster.getHealth(), 16f, "health after casting three times at once");
            finish(helper, caster);
        });
    }

    @GameTest(maxTicks = 40)
    public void hitsInterruptButOwnSpellDoesNot(GameTestHelper helper) {
        ServerPlayer hit = join(helper, new GameProfile(UUID.randomUUID(), "hit"));
        ServerPlayer calm = join(helper, new GameProfile(UUID.randomUUID(), "calm"));
        Spell hurtSelfTwice = spell(CraftMethod.TEXT, Op.SELF, 0, Op.DAMAGE, 1, Op.WAIT, 0.5, Op.DAMAGE, 1);
        for (ServerPlayer player : new ServerPlayer[]{hit, calm}) {
            VITALS.maxMana[PlayerVitals.id(player)] = VITALS.mana[PlayerVitals.id(player)] = 1000;
            PlayerCasts.cast(player, hurtSelfTwice, new MagicConfig());
        }
        helper.runAfterDelay(3, () -> hit.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 5));
        helper.runAfterDelay(20, () -> {
            helper.assertValueEqual(calm.getHealth(), 18f, "own damage should not interrupt");
            helper.assertValueInBetween(14f, hit.getHealth(), 15f, "a hit should interrupt");
            players(helper).remove(calm);
            finish(helper, hit);
        });
    }

    /** 가디언은 맞는 순간 시전자를 되받아쳐, 피해 연산을 처리하는 도중에 마법이 끊긴다. */
    @GameTest
    public void reflectedDamageInterruptsMidOp(GameTestHelper helper) {
        ServerPlayer caster = join(helper, new GameProfile(UUID.randomUUID(), "pricked"));
        caster.snapTo(helper.absoluteVec(new Vec3(1.5, 1, 1.5)), 0, 0);
        VITALS.maxMana[PlayerVitals.id(caster)] = VITALS.mana[PlayerVitals.id(caster)] = 1000;
        Mob guardian = helper.spawnWithNoFreeWill(EntityTypes.GUARDIAN, new Vec3(1.5, 2, 4.5));
        PlayerCasts.cast(caster, spell(CraftMethod.TEXT, Op.LOOK, 10, Op.DAMAGE, 1, Op.DAMAGE, 1), new MagicConfig());
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(caster.getHealth() < 20, "guardian should hit back");
            helper.assertValueEqual(guardian.getHealth(), guardian.getMaxHealth() - 1, "second damage should not happen");
            finish(helper, caster);
        });
    }

    @GameTest
    public void runningOutOfManaKillsMidSpell(GameTestHelper helper) {
        ServerPlayer caster = join(helper, new GameProfile(UUID.randomUUID(), "greedy"));
        caster.snapTo(helper.absoluteVec(new Vec3(1.5, 1, 1.5)), 0, 0);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(1.5, 1, 5.5));
        VITALS.mana[PlayerVitals.id(caster)] = 2;
        PlayerCasts.cast(caster, spell(CraftMethod.TEXT, Op.LOOK, 10, Op.DAMAGE, 1, Op.DAMAGE, 10), new MagicConfig());
        helper.runAfterDelay(2, () -> {
            helper.assertValueEqual(zombie.getHealth(), 19f, "only the paid damage should happen");
            helper.assertTrue(caster.isDeadOrDying(), "caster should die at zero mana");
            helper.assertTrue(caster.hasAttached(PlayerVitals.AGED), "clients should show the aging death");
            finish(helper, caster);
        });
    }

    @GameTest
    public void cancelStopsOnlyOwnSpells(GameTestHelper helper) {
        ServerPlayer canceled = join(helper, new GameProfile(UUID.randomUUID(), "canceled"));
        ServerPlayer other = join(helper, new GameProfile(UUID.randomUUID(), "other"));
        Spell hurtSelf = spell(CraftMethod.TEXT, Op.WAIT, 0.1, Op.SELF, 0, Op.DAMAGE, 1);
        for (ServerPlayer player : new ServerPlayer[]{canceled, other}) {
            VITALS.maxMana[PlayerVitals.id(player)] = VITALS.mana[PlayerVitals.id(player)] = 1000;
            PlayerCasts.cast(player, hurtSelf, new MagicConfig());
        }
        PlayerCasts.cancel(canceled);
        helper.runAfterDelay(6, () -> {
            helper.assertValueEqual(canceled.getHealth(), 20f, "health of the canceled caster");
            helper.assertValueEqual(other.getHealth(), 19f, "health of the other caster");
            players(helper).remove(other);
            finish(helper, canceled);
        });
    }

    @GameTest
    public void repeatStopsAtTheLimitWhereverItIsPlaced(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(1.5, 1, 5.5));
        bench.cast(Rune.compile(List.of(Rune.GAZE, Rune.DAMAGE, Rune.LIMIT, Rune.REPEAT, Rune.SELF, Rune.DAMAGE)), 1);
        bench.tick(5);
        helper.assertValueEqual(zombie.getHealth(), 8f, "health after three runs");
        helper.assertValueEqual(bench.caster.getHealth(), 16f, "runes after the repeat should run once");
        helper.assertTrue(bench.casts.spell[0] == null, "finished spell should be released");

        zombie.setHealth(20);
        bench.cast(spell(CraftMethod.TEXT, Op.LOOK, 10, Op.DAMAGE, 1, Op.REPEAT, 0, Op.LIMIT, 3, Op.LIMIT, 3), 1);
        bench.tick(20);
        helper.assertValueEqual(zombie.getHealth(), 14f, "limits should add up even after the repeat");
        finish(helper, bench.caster);
    }

    @GameTest
    public void endlessRepeatDrainsAllMana(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        bench.cast(Rune.compile(List.of(Rune.SELF, Rune.REPEAT)), 1);
        bench.tick(100);
        helper.assertValueEqual(bench.vitals.mana[0], 0.0, "mana after an endless spell");
        helper.assertTrue(bench.casts.spell[0] == null, "endless spell should end with the mana");
        finish(helper, bench.caster);
    }

    @GameTest
    public void missSkipsToTheRepeat(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(1.5, 1, 5.5));
        Spell burst = spell(CraftMethod.TEXT, Op.SHOOT, 20, Op.HIT, 0, Op.DAMAGE, 4, Op.LIMIT, 3, Op.REPEAT, 0);
        helper.setBlock(new BlockPos(1, 2, 3), Blocks.STONE);
        bench.cast(burst, 1);
        bench.tick(20);
        helper.assertValueEqual(zombie.getHealth(), 20f, "health behind the wall");
        assertClose(helper, 1000 - (1.4 + 0.1 + 0.1) * (1 + 1.2 + 1.44), bench.vitals.mana[0], "three misses should not pay for the damage");
        helper.assertTrue(bench.casts.spell[0] == null, "finished spell should be released");

        helper.setBlock(new BlockPos(1, 2, 3), Blocks.AIR);
        bench.cast(burst, 1);
        bench.tick(30);
        helper.assertValueEqual(zombie.getHealth(), 8f, "health after three hits");
        bench.cast(spell(CraftMethod.TEXT, Op.LOOK, 1, Op.HIT, 0, Op.SELF, 0, Op.DAMAGE, 1), 1);
        bench.tick(2);
        helper.assertValueEqual(bench.caster.getHealth(), 20f, "without a repeat the rest should be skipped");
        helper.assertTrue(bench.casts.spell[0] == null, "skipped spell should be released");
        finish(helper, bench.caster);
    }

    @GameTest
    public void unknownRunesFizzleUntilUnderstood(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        int chantTicks = 3 * CastSystem.TICKS_PER_PHRASE;
        bench.chant(Rune.SELF, Rune.DAMAGE, Rune.LIMIT);
        bench.tick(chantTicks);
        helper.assertValueEqual(bench.vitals.mana[0], 1000.0, "mana during the chant");
        seed(bench.caster, false);
        bench.tick(1);
        assertClose(helper, 1000 - 1.1 * (0.1 + 0.2 + 2.1 + 0.1), bench.vitals.mana[0], "mana after a failure");
        helper.assertValueEqual(bench.caster.getHealth(), 20f, "failed spell should do nothing");
        helper.assertTrue(bench.casts.spell[0] == null && !bench.caster.hasAttached(PlayerCasts.CIRCLE), "failed spell should vanish");
        helper.assertTrue(Growth.of(bench.caster).runes.isEmpty(), "a failure should not count as practice");

        bench.chant(Rune.SELF, Rune.DAMAGE, Rune.LIMIT);
        bench.tick(chantTicks);
        seed(bench.caster, true);
        bench.tick(1);
        helper.assertValueEqual(bench.caster.getHealth(), 16f, "health after a success");
        helper.assertTrue(Growth.knows(bench.caster, Rune.LIMIT), "success should teach the rune");
        helper.assertFalse(Growth.knows(bench.caster, Rune.REPEAT), "other runes should stay unknown");

        bench.chant(Rune.REPEAT);
        bench.vitals.mana[0] = 0.1;
        bench.tick(CastSystem.TICKS_PER_PHRASE);
        seed(bench.caster, false);
        bench.tick(1);
        helper.assertValueEqual(bench.vitals.mana[0], 0.0, "a failure can drain all mana");

        GameProfile profile = bench.caster.getGameProfile();
        ServerPlayer revived = players(helper).respawn(bench.caster, false, Entity.RemovalReason.KILLED);
        helper.assertTrue(Growth.knows(revived, Rune.LIMIT), "learned rune should survive death");
        players(helper).remove(revived);
        ServerPlayer rejoined = join(helper, profile);
        helper.assertTrue(Growth.knows(rejoined, Rune.LIMIT), "learned rune should survive rejoining");
        finish(helper, rejoined);
    }

    /** 다음 깨달음 판정의 결과를 정한다. */
    private static void seed(ServerPlayer player, boolean success) {
        for (long i = 1; ; i++) {
            long seed = i * 0x9E3779B97F4A7C15L;
            player.getRandom().setSeed(seed);
            if (player.getRandom().nextDouble() < CastSystem.UNKNOWN_CHANCE != success) continue;
            player.getRandom().setSeed(seed);
            return;
        }
    }

    @GameTest
    public void spentManaGrowsMaximumFasterInDanger(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(1.5, 1, 5.5));
        Spell look = spell(CraftMethod.TEXT, Op.LOOK, 10);
        bench.cast(look, 1);
        bench.tick(1);
        assertClose(helper, 1000.006, bench.vitals.maxMana[0], "max mana after a safe cast");
        bench.caster.setLastHurtByMob(bench.caster);
        helper.assertValueEqual(CastEffects.danger(bench.caster, bench.vitals, 0), 1.0, "hurting oneself is not a fight");

        bench.cast(spell(CraftMethod.TEXT, Op.LOOK, 10, Op.DAMAGE, 1), 1);
        bench.tick(1);
        helper.assertTrue(bench.caster.getLastHurtMob() == zombie, "a spell should count as an attack");
        double before = bench.vitals.maxMana[0];
        bench.cast(look, 1);
        bench.tick(1);
        assertClose(helper, before + 0.018, bench.vitals.maxMana[0], "max mana after a cast in a fight");
        bench.caster.setHealth(5);
        bench.cast(look, 1);
        bench.tick(1);
        assertClose(helper, before + 0.018 + 0.03, bench.vitals.maxMana[0], "max mana after a cast near death");

        bench.vitals.maxMana[0] = 1_000_000;
        bench.cast(look, 1);
        bench.tick(1);
        helper.assertValueEqual(bench.vitals.maxMana[0], 1_000_000.0, "max mana at the limit");
        finish(helper, bench.caster);
    }

    @GameTest
    public void practiceShortensChantsAndSurvivesDeathAndRejoin(GameTestHelper helper) {
        GameProfile profile = new GameProfile(UUID.randomUUID(), "student");
        ServerPlayer player = join(helper, profile);
        List<Rune> bolt = List.of(Rune.SHOOT, Rune.DAMAGE, Rune.DAMAGE);
        String key = key(Rune.SHOOT, Rune.DAMAGE, Rune.DAMAGE);
        helper.assertValueEqual(Growth.slots(player), 1, "slots of a beginner");
        helper.assertFalse(Growth.knows(player, Rune.REPEAT), "beginner should not know repeat");
        for (int i = 0; i < Growth.SPELL_MASTERY; i++) Growth.practice(player, bolt, key, 1);
        Growth growth = Growth.of(player);
        helper.assertValueEqual(growth.runes.get(Rune.DAMAGE), Growth.SPELL_MASTERY, "repeated runes should count once per cast");
        helper.assertValueEqual(growth.phrase(Rune.SHOOT, Map.of()), Rune.SHOOT.phrase(true), "familiar phrase");
        helper.assertValueEqual(growth.phrase(Rune.PUSH, Map.of()), Rune.PUSH.phrase(false), "unfamiliar phrase");
        helper.assertFalse(growth.isSilent(bolt, key), "runes are not familiar enough yet");
        helper.assertTrue(Growth.canRephrase(player, Rune.SHOOT) && !Growth.canRephrase(player, Rune.PUSH), "only familiar runes can be rephrased");
        for (int i = Growth.SPELL_MASTERY; i < Growth.RUNE_MASTERY; i++) Growth.practice(player, bolt, key, 1);
        helper.assertTrue(growth.isSilent(bolt, key), "mastered spell should need no chant");
        helper.assertFalse(growth.isSilent(List.of(Rune.SHOOT, Rune.DAMAGE), key(Rune.SHOOT, Rune.DAMAGE)), "changed spell should start over");
        helper.assertValueEqual(growth.phraseTicks(Rune.SHOOT), 7, "ticks of a mastered rune");
        helper.assertValueEqual(Growth.slots(player), 4, "slots after practice");
        helper.assertTrue(Growth.knows(player, Rune.REPEAT), "practice should teach repeat");

        ServerPlayer revived = players(helper).respawn(player, false, Entity.RemovalReason.KILLED);
        helper.assertTrue(Growth.of(revived).isSilent(bolt, key), "practice should survive death");
        helper.assertValueEqual(Growth.slots(revived), 4, "slots after death");
        players(helper).remove(revived);
        ServerPlayer rejoined = join(helper, profile);
        helper.assertTrue(Growth.of(rejoined).isSilent(bolt, key), "practice should survive rejoining");
        helper.assertValueEqual(Growth.slots(rejoined), 4, "slots after rejoining");
        helper.assertTrue(Growth.canRephrase(rejoined, Rune.SHOOT), "familiar runes after rejoining");
        finish(helper, rejoined);
    }

    @GameTest
    public void masteredSpellRunsWithoutChant(GameTestHelper helper) {
        ServerPlayer caster = join(helper, new GameProfile(UUID.randomUUID(), "master"));
        VITALS.maxMana[PlayerVitals.id(caster)] = VITALS.mana[PlayerVitals.id(caster)] = 1000;
        List<Rune> spell = List.of(Rune.SELF, Rune.DAMAGE);
        Growth growth = Growth.of(caster);
        for (Rune rune : spell) growth.runes.put(rune, Growth.RUNE_MASTERY);
        growth.spells.put(key(Rune.SELF, Rune.DAMAGE), Growth.SPELL_MASTERY);
        ItemStack book = new ItemStack(Items.BOOK);
        caster.setItemInHand(InteractionHand.MAIN_HAND, book);
        for (int i = 0; i < 3; i++) PlayerCasts.chant(caster, book, spell, Map.of(), new MagicConfig());
        helper.runAfterDelay(PlayerCasts.SILENT_TICKS + 2, () -> {
            helper.assertValueEqual(caster.getHealth(), 16f, "health after mashing the cast key");
            helper.assertValueEqual(caster.getAttached(PlayerCasts.CIRCLE).phrase(), 2, "circle should appear finished");
            finish(helper, caster);
        });
    }

    @GameTest
    public void invalidSpellsAreRejected(GameTestHelper helper) {
        double[] badDamage = {Double.NaN, -1, Double.POSITIVE_INFINITY};
        for (double arg : badDamage) assertRejected(helper, new byte[]{Op.DAMAGE}, new double[]{arg});
        assertRejected(helper, new byte[]{Op.LOOK}, new double[]{65});
        assertRejected(helper, new byte[]{-1}, new double[]{0});
        assertRejected(helper, new byte[]{(byte) Op.COUNT}, new double[]{0});
        assertRejected(helper, new byte[]{Op.SELF}, new double[0]);
        assertRejected(helper, new byte[Spell.MAX_LENGTH + 1], new double[Spell.MAX_LENGTH + 1]);
        helper.succeed();
    }

    @GameTest
    public void configFallsBackWhenBroken(GameTestHelper helper) throws IOException {
        Path path = Files.createTempDirectory("pangch").resolve("config.json");
        helper.assertValueEqual(MagicConfig.load(path).runeCost, 2.0, "default rune cost");
        Files.writeString(path, Files.readString(path).replace("2.0", "3.0"));
        helper.assertValueEqual(MagicConfig.load(path).runeCost, 3.0, "edited rune cost");
        for (String broken : new String[]{"{\"runeCost\": 0}", "{\"repeatGrowth\": 0.5}", "{", ""}) {
            Files.writeString(path, broken);
            MagicConfig config = MagicConfig.load(path);
            helper.assertValueEqual(config.runeCost, 2.0, "rune cost for " + broken);
            helper.assertValueEqual(config.repeatGrowth, 1.2, "growth for " + broken);
            helper.assertValueEqual(Files.readString(path), broken, "broken file must be kept");
        }
        Files.delete(path);
        Files.delete(path.getParent());
        helper.succeed();
    }

    private static String key(Rune... runes) {
        return Growth.key(List.of(runes), Rune.compile(List.of(runes)));
    }

    /** 연산과 인자를 번갈아 적는다. */
    static Spell spell(CraftMethod method, double... opsAndArgs) {
        byte[] ops = new byte[opsAndArgs.length / 2];
        double[] args = new double[ops.length];
        for (int i = 0; i < ops.length; i++) {
            ops[i] = (byte) opsAndArgs[i * 2];
            args[i] = opsAndArgs[i * 2 + 1];
        }
        return new Spell(method, ops, args);
    }

    private static void assertRejected(GameTestHelper helper, byte[] ops, double[] args) {
        try {
            new Spell(CraftMethod.TEXT, ops, args);
        } catch (IllegalArgumentException expected) {
            return;
        }
        helper.fail("invalid spell was accepted");
    }

    static void assertClose(GameTestHelper helper, double expected, double actual, String what) {
        helper.assertValueInBetween(expected - 1e-6, actual, expected + 1e-6, what);
    }

    static void finish(GameTestHelper helper, ServerPlayer player) {
        players(helper).remove(player);
        helper.succeed();
    }
}
