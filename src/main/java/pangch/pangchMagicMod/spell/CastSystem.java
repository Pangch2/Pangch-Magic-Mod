package pangch.pangchMagicMod.spell;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import pangch.pangchMagicMod.craft.ScrollItem;
import pangch.pangchMagicMod.vitals.Vitals;
import pangch.pangchMagicMod.vitals.VitalsSystem;

import java.util.List;

/** 실행 중인 마법을 한 틱씩 진행한다. */
public final class CastSystem {

    /** 임시 값. 연산이 많은 마법일수록 느려지고, 마법 하나가 한 틱을 독차지하지 못한다. */
    static final int OPS_PER_TICK = 4;
    /** 임시 값. 계산은 가벼우므로 더 많이 하되, 끝나지 않는 반복이 서버를 멈추지 못하게 한다. */
    private static final int MATH_PER_TICK = 64;
    /** 임시 값. 익숙하지 않은 룬의 구절 길이 */
    static final int TICKS_PER_PHRASE = 20;
    /** 임시 값. 스크롤은 문양이 많을수록 늦게 작동한다. */
    private static final int TICKS_PER_GLYPH = 5;
    /** 배우지 않은 룬이 든 마법이 시전될 확률 */
    static final double UNKNOWN_CHANCE = 0.001;
    /** 배우지 않은 마법이 실패하면 잃는 마나의 배율 */
    private static final double FIZZLE_COST = 1.1;

    static void tick(Casts c, Vitals vitals, double repeatGrowth) {
        for (int id = 0; id < c.spell.length; id++) {
            if (c.spell[id] != null && !advance(c, id, vitals, repeatGrowth)) c.release(id);
        }
    }

    /** 마법이 끝났으면 false */
    private static boolean advance(Casts c, int id, Vitals vitals, double repeatGrowth) {
        ServerPlayer caster = c.caster[id];
        if (caster.isRemoved() || caster.isDeadOrDying() || caster.level() != c.level[id]) return false;
        // 기억한 마법은 들고 있을 책이 없다.
        if (c.book[id] != null && caster.getMainHandItem() != c.book[id] && caster.getOffhandItem() != c.book[id]) {
            CastEffects.tell(caster, "cast_interrupted");
            return false;
        }
        if (c.waitTicks[id] > 0 && --c.waitTicks[id] > 0) return true;
        Spell spell = c.spell[id];
        if (c.flightTicks[id] > 0 && !CastAim.fly(c, id)) {
            if (c.flightTicks[id] > 0) return true;
            if (c.next[id] == spell.ops().length || !Op.followsMiss(spell.ops()[c.next[id]])) return false;
            // 다른 마법에 지워진 투사체는 터지지 못한다.
            if (c.might[id] <= 0 && CastAim.bursts(c, id)) return false;
            c.targets[id] = Casts.NOBODY;
        }
        if (c.holdTicks[id] > 0) {
            switch (spell.ops()[c.next[id] - 1]) {
                case Op.BANISH -> {
                    if (CastEffects.banish(c, id)) return true;
                }
                case Op.TRACK -> {
                    if (CastEffects.track(c, id)) return true;
                }
                case Op.WIELD -> {
                    boolean held = CastWeapons.hold(c, id) && pay(c, id, vitals, Form.upkeep(c, id) * c.costScale[id] / 20);
                    // 시간이 다 되어 놓는 순간에는 쥔 것으로 치지 않으므로 여기서 지운다.
                    if (c.holdTicks[id] <= 0) CastWeapons.show(c, caster);
                    return held;
                }
                default -> {
                    boolean signal = caster.isShiftKeyDown() && !c.crouching[id];
                    c.crouching[id] = caster.isShiftKeyDown();
                    if (c.holdTicks[id] % 3 == 0) CastEffects.showHeld(c, id);
                    if (!signal) return --c.holdTicks[id] > 0;
                }
            }
            c.holdTicks[id] = 0;
        }

        if (c.chant[id] != null) {
            if (c.phrase[id] < c.chant[id].length) {
                c.waitTicks[id] = c.scroll[id] ? TICKS_PER_GLYPH * c.chant[id].length : Growth.of(caster).phraseTicks(c.chant[id][c.phrase[id]]);
                CastEffects.speak(c, id, c.waitTicks[id]);
                c.phrase[id] = c.scroll[id] ? c.chant[id].length : c.phrase[id] + 1;
                return true;
            }
            List<Rune> runes = List.of(c.chant[id]);
            if (!c.scroll[id] && !(Growth.knows(caster, runes) && Growth.knows(caster, spell.method()))) {
                if (caster.getRandom().nextDouble() >= UNKNOWN_CHANCE) {
                    // 반복이 있으면 실제 소모량을 알 수 없으므로 모든 연산을 한 번씩 실행한 값으로 친다.
                    double cost = 0;
                    for (int i = 0; i < spell.ops().length; i++) cost += nextCost(c, id, spell.ops()[i], spell.args()[i], repeatGrowth);
                    pay(c, id, vitals, cost * FIZZLE_COST);
                    CastEffects.tell(caster, "fizzled");
                    return false;
                }
                Growth.learn(caster, runes);
                Growth.learn(caster, spell.method());
            }
            CastEffects.showFinishedCircle(c, id);
            Lesson.cast(caster, runes, c.scroll[id]);
            // 스크롤은 읽는 사람의 실력과 상관없이 작동하므로 익숙해지지도 않는다.
            if (c.scroll[id]) c.book[id].consume(1, caster);
            else Growth.practice(caster, runes, Growth.key(runes, spell), CastEffects.danger(caster, vitals, c.vitals[id]));
            c.endChant(id);
        }

        for (int n = 0, math = 0; n < OPS_PER_TICK && math < MATH_PER_TICK && c.next[id] < spell.ops().length; ) {
            byte op = spell.ops()[c.next[id]];
            double arg = spell.args()[c.next[id]];
            c.next[id]++;
            if (Op.isMath(op)) {
                math++;
                if (!pay(c, id, vitals, Op.cost(op, arg) * c.costScale[id])) return false;
                if (CodeState.run(c, id, op, arg)) continue;
                CastEffects.tell(caster, "code_too_deep");
                return false;
            }
            if (c.melee[id] && (op == Op.SHOOT || op == Op.DROP || op == Op.AIM || op == Op.LOOK)) {
                // 손에 쥔 무기가 이미 닿았으므로 겨누거나 쏘지 않는다.
                if (op == Op.SHOOT || op == Op.DROP) {
                    c.targets[id] = c.struck[id];
                    c.melee[id] = false;
                }
                continue;
            }
            if (c.pierced[id] && Op.startsAnew(op)) return false;
            n++;
            if (c.code[id] != null) arg = c.code[id].take(op, arg);

            if (!pay(c, id, vitals, nextCost(c, id, op, arg, repeatGrowth))) return false;

            switch (op) {
                case Op.SELF -> {
                    c.targets[id] = new LivingEntity[]{caster};
                    // 이 뒤의 범위는 다시 자신을 중심으로 한다.
                    c.placed[id] = false;
                    c.force[id] = 1;
                    c.might[id] = 1;
                }
                case Op.LOOK -> CastAim.look(c, id, arg);
                case Op.SHOOT -> CastAim.shoot(c, id, arg);
                case Op.DAMAGE -> CastEffects.damage(c, id, arg);
                case Op.PUSH -> CastEffects.push(c, id, arg);
                case Op.PULL -> CastEffects.push(c, id, -arg);
                case Op.WAIT -> c.waitTicks[id] = CastEffects.ticks(arg);
                case Op.CHECK -> {
                    if (CastAim.target(c, id) == null) return false;
                }
                case Op.AIM -> CastAim.aim(c, id, arg);
                case Op.HIT -> {
                    if (CastAim.target(c, id) == null) {
                        while (c.next[id] < spell.ops().length && spell.ops()[c.next[id]] != Op.REPEAT) c.next[id]++;
                    }
                }
                case Op.REPEAT -> {
                    double limit = limit(spell);
                    if (limit == 0 || c.run[id] < limit) {
                        c.run[id]++;
                        c.next[id] = 0;
                        c.targets[id] = Casts.NOBODY;
                    }
                }
                case Op.ELEMENT -> c.element[id] = Element.values()[(int) arg];
                case Op.FORM, Op.LENGTH, Op.WIDTH, Op.THICKNESS, Op.POINT, Op.BIND -> Form.set(c.form, id, op, arg);
                // 눈을 가리는 범위는 모래바람으로 보인다.
                case Op.AREA -> CastAim.area(c, id, c.next[id] < spell.ops().length && spell.ops()[c.next[id]] == Op.BLIND ? Op.DRY : op, arg);
                case Op.CONE -> CastAim.cone(c, id, arg);
                case Op.RAY -> CastAim.ray(c, id, arg);
                case Op.KIN -> CastAim.kin(c, id, arg);
                case Op.STEP -> CastAim.step(c, id, arg);
                case Op.SCATTER -> CastAim.scatter(c, id, arg);
                case Op.PILLAR -> CastAim.pillar(c, id, arg);
                case Op.STRIKE -> CastEffects.strike(c, id, arg);
                case Op.FAN -> CastAim.fan(c, id, (int) arg);
                case Op.RING -> CastAim.ring(c, id, (int) arg);
                case Op.VOLLEY -> CastAim.volley(c, id, (int) arg);
                case Op.HOMING -> c.homing[id] = true;
                case Op.DROP -> CastAim.drop(c, id, arg);
                case Op.SPIRIT -> {
                    c.spirit[id] = true;
                    CastAim.showSpirit(c, id);
                }
                case Op.WIELD -> CastWeapons.wield(c, id, arg);
                case Op.BURN -> CastEffects.burn(c, id, arg);
                case Op.FREEZE -> CastEffects.freeze(c, id, arg);
                case Op.STUN -> CastEffects.stun(c, id, arg);
                case Op.ROOT -> CastEffects.root(c, id, arg);
                case Op.BLIND -> CastEffects.blind(c, id, arg);
                case Op.SILENCE -> CastEffects.silence(c, id, arg);
                case Op.MORPH -> CastEffects.morph(c, id, (int) arg);
                case Op.BANISH, Op.TRACK -> {
                    if (op == Op.BANISH) CastEffects.dropBosses(c, id);
                    LivingEntity target = CastAim.target(c, id);
                    if (target == null) return false;
                    CastAim.place(c, id, target.position());
                    c.holdTicks[id] = CastEffects.ticks(arg);
                }
                case Op.BUFF -> CastEffects.buff(c, id, (int) arg);
                case Op.BLAZE -> CastEffects.blaze(c, id, arg);
                case Op.CLEANSE -> CastEffects.cleanse(c, id);
                case Op.LIFT -> CastEffects.lift(c, id, arg);
                case Op.GATHER -> CastEffects.gather(c, id, arg);
                case Op.BLAST -> CastEffects.blast(c, id, arg);
                case Op.DRY -> CastEffects.dry(c, id, arg);
                case Op.DISPEL -> CastEffects.dispel(c, id, arg);
                case Op.BLINK -> CastMoves.blink(c, id, arg, false);
                case Op.RETREAT -> CastMoves.blink(c, id, arg, true);
                case Op.WARP -> CastMoves.warp(c, id, arg);
                case Op.SEND -> CastMoves.send(c, id, arg);
                case Op.HOLD -> {
                    c.holdTicks[id] = CastEffects.ticks(arg);
                    c.crouching[id] = caster.isShiftKeyDown();
                    CastEffects.tell(caster, c.eye[id] == null ? "crouch_to_release" : "crouch_to_return");
                }
                case Op.GROW -> {
                    c.waitTicks[id] = CastEffects.ticks(arg);
                    Vec3 center = CastAim.center(c, id);
                    CastEffects.send(c, id, op, arg, center, center.add(0, Math.min(3, CastAim.size(c, id) * 0.6), 0));
                }
                case Op.MIRROR, Op.ORB, Op.SHIELD, Op.TOWER, Op.WALL -> BarrierSystem.raise(PlayerCasts.BARRIERS, c, id, op, arg);
                case Op.MIRAGE -> PhantomSystem.mirage(PlayerCasts.PHANTOMS, caster, (int) arg);
                case Op.TWIN, Op.PUPPET -> PhantomSystem.summon(PlayerCasts.PHANTOMS, caster, op, arg);
                case Op.EYE -> CastMoves.openEye(c, id, arg);
                case Op.SCROLL -> ScrollItem.sing(caster);
            }
            // 가디언처럼 되받아치는 대상을 때리면 효과를 처리하는 도중에 끊길 수 있다.
            if (c.spell[id] == null) return false;
            if (c.waitTicks[id] > 0 || c.flightTicks[id] > 0 || c.holdTicks[id] > 0) return true;
        }
        return c.next[id] < spell.ops().length;
    }

    /** 이 연산을 실행하는 비용. 부를 때마다 같은 연산의 다음 비용이 커진다. */
    private static double nextCost(Casts c, int id, byte op, double arg, double repeatGrowth) {
        double cost = Op.cost(op, arg) * c.costScale[id] * c.ledger[id][op] * Form.scale(op, c.form, id, c.element[id], Growth.control(c.caster[id], c.element[id]));
        // 계산은 반복해도 비싸지지 않는다.
        if (!Op.isMath(op)) c.ledger[id][op] *= repeatGrowth;
        return cost;
    }

    /** 마나를 치르고 그만큼 성장한다. 마나가 바닥났으면 false */
    private static boolean pay(Casts c, int id, Vitals vitals, double cost) {
        ServerPlayer caster = c.caster[id];
        c.ledger[id][Op.COUNT] += cost;
        if (c.scroll[id] || caster.isCreative()) return true;
        if (!VitalsSystem.spendMana(vitals, c.vitals[id], cost)) return false;
        VitalsSystem.growMana(vitals, c.vitals[id], cost * CastEffects.danger(caster, vitals, c.vitals[id]));
        return true;
    }

    /** 마법 전체의 실행 횟수 제한. 0이면 제한이 없다. */
    static double limit(Spell spell) {
        double limit = 0;
        for (int i = 0; i < spell.ops().length; i++) if (spell.ops()[i] == Op.LIMIT) limit += spell.args()[i];
        return limit;
    }
}
