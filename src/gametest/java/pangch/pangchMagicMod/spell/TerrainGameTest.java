package pangch.pangchMagicMod.spell;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import pangch.pangchMagicMod.spell.CastGameTest.Bench;

import java.util.function.Predicate;

import static pangch.pangchMagicMod.spell.CastGameTest.finish;
import static pangch.pangchMagicMod.spell.CastGameTest.spell;

/** 마법이 닿은 물, 불, 식물, 금속이 반응하는지 확인한다. */
public class TerrainGameTest {

    private static void fill(GameTestHelper helper, int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
        for (BlockPos pos : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) helper.setBlock(pos, block);
    }

    private static int count(GameTestHelper helper, int x0, int y0, int z0, int x1, int y1, int z1, Predicate<BlockState> test) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) if (test.test(helper.getBlockState(pos))) count++;
        return count;
    }

    private static void castAt(GameTestHelper helper, Bench bench, Vec3 from, Vec3 at, Spell spell) {
        bench.caster.snapTo(helper.absoluteVec(from), 0, 0);
        bench.caster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(at));
        bench.cast(spell, 1);
        bench.tick(12);
    }

    private static Spell bolt(Element element, double damage) {
        return spell(CraftMethod.TEXT, Op.ELEMENT, element.ordinal(), Op.SHOOT, 20, Op.DAMAGE, damage);
    }

    /** 돌 그릇에 담긴 물 */
    private static void pool(GameTestHelper helper) {
        fill(helper, 0, 1, 3, 6, 1, 7, Blocks.STONE);
        fill(helper, 1, 1, 4, 5, 1, 6, Blocks.WATER);
    }

    @GameTest
    public void iceMakesPlatformsAndFireMeltsThem(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        pool(helper);
        castAt(helper, bench, new Vec3(3.5, 2, 1.5), new Vec3(3.5, 1.9, 5.5), bolt(Element.ICE, 8));
        int frozen = count(helper, 1, 1, 4, 5, 1, 6, state -> state.is(Blocks.FROSTED_ICE));
        helper.assertTrue(frozen >= 5, "the ice bolt should freeze the surface: " + frozen);
        castAt(helper, bench, new Vec3(3.5, 2, 1.5), new Vec3(3.5, 2, 5.5), bolt(Element.FIRE, 16));
        int left = count(helper, 1, 1, 4, 5, 1, 6, state -> state.is(Blocks.FROSTED_ICE));
        helper.assertTrue(left < frozen, "fire should melt the platform");
        fill(helper, 0, 1, 3, 6, 2, 7, Blocks.AIR);
        finish(helper, bench.caster);
    }

    @GameTest
    public void lightningRunsThroughWaterAndMetal(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        pool(helper);
        Zombie wet = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(1.5, 1, 4.5));
        Zombie dry = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(6.5, 2, 7.5));
        castAt(helper, bench, new Vec3(3.5, 2, 1.5), new Vec3(4.5, 1.9, 5.5), bolt(Element.LIGHTNING, 8));
        helper.assertTrue(wet.getHealth() < 20, "current should reach a body in the same pool");
        helper.assertValueEqual(dry.getHealth(), 20f, "current should not reach dry stone");
        helper.assertValueEqual(bench.caster.getHealth(), 20f, "a dry caster should be safe");
        castAt(helper, bench, new Vec3(3.5, 1, 4.5), new Vec3(3.5, 1.9, 6), bolt(Element.LIGHTNING, 8));
        helper.assertTrue(bench.caster.getHealth() < 20, "a caster standing in the pool should be shocked too");
        wet.discard();
        dry.discard();
        fill(helper, 0, 1, 3, 6, 1, 7, Blocks.AIR);

        fill(helper, 1, 1, 5, 6, 1, 5, Blocks.IRON_BLOCK);
        helper.setBlock(new BlockPos(6, 2, 5), Blocks.LIGHTNING_ROD.weathering().unaffected());
        castAt(helper, bench, new Vec3(1.5, 1, 1.5), new Vec3(1.5, 1.5, 5), bolt(Element.LIGHTNING, 8));
        helper.assertTrue(helper.getBlockState(new BlockPos(6, 2, 5)).getValue(LightningRodBlock.POWERED), "current should power the rod at the end of the metal");
        fill(helper, 1, 1, 5, 6, 2, 5, Blocks.AIR);
        finish(helper, bench.caster);
    }

    @GameTest
    public void windCarriesFireAndFireCatches(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        fill(helper, 0, 0, 0, 7, 0, 7, Blocks.STONE);
        helper.setBlock(new BlockPos(3, 1, 3), Blocks.CAMPFIRE);
        castAt(helper, bench, new Vec3(3.5, 1, 0.5), new Vec3(3.5, 1.2, 3.5), spell(CraftMethod.TEXT, Op.ELEMENT, Element.WIND.ordinal(), Op.LOOK, 10, Op.AREA, 1.5));
        helper.assertTrue(count(helper, 3, 1, 4, 3, 1, 6, state -> state.is(BlockTags.FIRE)) >= 2, "wind should carry the fire away from the caster");
        helper.assertValueEqual(count(helper, 0, 1, 0, 7, 1, 2, state -> state.is(BlockTags.FIRE)), 0, "fires upwind");
        fill(helper, 0, 1, 0, 7, 2, 7, Blocks.AIR);

        Spell blaze = spell(CraftMethod.TEXT, Op.ELEMENT, Element.FIRE.ordinal(), Op.LOOK, 10, Op.AREA, 2);
        castAt(helper, bench, new Vec3(3.5, 1, 0.5), new Vec3(3.5, 1, 4.5), blaze);
        helper.assertValueEqual(count(helper, 0, 1, 0, 7, 3, 7, state -> state.is(BlockTags.FIRE)), 0, "fires on bare stone");
        fill(helper, 2, 1, 4, 4, 1, 5, Blocks.OAK_PLANKS);
        castAt(helper, bench, new Vec3(3.5, 1, 0.5), new Vec3(3.5, 1.5, 4.5), blaze);
        helper.assertTrue(count(helper, 0, 1, 0, 7, 4, 7, state -> state.is(BlockTags.FIRE)) > 0, "planks should catch fire");
        fill(helper, 0, 1, 0, 7, 4, 7, Blocks.AIR);
        finish(helper, bench.caster);
    }

    @GameTest
    public void moistPlantsGrowMore(GameTestHelper helper) {
        Bench bench = new Bench(helper, 1000);
        BlockPos dry = new BlockPos(2, 2, 4), moist = new BlockPos(4, 2, 4);
        helper.setBlock(dry.below(), Blocks.FARMLAND);
        helper.setBlock(moist.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7));
        helper.setBlock(dry, Blocks.WHEAT);
        helper.setBlock(moist, Blocks.WHEAT);
        helper.setBlock(new BlockPos(3, 1, 4), Blocks.STONE);
        castAt(helper, bench, new Vec3(3.5, 1, 1.5), new Vec3(3.5, 1.5, 4.5), spell(CraftMethod.TEXT, Op.ELEMENT, Element.NATURE.ordinal(), Op.LOOK, 10, Op.AREA, 2.5));
        int little = helper.getBlockState(dry).getValue(CropBlock.AGE), much = helper.getBlockState(moist).getValue(CropBlock.AGE);
        helper.assertTrue(little >= 2 && little <= 5 && much >= 6, "moist wheat should grow more: " + little + ", " + much);
        fill(helper, 2, 1, 4, 4, 2, 4, Blocks.AIR);
        finish(helper, bench.caster);
    }
}
