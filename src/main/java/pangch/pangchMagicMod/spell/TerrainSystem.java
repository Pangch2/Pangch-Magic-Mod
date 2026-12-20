package pangch.pangchMagicMod.spell;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import pangch.pangchMagicMod.PangchMagicMod;

import java.util.ArrayList;
import java.util.List;

/** 마법이 닿은 물, 불, 식물, 금속의 반응. 마법이 닿지 않은 곳은 원래 게임과 같다. */
final class TerrainSystem {

    /** 전기가 타고 흐르는 블록. 물은 태그에 없어도 흐른다. */
    private static final TagKey<Block> CONDUCTIVE = TagKey.create(Registries.BLOCK, PangchMagicMod.id("conductive"));

    // 임시 값
    /** 범위가 넓은 마법도 이만큼만 지형을 바꾼다. */
    private static final double MAX_RADIUS = 6;
    /** 한 번에 불이 붙거나 자라는 블록의 수 */
    private static final int MAX_KINDLED = 40;
    private static final int MAX_GROWN = 16;
    /** 바람이 불을 옮기는 거리 */
    private static final int GUST_REACH = 3;
    /** 전기가 번지는 거리와 블록 수의 상한 */
    private static final int MAX_CURRENT_REACH = 16;
    private static final int MAX_CURRENT_BLOCKS = 600;
    /** 상승 기류가 생기는 불의 반지름 */
    private static final double WIDE_FIRE = 3;

    /** 마법이 at을 중심으로 닿았다. */
    static void touch(Casts c, int id, Vec3 at, double radius) {
        Element element = c.element[id];
        ServerLevel level = c.level[id];
        BlockPos middle = BlockPos.containing(at);
        if (element == Element.LIGHTNING) {
            // 생물이 맞았으면 피해를 줄 때 그 생물에게서 흐른다.
            if (c.targets[id].length == 0) conduct(c, id, middle, CastAim.power(c, id) * c.force[id], new ArrayList<>());
            return;
        }
        if (element == Element.FIRE && radius >= WIDE_FIRE) {
            CastEffects.send(level, EffectPayload.UPDRAFT, element, radius, at, at.add(0, 10 + radius * 2, 0), c.body[id]);
        }
        int r = (int) Math.ceil(Math.min(MAX_RADIUS, radius));
        if (element == Element.MANA || !PlayerCasts.changesTerrain() || !level.hasChunksAt(middle.offset(-r - GUST_REACH, -r, -r - GUST_REACH), middle.offset(r + GUST_REACH, r, r + GUST_REACH))) return;
        Vec3 wind = at.subtract(CastAim.center(c.body[id])).horizontal();
        if (wind.lengthSqr() < 0.01) wind = CastAim.flatLook(c.body[id]);
        wind = wind.normalize();
        int left = element == Element.NATURE ? MAX_GROWN : MAX_KINDLED;
        // 바꾸는 동안 새로 붙은 불을 다시 세지 않게 바꿀 자리를 먼저 모은다.
        LongArrayList found = new LongArrayList();
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -r, -r), middle.offset(r, r, r))) {
            if (pos.distToCenterSqr(at) <= (radius + 0.5) * (radius + 0.5) && reacts(level, pos, element)) found.add(pos.asLong());
        }
        for (int i = 0; i < found.size() && left > 0; i++) {
            BlockPos pos = BlockPos.of(found.getLong(i));
            if (!CastEffects.mayBuild(c.caster[id], level, pos)) continue;
            switch (element) {
                case FIRE -> left -= burn(level, pos);
                case ICE -> freeze(level, pos);
                case WIND -> left -= blow(c.caster[id], level, pos, wind);
                case NATURE -> left -= grow(level, pos);
                default -> {
                }
            }
        }
    }

    private static boolean reacts(ServerLevel level, BlockPos pos, Element element) {
        BlockState state = level.getBlockState(pos);
        return switch (element) {
            case FIRE -> melts(state) || CampfireBlock.canLight(state) || catches(level, pos, state);
            case ICE -> state.is(BlockTags.FIRE) || state.is(Blocks.WATER) && state.getFluidState().isSource() && level.isEmptyBlock(pos.above());
            case WIND -> burns(state);
            case NATURE -> state.getBlock() instanceof BonemealableBlock plant && plant.isValidBonemealTarget(level, pos, state, BonemealSource.INTERACTION)
                    && (isMoist(level, pos) || !state.is(BlockTags.DIRT));
            default -> false;
        };
    }

    private static boolean melts(BlockState state) {
        return state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE) || state.is(Blocks.SNOW);
    }

    private static boolean burns(BlockState state) {
        return state.is(BlockTags.FIRE) || state.is(BlockTags.CAMPFIRES) && state.getValue(CampfireBlock.LIT);
    }

    /** 불이 붙을 수 있는 빈자리나 풀. 탈 것이 닿아 있어야 한다. */
    private static boolean catches(ServerLevel level, BlockPos pos, BlockState state) {
        if (!level.getFluidState(pos).isEmpty()) return false;
        if (state.ignitedByLava() && state.canBeReplaced()) return true;
        if (!state.isAir()) return false;
        for (Direction side : Direction.values()) if (level.getBlockState(pos.relative(side)).ignitedByLava()) return true;
        return false;
    }

    /** 얼음은 녹고, 모닥불은 켜지고, 탈 것에는 불이 붙는다. 그다음은 게임의 불이 번진다. */
    private static int burn(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (melts(state)) {
            level.setBlockAndUpdate(pos, (state.is(Blocks.SNOW) ? Blocks.AIR : Blocks.WATER).defaultBlockState());
            return 0;
        }
        if (CampfireBlock.canLight(state)) {
            level.setBlockAndUpdate(pos, state.setValue(CampfireBlock.LIT, true));
            return 1;
        }
        // 빈자리를 모두 채우면 불이 덩어리로 보인다.
        return (!state.isAir() || level.getRandom().nextBoolean()) && ignite(level, pos) ? 1 : 0;
    }

    private static boolean ignite(ServerLevel level, BlockPos pos) {
        BlockState fire = BaseFireBlock.getState(level, pos);
        return fire.canSurvive(level, pos) && level.setBlockAndUpdate(pos, fire);
    }

    /** 불은 꺼지고 수면은 얼음 발판이 된다. */
    // shortcut: 녹는 것은 차가운 걸음의 살얼음에 맡겨 어두운 곳에서는 남는다, 밤에도 녹아야 하면 발판을 따로 기억한다
    private static void freeze(ServerLevel level, BlockPos pos) {
        if (level.getBlockState(pos).is(BlockTags.FIRE)) level.removeBlock(pos, false);
        else if (level.isUnobstructed(Blocks.FROSTED_ICE.defaultBlockState(), pos, CollisionContext.empty())) level.setBlockAndUpdate(pos, Blocks.FROSTED_ICE.defaultBlockState());
    }

    /** 불길을 바람 방향으로 옮긴다. 턱 하나는 오르내린다. */
    private static int blow(ServerPlayer caster, ServerLevel level, BlockPos fire, Vec3 wind) {
        int lit = 0;
        for (int step = 1; step <= GUST_REACH; step++) {
            BlockPos ahead = BlockPos.containing(Vec3.atCenterOf(fire).add(wind.scale(step)));
            for (int y = 0; y >= -1; y--) {
                BlockPos pos = y == 0 && !isOpen(level, ahead) ? ahead.above() : ahead.offset(0, y, 0);
                if (isOpen(level, pos) && CastEffects.mayBuild(caster, level, pos) && ignite(level, pos)) {
                    lit++;
                    break;
                }
            }
        }
        return lit;
    }

    private static boolean isOpen(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.ignitedByLava() && state.canBeReplaced() && state.getFluidState().isEmpty();
    }

    /** 식물이 자란다. 물기를 머금었으면 세 배로 자란다. */
    private static int grow(ServerLevel level, BlockPos pos) {
        for (int i = isMoist(level, pos) ? 3 : 1; i > 0; i--) {
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof BonemealableBlock plant) || !plant.isValidBonemealTarget(level, pos, state, BonemealSource.INTERACTION)) break;
            plant.performBonemeal(level, level.getRandom(), pos, state, BonemealSource.INTERACTION);
        }
        return 1;
    }

    private static boolean isMoist(ServerLevel level, BlockPos pos) {
        BlockState soil = level.getBlockState(pos.below());
        if (level.isRainingAt(pos.above()) || soil.is(Blocks.FARMLAND) && soil.getValue(FarmlandBlock.MOISTURE) > 0) return true;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (level.getFluidState(pos.relative(side)).is(FluidTags.WATER) || level.getFluidState(pos.below().relative(side)).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    private static boolean isConductive(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(CONDUCTIVE) || state.getFluidState().is(FluidTags.WATER);
    }

    /**
     * 이어진 물과 금속을 타고 흐르며 거기 닿은 생물을 감전시키고 피뢰침을 울린다. 세기에 비례해 멀리 가고, 시전자도 감전된다.
     *
     * @param shocked 이미 맞아서 다시 맞지 않는 생물
     */
    static void conduct(Casts c, int id, BlockPos start, double power, List<LivingEntity> shocked) {
        ServerLevel level = c.level[id];
        if (power <= 0) return;
        if (!isConductive(level, start)) {
            // 블록의 겉면에 부딪히거나 그 위에 서 있으면 바로 옆 칸부터 흐른다.
            BlockPos beside = null;
            for (Direction side : Direction.values()) if (beside == null && isConductive(level, start.relative(side))) beside = start.relative(side);
            if (beside == null) return;
            start = beside;
        }
        int reach = (int) Math.min(MAX_CURRENT_REACH, 2 + power);
        LongOpenHashSet seen = new LongOpenHashSet();
        LongArrayList path = new LongArrayList();
        seen.add(start.asLong());
        path.add(start.asLong());
        BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();
        for (int i = 0; i < path.size() && path.size() < MAX_CURRENT_BLOCKS; i++) {
            BlockPos pos = BlockPos.of(path.getLong(i));
            for (Direction side : Direction.values()) {
                next.setWithOffset(pos, side);
                if (next.distManhattan(start) <= reach && level.hasChunkAt(next) && !seen.contains(next.asLong()) && isConductive(level, next)) {
                    seen.add(next.asLong());
                    path.add(next.asLong());
                }
            }
        }
        ServerPlayer caster = c.caster[id];
        for (int i = 0; i < path.size(); i++) {
            BlockPos pos = BlockPos.of(path.getLong(i));
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof LightningRodBlock rod && level.mayInteract(caster, pos)) rod.onLightningStrike(state, level, pos);
            // 길게 흐른 자리를 드문드문 이어 보인다.
            if (i > 0 && i % Math.max(1, path.size() / 12) == 0) {
                Vec3 at = Vec3.atCenterOf(pos).add(0, 0.6, 0);
                CastEffects.send(level, EffectPayload.ARC, Element.LIGHTNING, power, at.lerp(Vec3.atCenterOf(start).add(0, 0.6, 0), Math.min(1, 2 / Math.sqrt(1 + pos.distSqr(start)))), at, caster);
            }
        }
        for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, new AABB(start).inflate(reach))) {
            if (shocked.contains(near) || !CastAim.isPresent(c, id, near) || near != caster && PhantomSystem.isOwnedBy(near, caster) || !touches(near, seen)) continue;
            shocked.add(near);
            CastEffects.shock(c, id, near, (float) power / 2);
            // 시전자가 감전되어 마법이 끊길 수 있다.
            if (c.spell[id] == null) return;
        }
    }

    private static boolean touches(LivingEntity entity, LongOpenHashSet blocks) {
        AABB box = entity.getBoundingBox().inflate(0.1);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (blocks.contains(pos.asLong())) return true;
        }
        return false;
    }
}
