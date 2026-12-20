package pangch.pangchMagicMod.vitals;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSource;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import pangch.pangchMagicMod.spell.Growth;

import java.util.UUID;

import static pangch.pangchMagicMod.TestPlayers.join;
import static pangch.pangchMagicMod.TestPlayers.load;
import static pangch.pangchMagicMod.TestPlayers.players;
import static pangch.pangchMagicMod.vitals.PlayerVitals.VITALS;

public class VitalsGameTest {

    @GameTest
    public void systemRegeneratesUntilDepletedOrFull(GameTestHelper helper) {
        Vitals v = new Vitals();
        int id = add(v);
        v.mana[id] = 10;
        v.manaRegen[id] = 20;
        VitalsSystem.tick(v);
        helper.assertValueEqual(v.mana[id], 11.0, "mana after one tick");

        VitalsSystem.weaken(v, id);
        for (int i = 0; i < VitalsSystem.WEAK_TICKS; i++) VitalsSystem.tick(v);
        helper.assertValueEqual(v.mana[id], 50.0, "mana while weakened");
        VitalsSystem.tick(v);
        helper.assertValueEqual(v.mana[id], 51.0, "mana after weakness ends");

        v.maxMana[id] = 1_000_000;
        v.mana[id] = 900_000;
        v.manaRegen[id] = 0.1;
        for (int i = 0; i < 200; i++) VitalsSystem.tick(v);
        helper.assertValueInBetween(900_000.99, v.mana[id], 900_001.01, "small regen on large mana");

        v.mana[id] = 0;
        VitalsSystem.tick(v);
        helper.assertTrue(VitalsSystem.isDepleted(v, id), "depleted mana must not regenerate");

        for (int expected = 1; expected < 40; expected++) helper.assertValueEqual(add(v), expected, "new id");
        v.release(7);
        helper.assertValueEqual(v.allocate(), 7, "released id");
        helper.succeed();
    }

    @GameTest
    public void meditationSpeedsRegenAndTeachesLessOverTime(GameTestHelper helper) {
        Vitals v = new Vitals();
        int id = add(v);
        v.maxMana[id] = 1_000_000;
        v.mana[id] = v.life[id] = 10;
        v.manaRegen[id] = 1;
        v.meditating[id] = true;
        VitalsSystem.tick(v);
        helper.assertValueInBetween(10.149, v.mana[id], 10.151, "mana after one tick of meditation");
        helper.assertValueInBetween(10.049, v.life[id], 10.051, "life after one tick of meditation");
        for (int i = 1; i < VitalsSystem.MAX_FOCUS_TICKS; i++) VitalsSystem.tick(v);
        double learned = v.manaRegen[id] - 1;
        helper.assertValueInBetween(0.97 * VitalsSystem.MANA_REGEN_GROWTH, learned, VitalsSystem.MANA_REGEN_GROWTH, "regen learned without rest");

        v.meditating[id] = false;
        VitalsSystem.tick(v);
        v.meditating[id] = true;
        for (int i = 0; i < VitalsSystem.FOCUS_TICKS; i++) VitalsSystem.tick(v);
        helper.assertTrue(v.manaRegen[id] - 1 - learned < learned * 0.05, "starting again without rest should not help");
        v.meditating[id] = false;
        for (int i = 0; i < VitalsSystem.MAX_FOCUS_TICKS; i++) VitalsSystem.tick(v);
        helper.assertValueEqual(v.focusTicks[id], 0, "focus after a long rest");
        helper.succeed();
    }

    @GameTest
    public void rolledMaximumsAreExponential(GameTestHelper helper) {
        RandomSource random = RandomSource.create(0);
        int below1000 = 0;
        for (int i = 0; i < 10_000; i++) {
            VitalsData data = VitalsData.roll(random);
            helper.assertValueInBetween(1.0, data.maxMana(), 1_000_000.0, "max mana");
            helper.assertValueInBetween(1.0, data.maxLife(), 1_000_000.0, "max life");
            if (data.maxMana() < 1000) below1000++;
        }
        helper.assertValueInBetween(4_800, below1000, 5_200, "rolls below 1000");
        helper.succeed();
    }

    @GameTest
    public void depletionKillsThroughTotemAndWeakensRespawn(GameTestHelper helper) {
        ServerPlayer player = join(helper, new GameProfile(UUID.randomUUID(), "depleted"));
        int id = PlayerVitals.id(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        VITALS.mana[id] = 0;
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(player.isDeadOrDying(), "player should die at zero mana");
            helper.assertTrue(player.getLastDamageSource().is(PlayerVitals.AGING), "death should be caused by aging");
            ServerPlayer revived = players(helper).respawn(player, false, Entity.RemovalReason.KILLED);
            helper.assertValueEqual(PlayerVitals.id(revived), id, "id after respawn");
            helper.assertValueEqual(VITALS.mana[id], VITALS.maxMana[id] / 2, "mana after respawn");
            helper.assertValueEqual(VITALS.life[id], VITALS.maxLife[id] / 2, "life after respawn");
            players(helper).remove(revived);
            helper.succeed();
        });
    }

    @GameTest
    public void vitalsSurviveRejoin(GameTestHelper helper) {
        GameProfile profile = new GameProfile(UUID.randomUUID(), "rejoining");
        ServerPlayer player = join(helper, profile);
        int id = PlayerVitals.id(player);
        VITALS.mana[id] = 0.5;
        VITALS.weakTicks[id] = 123;
        VITALS.focusTicks[id] = 456;
        double maxMana = VITALS.maxMana[id];
        double maxLife = VITALS.maxLife[id];
        players(helper).saveAll();
        helper.assertValueEqual(load(helper, profile).getAttached(PlayerVitals.SAVED).mana(), 0.5, "autosaved mana");

        VITALS.mana[id] = 0.25;
        players(helper).remove(player);
        helper.assertValueEqual(PlayerVitals.id(player), -1, "id after leaving");

        ServerPlayer rejoined = join(helper, profile);
        int newId = PlayerVitals.id(rejoined);
        helper.assertValueEqual(VITALS.mana[newId], 0.25, "mana after rejoin");
        helper.assertValueEqual(VITALS.weakTicks[newId], 123, "weakness after rejoin");
        helper.assertValueEqual(VITALS.focusTicks[newId], 456, "focus after rejoin");
        helper.assertValueEqual(VITALS.maxMana[newId], maxMana, "max mana after rejoin");
        helper.assertValueEqual(VITALS.maxLife[newId], maxLife, "max life after rejoin");
        players(helper).remove(rejoined);
        helper.succeed();
    }

    @GameTest
    public void regenerationEffectHealsLife(GameTestHelper helper) {
        ServerPlayer player = join(helper, new GameProfile(UUID.randomUUID(), "healing"));
        int id = PlayerVitals.id(player);
        VITALS.maxLife[id] = 100;
        VITALS.life[id] = 10;
        helper.runAfterDelay(3, () -> {
            helper.assertValueEqual(VITALS.life[id], 10.0, "life without rest");
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100));
            helper.runAfterDelay(3, () -> {
                helper.assertTrue(VITALS.life[id] > 10, "regeneration should heal life");
                players(helper).remove(player);
                helper.succeed();
            });
        });
    }

    @GameTest
    public void creativePlayerSurvivesDepletion(GameTestHelper helper) {
        ServerPlayer player = join(helper, new GameProfile(UUID.randomUUID(), "creative"));
        player.setGameMode(GameType.CREATIVE);
        int id = PlayerVitals.id(player);
        VITALS.mana[id] = 0;
        helper.runAfterDelay(2, () -> {
            helper.assertFalse(player.isDeadOrDying(), "creative player should survive");
            helper.assertValueEqual(VITALS.mana[id], VITALS.maxMana[id], "creative mana");
            players(helper).remove(player);
            helper.succeed();
        });
    }

    @GameTest
    public void seeCommandNeedsCheats(GameTestHelper helper) {
        ServerPlayer player = join(helper, new GameProfile(UUID.randomUUID(), "viewer"));
        VITALS.mana[PlayerVitals.id(player)] = 0.5;
        helper.assertFalse(run(helper, player, LevelBasedPermissionSet.ALL, "pangch see").contains("0.5"), "mana shown without cheats");
        helper.assertTrue(run(helper, player, LevelBasedPermissionSet.GAMEMASTER, "pangch see").contains("0.5"), "mana not shown with cheats");
        players(helper).remove(player);
        helper.succeed();
    }

    @GameTest
    public void setCommandChangesVitals(GameTestHelper helper) {
        ServerPlayer player = join(helper, new GameProfile(UUID.randomUUID(), "setter"));
        int id = PlayerVitals.id(player);
        run(helper, player, LevelBasedPermissionSet.ALL, "pangch set max_mana 7");
        helper.assertTrue(VITALS.maxMana[id] != 7, "set without cheats");

        for (String command : new String[]{"max_mana 100", "mana 500", "mana_regen 2", "max_life 200", "life 50", "life_regen 20"}) {
            run(helper, player, LevelBasedPermissionSet.GAMEMASTER, "pangch set " + command);
        }
        helper.assertValueEqual(VITALS.maxMana[id], 100.0, "max mana");
        helper.assertValueEqual(VITALS.mana[id], 100.0, "mana is capped at the maximum");
        helper.assertValueEqual(VITALS.manaRegen[id], 2.0, "mana regen");
        helper.assertValueEqual(VITALS.maxLife[id], 200.0, "max life");
        helper.assertValueEqual(VITALS.life[id], 50.0, "life");
        run(helper, player, LevelBasedPermissionSet.GAMEMASTER, "pangch set max_mana 0");
        helper.assertValueEqual(VITALS.maxMana[id], 100.0, "max mana below the minimum");

        helper.runAfterDelay(3, () -> {
            helper.assertTrue(VITALS.life[id] > 50, "life regen should heal without rest");
            players(helper).remove(player);
            ServerPlayer rejoined = join(helper, player.getGameProfile());
            helper.assertValueEqual(VITALS.baseLifeRegen[PlayerVitals.id(rejoined)], 20.0, "life regen after rejoin");
            players(helper).remove(rejoined);
            helper.succeed();
        });
    }

    @GameTest
    public void commandsTargetOtherPlayers(GameTestHelper helper) {
        ServerPlayer admin = join(helper, new GameProfile(UUID.randomUUID(), "admin"));
        ServerPlayer target = join(helper, new GameProfile(UUID.randomUUID(), "target"));
        VITALS.mana[PlayerVitals.id(admin)] = 0.5;
        double adminMax = VITALS.maxMana[PlayerVitals.id(admin)];

        run(helper, admin, LevelBasedPermissionSet.GAMEMASTER, "pangch set max_mana 100 target");
        helper.assertValueEqual(VITALS.maxMana[PlayerVitals.id(target)], 100.0, "max mana of the target");
        helper.assertValueEqual(VITALS.maxMana[PlayerVitals.id(admin)], adminMax, "max mana of the admin");
        helper.assertFalse(run(helper, admin, LevelBasedPermissionSet.GAMEMASTER, "pangch see target").contains("0.5"), "admin shown instead of the target");

        run(helper, admin, LevelBasedPermissionSet.GAMEMASTER, "pangch set level 5 target");
        helper.assertValueEqual(Growth.slots(target), 6, "slots at level 5");
        helper.assertTrue(run(helper, admin, LevelBasedPermissionSet.GAMEMASTER, "pangch see target").contains("5.0"), "level of the target");
        helper.assertValueEqual(Growth.slots(admin), 1, "slots of the admin");
        run(helper, admin, LevelBasedPermissionSet.GAMEMASTER, "pangch set level 0 target");
        helper.assertValueEqual(Growth.slots(target), 1, "slots after lowering the level");

        players(helper).remove(admin);
        players(helper).remove(target);
        helper.succeed();
    }

    private static String run(GameTestHelper helper, ServerPlayer player, PermissionSet permissions, String command) {
        StringBuilder output = new StringBuilder();
        CommandSource capture = new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                output.append(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        helper.getLevel().getServer().getCommands().performPrefixedCommand(
                player.createCommandSourceStack().withSource(capture).withPermission(permissions), command);
        return output.toString();
    }

    private static int add(Vitals v) {
        int id = v.allocate();
        v.maxMana[id] = v.mana[id] = v.maxLife[id] = v.life[id] = 100;
        return id;
    }
}
