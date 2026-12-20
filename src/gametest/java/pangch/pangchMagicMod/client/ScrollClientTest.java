package pangch.pangchMagicMod.client;

import net.fabricmc.fabric.api.client.creativetab.v1.FabricCreativeModeInventoryScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.SwingAnimationType;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import pangch.pangchMagicMod.MagicConfig;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.craft.ScrollItem;
import pangch.pangchMagicMod.spell.BarrierSystem;
import pangch.pangchMagicMod.spell.CastCircle;
import pangch.pangchMagicMod.spell.CraftMethod;
import pangch.pangchMagicMod.spell.EffectPayload;
import pangch.pangchMagicMod.spell.Element;
import pangch.pangchMagicMod.spell.Magic;
import pangch.pangchMagicMod.spell.Op;
import pangch.pangchMagicMod.spell.PlayerCasts;
import pangch.pangchMagicMod.spell.Spell;
import pangch.pangchMagicMod.spell.TestCasts;
import pangch.pangchMagicMod.spell.Veil;
import pangch.pangchMagicMod.spell.Weapon;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 크리에이티브 탭의 스크롤을 실제로 읽어 마법을 쓴다. 이펙트는 스크린샷으로 남긴다. */
public class ScrollClientTest implements FabricClientGameTest {

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext testContext) {
        context = testContext;
        context.runOnClient(client -> client.getLanguageManager().setSelected("ko_kr"));
        context.runOnClient(client -> client.reloadResourcePacks());
        try (TestSingleplayerContext opened = context.worldBuilder().create()) {
            world = opened;
            command("gamerule send_command_feedback false");
            command("gamerule show_advancement_messages false");
            command("gamemode creative @a");
            command("gamerule advance_time false");
            command("time set noon");
            world.getConnection().waitForClientboundPackets();
            context.waitTicks(5);
            showTab();
            reset();

            // 읽는 동안과 날아가는 순간, 부딪힌 순간
            read(Magic.RUBY_DREAM);
            context.waitTicks(12);
            shot("read-ruby-dream");
            fired();
            context.waitTicks(3);
            shot("ruby-dream-flight");
            context.waitTicks(8);
            shot("ruby-dream-burst");

            showShapes();
            wield();
            showReactions();
            terrain();
            updraft();
            behind(Magic.IRON_MAIDEN, 5);
            behind(Magic.FLAME_WAVE, 8);
            behind(Magic.INFERNO_PILLAR_FOCUS, 6);
            behind(Magic.ALL_THAT_BLAZE, 20);
            behind(Magic.RED_RAIN, 30);
            behind(Magic.TREMOUR, 5);
            behind(Magic.FROST_ORB, 10);
            behind(Magic.WINTER_IS_COMING, 30);
            behind(Magic.HALL_OF_MIRRORS, 30);
            read(Magic.ICE_BOLT);
            context.waitTicks(10);
            shot("mirrors-chant");
            fired();
            context.waitTicks(3);
            shot("mirrors-cast");
            behind(Magic.FROST_TWIN, 30);
            behind(Magic.GANBARE_OTOSAN, 10);
            behind(Magic.ELECTRIC_BARRAGE, 3);
            behind(Magic.INAZUMA_NO_KAMI, 25);
            behind(Magic.LIGHTNING_LANCE, 10);
            behind(Magic.DANSEI_HUNTING, 3);
            behind(Magic.WINDFURY, 5);
            behind(Magic.FOOLISH_DESERT_FOX, 6);
            behind(Magic.CRYSTAL_ROOM, 10);
            if (context.computeOnClient(client -> client.player.getAttached(BarrierSystem.VEILS) == null)) throw new AssertionError("barrier is not synced");
            behind(Magic.STILL_SNOW_WHITE, 10);
            context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
            context.waitTicks(2);
            shot("shield-from-front");
            behind(Magic.MIRROR_WALL_FLASH_BLOCK, 10);
            behind(Magic.SONG_OF_CURIE, 30);
            behind(Magic.SUPERNOVA, 46);

            firstPerson(Magic.CONE_FROST, 20);
            firstPerson(Magic.FREEZING_CHAIN, 20);
            firstPerson(Magic.LIVING_ROOT, 20);
            firstPerson(Magic.JACKS_BUBBLE_PEA, 35);
            firstPerson(Magic.ONE_CASSIA_TREE, 25);
            firstPerson(Magic.BRICK_HOUSE, 25);
            firstPerson(Magic.OVER_THE_RAINBOW, 25);
            firstPerson(Magic.MANA_BLADE_WIND, 4);
            firstPerson(Magic.REVENDA, 2);
            firstPerson(Magic.SHIRO_DENSHA, 2);
            firstPerson(Magic.LIGHTNING_LANCE, 10);
            firstPerson(Magic.HEART_OF_ISKRA, 25);
            firstPerson(Magic.STILL_SNOW_WHITE, 10);
            firstPerson(Magic.CRYSTAL_ROOM, 10);
            firstPerson(Magic.EYE_IN_THE_SKY, 20);
        }
    }

    private void showTab() {
        context.setScreen(() -> new CreativeModeInventoryScreen(Minecraft.getInstance().player,
                Minecraft.getInstance().player.connection.enabledFeatures(), false));
        context.waitTicks(2);
        // 모드의 탭은 다음 쪽에 있어 누르는 대신 바로 고른다.
        context.runOnClient(client -> {
            CreativeModeTab tab = BuiltInRegistries.CREATIVE_MODE_TAB.getValue(PangchMagicMod.id("main"));
            if (!((FabricCreativeModeInventoryScreen) client.gui.screen()).setSelectedTab(tab)) throw new AssertionError("tab is not selectable");
            if (tab.getDisplayItems().size() != Magic.values().length + 3) throw new AssertionError("tab shows " + tab.getDisplayItems().size());
        });
        context.waitTicks(2);
        // 첫 줄 끝의 스크롤 위에 올려 설명을 본다.
        double[] cursor = context.computeOnClient(client -> {
            double scale = (double) client.getWindow().getScreenWidth() / client.getWindow().getGuiScaledWidth();
            return new double[]{(client.getWindow().getGuiScaledWidth() / 2 - 8) * scale, (client.getWindow().getGuiScaledHeight() / 2 - 42) * scale};
        });
        context.getInput().setCursorPos(cursor[0], cursor[1]);
        context.waitTicks(2);
        shot("creative-tab");
        context.setScreen(() -> null);
        context.waitTicks(2);
    }

    /** 라이트닝 렌스를 쥐고 찌른 뒤 던진다. 칼날과 구는 손에 든 모습만 본다. */
    private void wield() {
        reset();
        command("tp @a 0 -60 3 0 8");
        read(Magic.LIGHTNING_LANCE);
        fired();
        context.waitTicks(5);
        shot("wield-lance");
        context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
        context.waitTicks(2);
        shot("wield-lance-first-person");
        context.getInput().pressKey(options -> options.keyAttack);
        context.waitTicks(4);
        shot("wield-lance-thrust");
        context.waitTicks(4);
        float thrust = 1000 - huskHealth();
        if (thrust < 10) throw new AssertionError("the thrust dealt " + thrust);
        context.getInput().pressKey(PangchMagicModClient.CAST);
        context.waitTicks(10);
        if (1000 - huskHealth() < thrust * 1.5) throw new AssertionError("the thrown lance dealt " + (1000 - huskHealth() - thrust));
        if (context.computeOnClient(client -> client.player.getAttached(Weapon.HELD) != null)) throw new AssertionError("the lance should leave the hand");

        Weapon[] weapons = {new Weapon(Element.FIRE, 0.6f, 2.4f, 0.1f, 0.8f), new Weapon(Element.ICE, 1, 1, 1, 0)};
        for (Weapon weapon : weapons) {
            for (CameraType camera : List.of(CameraType.THIRD_PERSON_BACK, CameraType.FIRST_PERSON)) {
                world.getServer().runOnServer(server -> player().setAttached(Weapon.HELD, weapon));
                context.runOnClient(client -> client.options.setCameraType(camera));
                context.waitTicks(3);
                shot("wield-" + weapon.element().name().toLowerCase(Locale.ROOT) + (camera.isFirstPerson() ? "-first-person" : ""));
            }
        }
        world.getServer().runOnServer(server -> player().swing(InteractionHand.MAIN_HAND, new SwingAnimation(SwingAnimationType.WHACK, 20), true));
        context.waitTicks(8);
        shot("wield-swing");
        world.getServer().runOnServer(server -> player().removeAttached(Weapon.HELD));
    }

    /** 마법끼리, 생물과 부딪혀 생기는 이펙트와 모양을 바꾼 막 */
    private void showReactions() {
        reset();
        command("tp @a 0 -60 0 180 8");
        world.getConnection().waitForClientboundPackets();
        context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
        byte[] kinds = {EffectPayload.STEAM, EffectPayload.CLASH, EffectPayload.SHATTER, EffectPayload.ARC, EffectPayload.DRIP, EffectPayload.AURA, EffectPayload.AURA, EffectPayload.AURA};
        Element[] elements = {Element.FIRE, Element.MANA, Element.ICE, Element.LIGHTNING, Element.MANA, Element.FIRE, Element.ICE, Element.LIGHTNING};
        context.runOnClient(client -> {
            for (int i = 0; i < kinds.length; i++) {
                Vec3 at = new Vec3(-7 + 2 * i, -58.5, -8);
                OpEffects.play(client.level, new EffectPayload(kinds[i], elements[i], -1, kinds[i] == EffectPayload.STEAM ? 10 : 1, at.add(0, 1.5, 0), at), Vec3.ZERO);
            }
        });
        context.waitTicks(4);
        shot("reactions");

        // 왼쪽부터 온전한 벽, 많이 닳은 벽, 넓고 낮은 벽, 좁은 벽
        world.getServer().runOnServer(server -> player().setAttached(BarrierSystem.VEILS, List.of(
                new Veil(Op.WALL, 1.5f, 4, 1, new Vec3(-6, -58.3, -8), new Vec3(0, 0, 1)),
                new Veil(Op.WALL, 1.5f, 4, 0.1f, new Vec3(-2.5, -58.3, -8), new Vec3(0, 0, 1)),
                new Veil(Op.WALL, 2.2f, 2.8f, 1, new Vec3(1.7, -58.9, -8), new Vec3(0, 0, 1)),
                new Veil(Op.WALL, 0.6f, 5, 1, new Vec3(5.5, -57.8, -8), new Vec3(0, 0, 1)))));
        context.waitTicks(20);
        shot("barrier-shapes");
        world.getServer().runOnServer(server -> player().removeAttached(BarrierSystem.VEILS));
    }

    /** 수면을 얼리고, 감전시키고, 풀밭에 붙인 불을 바람으로 옮긴다. */
    private void terrain() {
        reset();
        command("kill @e[type=!player]");
        command("fill -5 -61 3 5 -61 11 water");
        command("summon cow -3 -61 9 {NoAI:1b,Health:500f,attributes:[{id:'max_health',base:500}]}");
        command("summon cow 3 -61 5 {NoAI:1b,Health:500f,attributes:[{id:'max_health',base:500}]}");
        command("tp @a 0 -60 0 0 25");
        world.getConnection().waitForClientboundPackets();
        context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
        cast(Op.ELEMENT, Element.LIGHTNING.ordinal(), Op.SHOOT, 20, Op.DAMAGE, 10);
        context.waitTicks(9);
        shot("terrain-current");
        context.waitTicks(20);
        cast(Op.ELEMENT, Element.ICE.ordinal(), Op.SHOOT, 20, Op.DAMAGE, 16);
        context.waitTicks(20);
        shot("terrain-ice");
        if (count(Blocks.FROSTED_ICE) < 5) throw new AssertionError("the water did not freeze");

        reset();
        command("kill @e[type=!player]");
        command("fill -5 -60 3 5 -60 12 short_grass");
        command("tp @a 0 -60 0 0 20");
        world.getConnection().waitForClientboundPackets();
        context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
        cast(Op.ELEMENT, Element.FIRE.ordinal(), Op.LOOK, 20, Op.AREA, 1.5);
        context.waitTicks(12);
        shot("terrain-fire");
        int fires = count(Blocks.FIRE);
        cast(Op.ELEMENT, Element.WIND.ordinal(), Op.LOOK, 20, Op.AREA, 2.5);
        context.waitTicks(12);
        shot("terrain-wind");
        if (fires == 0 || count(Blocks.FIRE) <= fires) throw new AssertionError("wind did not carry the fire: " + fires + " then " + count(Blocks.FIRE));
    }

    private int count(Block block) {
        return world.getServer().computeOnServer(server -> {
            int count = 0;
            for (BlockPos pos : BlockPos.betweenClosed(-8, -62, 0, 8, -58, 16)) if (player().level().getBlockState(pos).is(block)) count++;
            return count;
        });
    }

    private void cast(double... opsAndArgs) {
        byte[] ops = new byte[opsAndArgs.length / 2];
        double[] args = new double[ops.length];
        for (int i = 0; i < ops.length; i++) {
            ops[i] = (byte) opsAndArgs[i * 2];
            args[i] = opsAndArgs[i * 2 + 1];
        }
        world.getServer().runOnServer(server -> PlayerCasts.cast(player(), new Spell(CraftMethod.TEXT, ops, args), new MagicConfig()));
    }

    /** 겉날개로 떨어지다가 넓은 불 위에서 떠오른다. */
    private void updraft() {
        reset();
        command("item replace entity @a armor.chest with elytra");
        command("tp @a 0 -44 0 0 0");
        world.getConnection().waitForClientboundPackets();
        context.waitTicks(3);
        context.getInput().holdKeyFor(options -> options.keyJump, 2);
        context.waitTicks(2);
        if (!context.computeOnClient(client -> client.player.isFallFlying())) throw new AssertionError("the player is not gliding");
        context.runOnClient(client -> {
            Vec3 under = new Vec3(client.player.getX(), -60, client.player.getZ());
            OpEffects.play(client.level, new EffectPayload(EffectPayload.UPDRAFT, Element.FIRE, -1, 14, under, under.add(0, 40, 0)), Vec3.ZERO);
        });
        double before = context.computeOnClient(client -> client.player.getY());
        context.waitTicks(15);
        shot("updraft");
        double after = context.computeOnClient(client -> client.player.getY());
        if (after < before + 3) throw new AssertionError("the updraft moved the player from " + before + " to " + after);
        command("item replace entity @a armor.chest with air");
    }

    private float huskHealth() {
        return world.getServer().computeOnServer(server -> player().level().getEntitiesOfClass(Husk.class, player().getBoundingBox().inflate(16)).getFirst().getHealth());
    }

    /** 계열마다 날아가는 덩어리와 터진 조각, 빛줄기, 창, 부푸는 구를 한 줄씩 늘어놓는다. */
    private void showShapes() {
        reset();
        // 때릴 상대가 없는 뒤쪽을 본다.
        command("tp @a 0 -60 0 180 8");
        world.getConnection().waitForClientboundPackets();
        context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
        context.runOnClient(client -> {
            for (Element element : Element.values()) {
                Vec3 at = new Vec3(-5.75 + 2.5 * element.ordinal(), -56.5, -8);
                OpEffects.play(client.level, new EffectPayload(Op.GROW, element, -1, 0.5f, at, at.add(0, 0.9, 0)), Vec3.ZERO);
                OpEffects.play(client.level, new EffectPayload(Op.RAY, element, -1, 1, at.add(-0.8, -1.2, 0), at.add(0.8, -1.2, 0)), Vec3.ZERO);
                OpEffects.play(client.level, new EffectPayload(Op.HOLD, element, -1, 1, at.add(-0.8, -1.7, 0), at.add(0.8, -1.7, 0)), Vec3.ZERO);
            }
        });
        context.waitTicks(3);
        context.runOnClient(client -> {
            for (Element element : Element.values()) {
                Vec3 at = new Vec3(-4 + 1.8 * element.ordinal(), -58.9, -5);
                OpEffects.play(client.level, new EffectPayload(Op.SHOOT, element, -1, 2, at, at.add(0.3, 0, 0.1)), Vec3.ZERO);
            }
        });
        context.waitTicks(1);
        shot("shapes");
        context.waitTicks(20);
        context.runOnClient(client -> {
            for (Element element : Element.values()) {
                Vec3 at = new Vec3(-4.5 + 2 * element.ordinal(), -58.3, -6);
                OpEffects.play(client.level, new EffectPayload(Op.DAMAGE, element, -1, 8, at, at), Vec3.ZERO);
            }
        });
        context.waitTicks(5);
        shot("debris");
        context.waitTicks(20);
        // 위에서부터 창, 칼날, 구
        float[][] forms = {{2.4f, 0.15f, 0.15f, 1}, {0.6f, 2.4f, 0.1f, 0.8f}, {1, 1, 1, 0}};
        context.runOnClient(client -> {
            for (Element element : Element.values()) {
                for (int i = 0; i < forms.length; i++) {
                    Vec3 at = new Vec3(-7.5 + 3 * element.ordinal(), -55.5 - 1.5 * i, -9);
                    OpEffects.play(client.level, new EffectPayload(Op.SHOOT, element, -1, 1, at, at.add(0.6, 0, 0.4),
                            forms[i][0], forms[i][1], forms[i][2], forms[i][3]), Vec3.ZERO);
                }
            }
        });
        context.waitTicks(1);
        shot("forms");
    }

    /** 앞선 마법의 흔적을 지우고 때릴 상대를 다시 세운다. */
    private void reset() {
        world.getServer().runOnServer(server -> {
            TestCasts.clear(player());
            List<Entity> entities = new ArrayList<>();
            player().level().getAllEntities().forEach(entities::add);
            for (Entity entity : entities) if (!(entity instanceof ServerPlayer)) entity.discard();
        });
        command("fill -20 -60 -20 20 -48 40 air");
        command("fill -20 -61 -20 20 -61 40 grass_block");
        command("tp @a 0 -60 0 0 8");
        command("summon husk 0 -60 7 {NoAI:1b,PersistenceRequired:1b,Rotation:[180f,0f],Health:1000f,attributes:[{id:'max_health',base:1000}]}");
        command("summon pig 2 -60 7 {NoAI:1b,Rotation:[180f,0f],Health:1000f,attributes:[{id:'max_health',base:1000}]}");
        context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        world.getConnection().waitForClientboundPackets();
        context.waitTicks(5);
    }

    private void read(Magic magic) {
        world.getServer().runOnServer(server -> player().setItemInHand(InteractionHand.MAIN_HAND, ScrollItem.of(magic)));
        world.getConnection().waitForClientboundPackets();
        context.waitTicks(2);
        context.getInput().pressKey(options -> options.keyUse);
    }

    /** 문양이 모두 새겨져 발동할 때까지 기다린다. */
    private void fired() {
        context.waitFor(client -> {
            CastCircle circle = client.player.getAttached(PlayerCasts.CIRCLE);
            return circle != null && MagicCircle.finished(circle);
        });
    }

    private void behind(Magic magic, int ticks) {
        reset();
        read(magic);
        fired();
        context.waitTicks(ticks);
        shot(magic.getSerializedName());
    }

    private void firstPerson(Magic magic, int ticks) {
        reset();
        context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
        read(magic);
        fired();
        context.waitTicks(ticks);
        shot("first-person-" + magic.getSerializedName());
    }

    private void shot(String name) {
        context.takeScreenshot("scroll-" + name);
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }

    private ServerPlayer player() {
        return world.getConnection().getServerPlayer();
    }
}
