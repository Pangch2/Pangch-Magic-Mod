package pangch.pangchMagicMod.spell;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import pangch.pangchMagicMod.spell.CastGameTest.Bench;

import java.util.UUID;

import static pangch.pangchMagicMod.TestPlayers.join;
import static pangch.pangchMagicMod.spell.CastGameTest.finish;
import static pangch.pangchMagicMod.spell.CastGameTest.spell;

/** 생물에 쌓인 온도, 물기, 전기가 서로 반응하는지 확인한다. */
public class ReactionGameTest {

    private static final Conditions CONDITIONS = PlayerCasts.CONDITIONS;

    /** 햇빛에 타지 않게 헬멧 대신 돌을 씌운다. */
    private static Zombie zombie(GameTestHelper helper, double x, double z) {
        Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(x, 1, z));
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.STONE));
        return zombie;
    }

    private static void hit(Bench bench, Element element, double damage) {
        bench.cast(spell(CraftMethod.TEXT, Op.ELEMENT, element.ordinal(), Op.LOOK, 20, Op.DAMAGE, damage), 1);
        bench.tick(1);
    }

    private static void soak(Zombie zombie) {
        CONDITIONS.wet[CONDITIONS.of(zombie)] = ReactionSystem.LIMIT;
    }

    @GameTest
    public void coldSlowsThenFreezesAndWaterSpeedsItUp(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        Zombie zombie = zombie(helper, 1.5, 4.5);
        hit(bench, Element.ICE, 4);
        helper.assertTrue(zombie.hasEffect(MobEffects.SLOWNESS) && !zombie.hasEffect(Afflictions.FROZEN), "weak cold should only slow");
        hit(bench, Element.ICE, 4);
        helper.assertTrue(zombie.hasEffect(Afflictions.FROZEN), "more cold should freeze");
        zombie.discard();

        Zombie wet = zombie(helper, 1.5, 4.5);
        soak(wet);
        hit(bench, Element.ICE, 4);
        helper.assertTrue(wet.hasEffect(Afflictions.FROZEN), "a wet body should freeze at once");
        wet.discard();

        Zombie warm = zombie(helper, 1.5, 4.5);
        warm.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
        warm.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.LEATHER_LEGGINGS));
        warm.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
        hit(bench, Element.ICE, 4);
        hit(bench, Element.ICE, 4);
        helper.assertFalse(warm.hasEffect(Afflictions.FROZEN), "leather should keep the cold out");
        finish(helper, bench.caster);
    }

    @GameTest
    public void frozenBodiesShatterOrMelt(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        Zombie zombie = zombie(helper, 1.5, 4.5);
        zombie.addEffect(new MobEffectInstance(Afflictions.FROZEN, 100));
        hit(bench, Element.MANA, 2);
        helper.assertTrue(zombie.hasEffect(Afflictions.FROZEN), "a light hit should not break the ice");
        float before = zombie.getHealth();
        hit(bench, Element.MANA, 7);
        helper.assertTrue(Math.abs(before - zombie.getHealth() - 14) < 0.01 && !zombie.hasEffect(Afflictions.FROZEN), "a strong hit should shatter: " + zombie.getHealth());

        zombie.setHealth(20);
        zombie.addEffect(new MobEffectInstance(Afflictions.FROZEN, 100));
        hit(bench, Element.FIRE, 7);
        helper.assertTrue(zombie.getHealth() > 12 && !zombie.hasEffect(Afflictions.FROZEN), "fire should melt without shattering");
        helper.assertFalse(zombie.isOnFire() && CONDITIONS.wet[CONDITIONS.of(zombie)] > 0, "a melted body should dry before it burns");
        finish(helper, bench.caster);
    }

    @GameTest
    public void waterPutsOutFireAndCarriesLightning(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        Zombie zombie = zombie(helper, 1.5, 4.5), near = zombie(helper, 3.5, 4.5), dry = zombie(helper, 1.5, 6.2);
        hit(bench, Element.FIRE, 4);
        helper.assertTrue(zombie.isOnFire(), "a dry body should burn");
        zombie.clearFire();
        soak(zombie);
        hit(bench, Element.FIRE, 3);
        helper.assertTrue(!zombie.isOnFire() && CONDITIONS.wet[CONDITIONS.of(zombie)] < 20, "a wet body should dry instead of burning");

        zombie.setHealth(20);
        CONDITIONS.remove(CONDITIONS.of(zombie));
        hit(bench, Element.LIGHTNING, 4);
        float alone = 20 - zombie.getHealth();
        helper.assertValueEqual(near.getHealth(), 20f, "dry bodies should not carry lightning");
        zombie.setHealth(20);
        soak(zombie);
        soak(near);
        hit(bench, Element.LIGHTNING, 4);
        helper.assertTrue(20 - zombie.getHealth() > alone * 1.3, "lightning should hurt a wet body more");
        helper.assertTrue(near.getHealth() < 20, "lightning should jump to a wet body");
        helper.assertValueEqual(dry.getHealth(), 20f, "lightning should not jump to a dry body");
        helper.assertTrue(zombie.hasEffect(Afflictions.STUNNED), "enough charge should stun");

        // 시전자도 젖어 있으면 함께 감전된다.
        bench.caster.snapTo(zombie.position().add(0, 0, -2), 0, 0);
        CONDITIONS.wet[CONDITIONS.of(bench.caster)] = ReactionSystem.LIMIT;
        zombie.setHealth(20);
        soak(zombie);
        hit(bench, Element.LIGHTNING, 4);
        helper.assertTrue(bench.caster.getHealth() < 20, "a wet caster should be shocked too");
        finish(helper, bench.caster);
    }

    @GameTest
    public void metalDrawsLightning(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        Zombie plain = zombie(helper, 1.5, 4.5), knight = zombie(helper, 3, 4.5);
        hit(bench, Element.LIGHTNING, 4);
        helper.assertValueEqual(knight.getHealth(), 20f, "a plain body should not carry lightning");
        knight.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        plain.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        hit(bench, Element.LIGHTNING, 4);
        helper.assertTrue(knight.getHealth() < 20, "lightning should jump between metal");
        finish(helper, bench.caster);
    }

    @GameTest
    public void fireSpreadsThroughWindAndVines(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        Zombie zombie = zombie(helper, 1.5, 4.5), behind = zombie(helper, 1.5, 6.5), aside = zombie(helper, 4, 3.5);
        zombie.igniteForSeconds(3);
        hit(bench, Element.WIND, 1);
        helper.assertTrue(behind.isOnFire() && !aside.isOnFire(), "wind should carry fire downwind only");

        zombie.clearFire();
        behind.clearFire();
        zombie.addEffect(new MobEffectInstance(Afflictions.ROOTED, 200));
        behind.addEffect(new MobEffectInstance(Afflictions.ROOTED, 200));
        hit(bench, Element.FIRE, 5);
        helper.assertTrue(zombie.isOnFire() && !zombie.hasEffect(Afflictions.ROOTED), "burning should free a rooted body");
        helper.assertTrue(behind.isOnFire() && !behind.hasEffect(Afflictions.ROOTED), "burning vines should spread");

        // 같은 편끼리 해칠 수 없는 팀이면 덩굴의 불도 옮지 않는다.
        ServerPlayer friend = join(helper, new GameProfile(UUID.randomUUID(), "friend"));
        friend.snapTo(helper.absoluteVec(new Vec3(3, 1, 4.5)), 0, 0);
        Scoreboard scoreboard = helper.getLevel().getScoreboard();
        PlayerTeam team = scoreboard.addPlayerTeam("reaction_test");
        team.setAllowFriendlyFire(false);
        scoreboard.addPlayerToTeam(friend.getScoreboardName(), team);
        scoreboard.addPlayerToTeam(bench.caster.getScoreboardName(), team);
        friend.addEffect(new MobEffectInstance(Afflictions.ROOTED, 200));
        zombie.addEffect(new MobEffectInstance(Afflictions.ROOTED, 200));
        zombie.setHealth(20);
        hit(bench, Element.FIRE, 5);
        boolean safe = !zombie.hasEffect(Afflictions.ROOTED) && friend.hasEffect(Afflictions.ROOTED) && !friend.isOnFire();
        scoreboard.removePlayerTeam(team);
        helper.assertTrue(safe, "burning vines should not hurt a teammate");
        finish(helper, friend);
        finish(helper, bench.caster);
    }
}
