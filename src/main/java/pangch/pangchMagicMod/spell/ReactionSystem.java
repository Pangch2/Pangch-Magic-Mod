package pangch.pangchMagicMod.spell;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import pangch.pangchMagicMod.PangchMagicMod;

/** 생물에 쌓인 온도, 물기, 전기를 다루고 속성끼리 반응시킨다. 마법이 닿은 생물에게만 일어난다. */
final class ReactionSystem {

    /** 전기를 끌어들이는 장비 */
    private static final TagKey<Item> METAL = TagKey.create(Registries.ITEM, PangchMagicMod.id("metal_gear"));
    /** 불에 타는 장비 */
    private static final TagKey<Item> WOOD = TagKey.create(Registries.ITEM, PangchMagicMod.id("wooden_gear"));

    /** 이만큼 쌓이면 불이 붙거나, 얼거나, 감전되어 기절한다. 물기는 흠뻑 젖은 정도다. */
    static final float LIMIT = 100;
    // 임시 값: 피해 1마다 쌓이는 양
    private static final double HEAT = 30;
    private static final double CHILL = 15;
    private static final double CHARGE = 20;
    /** 자신을 때린 마법은 제 마력이라 덜 쌓인다. */
    private static final double OWN_SHARE = 0.3;
    // 임시 값: 틱마다 원래대로 돌아가는 양
    private static final float CALM = 1;
    private static final float DRYING = 0.25f;
    // 임시 값: 반응의 세기
    private static final float WET_SHOCK = 1.5f;
    private static final float METAL_SHOCK = 0.1f;
    private static final float SHATTER_DAMAGE = 5;
    private static final double FAN_REACH = 4;
    private static final double VINE_REACH = 3;
    private static final int WOOD_WEAR = 10;

    static void tick(Conditions s) {
        for (int id = s.count - 1; id >= 0; id--) {
            LivingEntity body = s.body[id];
            boolean soaked = body.isInWaterOrRain();
            s.heat[id] = s.heat[id] > 0 ? Math.max(0, s.heat[id] - CALM) : Math.min(0, s.heat[id] + CALM);
            s.charge[id] = Math.max(0, s.charge[id] - CALM);
            s.wet[id] = soaked ? LIMIT : Math.max(0, s.wet[id] - DRYING);
            if (body.isRemoved() || body.isDeadOrDying() || s.heat[id] == 0 && s.charge[id] == 0 && (soaked || s.wet[id] == 0)) s.remove(id);
            else if (body.tickCount % 10 == 0) show(s, id, soaked);
        }
    }

    /** 몸에 남은 성질을 알갱이로 보인다. */
    private static void show(Conditions s, int id, boolean soaked) {
        LivingEntity body = s.body[id];
        float heat = s.heat[id];
        if (Math.abs(heat) > 20 && !body.isOnFire()) send(body, EffectPayload.AURA, heat > 0 ? Element.FIRE : Element.ICE, Math.abs(heat) / LIMIT);
        if (s.charge[id] > 20) send(body, EffectPayload.AURA, Element.LIGHTNING, s.charge[id] / LIMIT);
        if (s.wet[id] > 0 && !soaked) send(body, EffectPayload.DRIP, Element.MANA, s.wet[id] / LIMIT);
    }

    private static void send(LivingEntity body, byte kind, Element element, double power) {
        Vec3 center = CastAim.center(body);
        CastEffects.send((ServerLevel) body.level(), kind, element, power, center, center, body);
    }

    static boolean isWet(Conditions s, LivingEntity entity) {
        int id = s.find(entity);
        return entity.isInWaterOrRain() || id >= 0 && s.wet[id] > 0;
    }

    /** 전기가 잘 통하는 몸. 젖었거나 금속을 걸쳤다. */
    static boolean conducts(Conditions s, LivingEntity entity) {
        return isWet(s, entity) || count(entity, METAL) > 0;
    }

    /** 상태에 따라 달라지는 피해 */
    static float strengthen(Conditions s, Element element, LivingEntity target, float damage) {
        if (element != Element.LIGHTNING) return damage;
        return damage * (isWet(s, target) ? WET_SHOCK : 1) * (1 + METAL_SHOCK * count(target, METAL));
    }

    /** 상태를 거는 연산의 시간이 몇 배가 되는지 */
    static double susceptibility(Conditions s, byte op, Element element, LivingEntity target) {
        double wet = isWet(s, target) ? 1.5 : 1;
        return switch (op) {
            case Op.FREEZE -> wet * warmth(target);
            case Op.STUN -> element == Element.LIGHTNING ? wet : 1;
            // 뿌리는 물기를 머금고 크게 자란다.
            case Op.ROOT -> element == Element.NATURE ? wet : 1;
            default -> 1;
        };
    }

    /** 피해를 입힌 속성의 성질을 쌓는다. */
    static void touch(Conditions s, Element element, ServerPlayer caster, LivingEntity target, double damage) {
        if (!CastEffects.mayAfflict(caster, target)) return;
        if (target instanceof ServerPlayer player && element != Element.MANA) Growth.experience(player, Lesson.felt(element));
        double amount = damage * (target == caster ? OWN_SHARE : 1);
        switch (element) {
            case MANA -> {
            }
            case FIRE -> heat(s, caster, target, amount * HEAT, 3);
            case ICE -> chill(s, caster, target, amount * CHILL);
            case LIGHTNING -> {
                int id = s.of(target);
                s.charge[id] += (float) (amount * CHARGE * (s.wet[id] > 0 ? 2 : 1) * (1 + 0.25 * count(target, METAL)));
                if (s.charge[id] < LIMIT) return;
                int ticks = Math.min(40, (int) (10 * s.charge[id] / LIMIT));
                s.charge[id] = 0;
                CastEffects.afflict(caster, target, Afflictions.STUNNED, ticks, 0);
            }
            case WIND -> {
                if (target == caster) return;
                Vec3 wind = CastAim.center(target).subtract(CastAim.center(caster)).normalize();
                CastEffects.move(caster, target, wind.scale(0.6));
                if (target.isOnFire()) fan(s, caster, target, wind);
            }
            case NATURE -> {
                if (target != caster) CastEffects.afflict(caster, target, Afflictions.ROOTED, isWet(s, target) ? 30 : 20, 0);
            }
        }
    }

    /** 달군다. 얼었으면 녹고, 젖었으면 마르고, 그러고도 충분히 뜨거우면 seconds 동안 불이 붙는다. */
    static void heat(Conditions s, LivingEntity caster, LivingEntity target, double amount, double seconds) {
        thaw(s, target);
        int id = s.of(target);
        float left = (float) (amount * kindling(target));
        float dried = Math.min(s.wet[id], left);
        if (dried > 0) {
            s.wet[id] -= dried;
            left -= dried;
            steam(target, dried);
        }
        s.heat[id] = Math.min(2 * LIMIT, s.heat[id] + left);
        if (left == 0 || s.heat[id] < LIMIT) return;
        target.igniteForSeconds((float) seconds);
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            if (target.getItemBySlot(slot).is(WOOD)) target.getItemBySlot(slot).hurtAndBreak(WOOD_WEAR, target, slot);
        }
        if (burnVines(target)) {
            for (LivingEntity near : around(target, VINE_REACH)) if (CastEffects.mayAfflict(caster, near) && burnVines(near)) near.igniteForSeconds((float) seconds);
        }
    }

    /** 몸을 묶은 뿌리가 타 없어진다. 얼음 사슬은 타지 않는다. */
    private static boolean burnVines(LivingEntity target) {
        return target.hasEffect(Afflictions.ROOTED) && target.getEffect(Afflictions.ROOTED).getAmplifier() == 0 && target.removeEffect(Afflictions.ROOTED);
    }

    /** 얼음을 녹여 젖게 한다. */
    static void thaw(Conditions s, LivingEntity target) {
        if (!target.removeEffect(Afflictions.FROZEN)) return;
        int id = s.of(target);
        s.heat[id] = 0;
        s.wet[id] = LIMIT;
    }

    private static void chill(Conditions s, ServerPlayer caster, LivingEntity target, double amount) {
        douse(target);
        int id = s.of(target);
        s.heat[id] = (float) Math.max(-2 * LIMIT, s.heat[id] - amount * (s.wet[id] > 0 ? 2 : 1) * warmth(target));
        if (s.heat[id] <= -LIMIT) {
            int ticks = (int) (40 * -s.heat[id] / LIMIT);
            s.heat[id] = 0;
            CastEffects.afflict(caster, target, Afflictions.FROZEN, ticks, 0);
        } else if (s.heat[id] < 0) {
            CastEffects.afflict(caster, target, MobEffects.SLOWNESS, 60, (int) (-s.heat[id] / 50));
        }
    }

    static void douse(LivingEntity target) {
        if (!target.isOnFire()) return;
        target.clearFire();
        steam(target, LIMIT / 2);
    }

    /** 수증기가 시야를 가려 몬스터가 쫓던 대상을 놓친다. */
    private static void steam(LivingEntity target, float amount) {
        send(target, EffectPayload.STEAM, Element.FIRE, amount / 10);
        for (LivingEntity near : around(target, 2)) if (near instanceof Mob mob) mob.setTarget(null);
        if (target instanceof Mob mob) mob.setTarget(null);
    }

    /** 바람이 타는 몸의 불을 키우고 바람 방향의 생물에게 옮긴다. */
    private static void fan(Conditions s, ServerPlayer caster, LivingEntity target, Vec3 wind) {
        target.setRemainingFireTicks(Math.max(target.getRemainingFireTicks(), Math.min(200, target.getRemainingFireTicks() * 2)));
        Vec3 from = CastAim.center(target);
        send(target, EffectPayload.AURA, Element.FIRE, 5);
        for (LivingEntity near : around(target, FAN_REACH)) {
            Vec3 toward = CastAim.center(near).subtract(from);
            if (toward.length() <= FAN_REACH && toward.normalize().dot(wind) > 0.5 && CastEffects.mayAfflict(caster, near)) heat(s, caster, near, LIMIT, 3);
        }
    }

    /** 얼어붙은 몸이 강하게 맞으면 깨지면서 같은 피해를 한 번 더 입고 얼음에서 풀려난다. */
    static void shatter(LivingEntity entity, DamageSource source, float taken) {
        if (taken < SHATTER_DAMAGE || source.is(DamageTypeTags.IS_FIRE) || !entity.removeEffect(Afflictions.FROZEN)) return;
        send(entity, EffectPayload.SHATTER, Element.ICE, 1);
        entity.hurtServer((ServerLevel) entity.level(), CastEffects.source((ServerLevel) entity.level(), source.getEntity()), taken);
    }

    private static Iterable<LivingEntity> around(LivingEntity target, double reach) {
        return target.level().getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(reach), entity -> entity != target && entity.isAlive());
    }

    /** 나무 장비와 깎지 않은 양털은 빨리 달아오른다. */
    private static double kindling(LivingEntity target) {
        return 1 + 0.3 * count(target, WOOD) + (target instanceof Sheep sheep && !sheep.isSheared() ? 1 : 0);
    }

    /** 추위가 얼마나 스며드는지. 가죽을 걸칠수록 준다. */
    private static double warmth(LivingEntity target) {
        return 1 - 0.2 * Math.min(4, count(target, ItemTags.FREEZE_IMMUNE_WEARABLES));
    }

    private static int count(LivingEntity entity, TagKey<Item> tag) {
        int count = 0;
        for (EquipmentSlot slot : EquipmentSlot.VALUES) if (entity.getItemBySlot(slot).is(tag)) count++;
        return count;
    }
}
