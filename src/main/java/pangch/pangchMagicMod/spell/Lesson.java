package pangch.pangchMagicMod.spell;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/** 속성을 이해하게 하는 경험과 관측. weight는 처음 겪을 때 오르는 이해도이고, 되풀이할수록 적게 오른다. */
enum Lesson implements StringRepresentable {
    // 임시 값: 경험은 크고 관측은 작다.
    /** 불을 붙임 */
    IGNITE(Element.FIRE, 4),
    /** 몸이 불에 탐 */
    BURN(Element.FIRE, 4),
    LAVA(Element.FIRE, 5),
    /** 번개로 불이 붙는 것을 봄 */
    SEE_KINDLING(Element.FIRE, 1),
    SEE_FIRE(Element.FIRE, 1),
    CAST_FIRE(Element.FIRE, 2),

    /** 가루눈에 얼어 다침 */
    FREEZE(Element.ICE, 5),
    /** 냉기 마법에 맞음 */
    CHILL(Element.ICE, 4),
    BREAK_ICE(Element.ICE, 3),
    /** 내리는 눈을 맞음 */
    SNOWFALL(Element.ICE, 1),
    SEE_ICE(Element.ICE, 1),
    CAST_ICE(Element.ICE, 2),

    /** 번개에 맞음 */
    STRUCK(Element.LIGHTNING, 8),
    /** 전격 마법에 감전됨 */
    SHOCK(Element.LIGHTNING, 4),
    NEAR_BOLT(Element.LIGHTNING, 3),
    FAR_BOLT(Element.LIGHTNING, 1),
    SEE_LIGHTNING(Element.LIGHTNING, 1),
    CAST_LIGHTNING(Element.LIGHTNING, 2),

    /** 겉날개로 낢 */
    GLIDE(Element.WIND, 3),
    /** 돌풍을 쏘거나 맞음 */
    GUST(Element.WIND, 4),
    /** 높은 곳에서 떨어져 다침 */
    FALL(Element.WIND, 3),
    /** 높은 산의 바람을 맞음 */
    HEIGHT(Element.WIND, 2),
    SEE_WIND(Element.WIND, 1),
    CAST_WIND(Element.WIND, 2),

    /** 뼛가루로 키움 */
    NOURISH(Element.NATURE, 4),
    /** 뿌리에 묶임 */
    ENTANGLE(Element.NATURE, 4),
    PLANT(Element.NATURE, 3),
    HARVEST(Element.NATURE, 3),
    SEE_NATURE(Element.NATURE, 1),
    CAST_NATURE(Element.NATURE, 2);

    static final Codec<Lesson> CODEC = StringRepresentable.fromEnum(Lesson::values);

    /** 되풀이할 때마다 다음에 오르는 양에 곱하는 비율. 한 가지로는 처음의 5배까지만 쌓인다. */
    private static final double FADE = 0.8;
    private static final double OBSERVED_RANGE = 24;
    private static final double NEAR_BOLT_RANGE = 16;
    private static final double FAR_BOLT_RANGE = 64;
    private static final int WINDY_HEIGHT = 160;
    private static final int SENSE_TICKS = 40;

    final Element element;
    private final int weight;

    Lesson(Element element, int weight) {
        this.element = element;
        this.weight = weight;
    }

    /** 저장되는 값이므로 바꾸지 않는다. */
    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** times번 겪어서 쌓인 이해도 */
    double worth(int times) {
        return weight * (1 - Math.pow(FADE, times)) / (1 - FADE);
    }

    /** 이 속성의 마법에 맞은 경험 */
    static @Nullable Lesson felt(Element element) {
        return switch (element) {
            case MANA -> null;
            case FIRE -> BURN;
            case ICE -> CHILL;
            case LIGHTNING -> SHOCK;
            case WIND -> GUST;
            case NATURE -> ENTANGLE;
        };
    }

    /** 이 룬들로 된 마법을 쓴 사람과 그것을 본 사람들이 속성을 배운다. */
    static void cast(ServerPlayer caster, List<Rune> runes, boolean scroll) {
        for (int i = 0; i < runes.size(); i++) {
            Element element = runes.get(i).element();
            if (element == Element.MANA || runes.indexOf(runes.get(i)) < i) continue;
            // 스크롤은 남이 담아 둔 힘이라 쓴 사람도 보기만 한 것과 같다.
            if (!scroll) Growth.experience(caster, valueOf("CAST_" + element.name()));
            Lesson seen = valueOf("SEE_" + element.name());
            for (ServerPlayer player : caster.level().players()) {
                if ((player != caster || scroll) && player.distanceTo(caster) <= OBSERVED_RANGE && player.hasLineOfSight(caster)) Growth.experience(player, seen);
            }
        }
    }

    static void init() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            Lesson lesson = entity instanceof ServerPlayer && taken > 0 ? hurt(source) : null;
            if (lesson != null) Growth.experience((ServerPlayer) entity, lesson);
        });
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            Lesson lesson = player instanceof ServerPlayer ? used((ServerLevel) level, player.getItemInHand(hand), hit) : null;
            if (lesson != null) Growth.experience((ServerPlayer) player, lesson);
            return InteractionResult.PASS;
        });
        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (player instanceof ServerPlayer caster && player.getItemInHand(hand).is(Items.WIND_CHARGE)) Growth.experience(caster, GUST);
            return InteractionResult.PASS;
        });
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, entity) -> {
            if (!(player instanceof ServerPlayer breaker)) return;
            if (state.is(BlockTags.ICE)) Growth.experience(breaker, BREAK_ICE);
            if (state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)) Growth.experience(breaker, HARVEST);
        });
        // 번개는 떨어진 뒤에 불을 붙이므로 사라질 때 확인한다.
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            if (entity instanceof LightningBolt) watch(level, entity.position());
        });
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            if (level.getGameTime() % SENSE_TICKS == 0) for (ServerPlayer player : level.players()) sense(level, player);
        });
    }

    private static @Nullable Lesson hurt(DamageSource source) {
        if (source.is(DamageTypes.LAVA)) return LAVA;
        if (source.is(DamageTypeTags.IS_FIRE)) return BURN;
        if (source.is(DamageTypeTags.IS_FREEZING)) return FREEZE;
        if (source.is(DamageTypeTags.IS_LIGHTNING)) return STRUCK;
        if (source.is(DamageTypeTags.IS_FALL)) return FALL;
        return source.is(DamageTypes.WIND_CHARGE) ? GUST : null;
    }

    /** 이 물건을 이 블록에 쓰면 배우는 것 */
    private static @Nullable Lesson used(ServerLevel level, ItemStack stack, BlockHitResult hit) {
        BlockPos pos = hit.getBlockPos();
        BlockPos beside = pos.relative(hit.getDirection());
        BlockState state = level.getBlockState(pos);
        if (stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE)) {
            return CampfireBlock.canLight(state) || BaseFireBlock.canBePlacedAt(level, beside, hit.getDirection()) ? IGNITE : null;
        }
        if (stack.is(Items.BONE_MEAL)) {
            return state.getBlock() instanceof BonemealableBlock plant && plant.isValidBonemealTarget(level, pos, state, BonemealSource.INTERACTION) ? NOURISH : null;
        }
        boolean soil = state.is(BlockTags.DIRT) || state.is(BlockTags.SUPPORTS_CROPS);
        return (stack.is(ItemTags.SAPLINGS) || stack.is(ItemTags.VILLAGER_PLANTABLE_SEEDS)) && soil && level.isEmptyBlock(beside) ? PLANT : null;
    }

    private static void watch(ServerLevel level, Vec3 at) {
        BlockPos middle = BlockPos.containing(at);
        boolean kindled = false;
        if (level.hasChunkAt(middle)) {
            for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-1, -1, -1), middle.offset(1, 1, 1))) kindled |= level.getBlockState(pos).is(BlockTags.FIRE);
        }
        for (ServerPlayer player : level.players()) {
            double distance = player.position().distanceTo(at);
            if (distance > FAR_BOLT_RANGE) continue;
            Growth.experience(player, distance <= NEAR_BOLT_RANGE ? NEAR_BOLT : FAR_BOLT);
            if (kindled && distance <= OBSERVED_RANGE) Growth.experience(player, SEE_KINDLING);
        }
    }

    /** 가만히 있어도 느끼는 것 */
    private static void sense(ServerLevel level, ServerPlayer player) {
        if (player.isFallFlying()) Growth.experience(player, GLIDE);
        BlockPos pos = player.blockPosition();
        if (!level.canSeeSky(pos)) return;
        if (pos.getY() >= WINDY_HEIGHT) Growth.experience(player, HEIGHT);
        if (level.isRaining() && level.precipitationAt(pos) == Biome.Precipitation.SNOW) Growth.experience(player, SNOWFALL);
    }
}
