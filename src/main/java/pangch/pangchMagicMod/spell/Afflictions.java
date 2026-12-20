package pangch.pangchMagicMod.spell;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.effect.ServerMobEffectEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import org.jspecify.annotations.Nullable;
import pangch.pangchMagicMod.PangchMagicMod;

import java.util.Locale;
import java.util.function.BiConsumer;

/** 마법이 거는 상태. 게임의 상태 효과라서 저장과 만료를 게임이 맡는다. */
public final class Afflictions {

    /** 기절: 움직이지도, 때리지도, 마법을 쓰지도 못한다. */
    public static final Holder<MobEffect> STUNNED = register("stunned", MobEffectCategory.HARMFUL, Element.LIGHTNING.color, null);
    /** 빙결: 움직이거나 때리지 못한다. 마법은 쓸 수 있다. */
    public static final Holder<MobEffect> FROZEN = register("frozen", MobEffectCategory.HARMFUL, Element.ICE.color, null);
    /** 속박: 걷거나 뛰지 못한다. 단계가 1이면 뿌리 대신 얼음 사슬이다. */
    public static final Holder<MobEffect> ROOTED = register("rooted", MobEffectCategory.HARMFUL, Element.NATURE.color, null);
    /** 침묵: 영창하지 못한다. 스크롤은 쓸 수 있다. */
    public static final Holder<MobEffect> SILENCED = register("silenced", MobEffectCategory.HARMFUL, Element.MANA.color, null);
    /** 변이: 짐승의 모습이 되어 때리지도, 마법을 쓰지도 못한다. 단계가 {@link Op#MORPH}의 인자다. */
    public static final Holder<MobEffect> MORPHED = register("morphed", MobEffectCategory.HARMFUL, Element.NATURE.color, Afflictions::calm);
    /** 추방: 현실에서 사라져 서로 영향을 주고받지 못한다. */
    public static final Holder<MobEffect> BANISHED = register("banished", MobEffectCategory.HARMFUL, Element.MANA.color, Afflictions::calm);
    /** 몸이 불덩어리가 되어 가까운 생물을 태운다. */
    public static final Holder<MobEffect> BLAZING = register("blazing", MobEffectCategory.BENEFICIAL, Element.FIRE.color, CastEffects::scorchAround);

    /** 대전: 몸에 전기가 흘러 신체 능력이 강해진다. */
    public static final Holder<MobEffect> CHARGED = register("charged", MobEffectCategory.BENEFICIAL, Element.LIGHTNING.color, null);

    /** 다른 사람에게 보이는 모습. 게임은 남의 상태 효과를 클라이언트에 알리지 않으므로 따로 알린다. */
    public enum Look implements StringRepresentable {
        FROZEN, ROOTED, CHAINED, STUNNED, RABBIT, PIG, BANISHED, BLAZING, CHARGED;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private static final Codec<Look> LOOK_CODEC = StringRepresentable.fromEnum(Look::values);
    public static final AttachmentType<Look> LOOK = AttachmentRegistry.create(PangchMagicMod.id("look"), builder -> builder.persistent(LOOK_CODEC)
            .syncWith(ByteBufCodecs.idMapper(i -> Look.values()[i], Look::ordinal), AttachmentSyncPredicate.all()));

    static void init() {
        ROOTED.value()
                .addAttributeModifier(Attributes.MOVEMENT_SPEED, PangchMagicMod.id("effect.rooted"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                .addAttributeModifier(Attributes.JUMP_STRENGTH, PangchMagicMod.id("effect.rooted"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        // 임시 값. 단계마다 더해진다.
        CHARGED.value()
                .addAttributeModifier(Attributes.MOVEMENT_SPEED, PangchMagicMod.id("effect.charged"), 0.25, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                .addAttributeModifier(Attributes.JUMP_STRENGTH, PangchMagicMod.id("effect.charged"), 0.1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                .addAttributeModifier(Attributes.SAFE_FALL_DISTANCE, PangchMagicMod.id("effect.charged"), 3, AttributeModifier.Operation.ADD_VALUE)
                .addAttributeModifier(Attributes.ATTACK_DAMAGE, PangchMagicMod.id("effect.charged"), 3, AttributeModifier.Operation.ADD_VALUE)
                .addAttributeModifier(Attributes.ATTACK_SPEED, PangchMagicMod.id("effect.charged"), 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                .addAttributeModifier(Attributes.BLOCK_BREAK_SPEED, PangchMagicMod.id("effect.charged"), 0.3, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        ServerMobEffectEvents.AFTER_ADD.register((effect, entity, context) -> refresh(entity));
        ServerMobEffectEvents.AFTER_REMOVE.register((effect, entity, context) -> refresh(entity));
    }

    private static void refresh(LivingEntity entity) {
        Look look = look(entity);
        if (look == entity.getAttached(LOOK)) return;
        if (look == null) entity.removeAttached(LOOK);
        else entity.setAttached(LOOK, look);
    }

    /** 여러 상태가 겹치면 모습이 가장 크게 바뀌는 것을 보여 준다. */
    private static @Nullable Look look(LivingEntity entity) {
        if (entity.hasEffect(BANISHED)) return Look.BANISHED;
        if (entity.hasEffect(MORPHED)) return entity.getEffect(MORPHED).getAmplifier() == 0 ? Look.RABBIT : Look.PIG;
        if (entity.hasEffect(FROZEN)) return Look.FROZEN;
        if (entity.hasEffect(BLAZING)) return Look.BLAZING;
        if (entity.hasEffect(STUNNED)) return Look.STUNNED;
        if (entity.hasEffect(ROOTED)) return entity.getEffect(ROOTED).getAmplifier() == 0 ? Look.ROOTED : Look.CHAINED;
        return entity.hasEffect(CHARGED) ? Look.CHARGED : null;
    }

    /** 스스로 움직일 수 없는 상태 */
    public static boolean isHeld(LivingEntity entity) {
        return entity.hasEffect(STUNNED) || entity.hasEffect(FROZEN);
    }

    /** 마법을 쓸 수 없는 상태. 얼어붙은 것은 마법으로 녹일 수 있다. */
    public static boolean isHelpless(LivingEntity entity) {
        return entity.hasEffect(STUNNED) || entity.hasEffect(MORPHED) || entity.hasEffect(BANISHED);
    }

    private static void calm(ServerLevel level, LivingEntity entity) {
        if (!(entity instanceof Mob mob)) return;
        mob.setTarget(null);
        mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
    }

    private static Holder<MobEffect> register(String name, MobEffectCategory category, int color, @Nullable BiConsumer<ServerLevel, LivingEntity> everyTick) {
        return Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, PangchMagicMod.id(name), new Affliction(category, color, everyTick));
    }

    private static final class Affliction extends MobEffect {

        private final @Nullable BiConsumer<ServerLevel, LivingEntity> everyTick;

        Affliction(MobEffectCategory category, int color, @Nullable BiConsumer<ServerLevel, LivingEntity> everyTick) {
            super(category, color);
            this.everyTick = everyTick;
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int tickCount, int amplification) {
            return everyTick != null;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplification) {
            everyTick.accept(level, entity);
            return true;
        }
    }
}
