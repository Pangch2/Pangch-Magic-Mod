package pangch.pangchMagicMod.spell;

import net.minecraft.server.level.ServerPlayer;
import pangch.pangchMagicMod.vitals.Vitals;
import pangch.pangchMagicMod.vitals.VitalsSystem;

import java.util.List;

/** 실행 중인 마법을 한 틱씩 진행한다. */
public final class CastSystem {

    /** 임시 값. 연산이 많은 마법일수록 느려지고, 마법 하나가 한 틱을 독차지하지 못한다. */
    static final int OPS_PER_TICK = 4;
    /** 임시 값. 익숙하지 않은 룬의 구절 길이 */
    static final int TICKS_PER_PHRASE = 20;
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
        if (c.chant[id] != null && caster.getMainHandItem() != c.book[id] && caster.getOffhandItem() != c.book[id]) {
            CastEffects.tellInterrupted(caster);
            return false;
        }
        if (c.bubble[id] != null) CastEffects.moveBubble(c, id);
        if (c.waitTicks[id] > 0 && --c.waitTicks[id] > 0) return true;
        Spell spell = c.spell[id];
        if (c.flightTicks[id] > 0 && !CastEffects.fly(c, id)) {
            if (c.flightTicks[id] > 0) return true;
            if (c.next[id] == spell.ops().length || spell.ops()[c.next[id]] != Op.HIT) return false;
            c.target[id] = null;
        }

        if (c.chant[id] != null) {
            if (c.phrase[id] < c.chant[id].length) {
                CastEffects.speak(c, id);
                c.waitTicks[id] = Growth.of(caster).phraseTicks(c.chant[id][c.phrase[id]]);
                c.phrase[id]++;
                return true;
            }
            List<Rune> runes = List.of(c.chant[id]);
            if (!Growth.knows(caster, runes)) {
                if (caster.getRandom().nextDouble() >= UNKNOWN_CHANCE) {
                    // 반복이 있으면 실제 소모량을 알 수 없으므로 모든 연산을 한 번씩 실행한 값으로 친다.
                    double cost = 0;
                    for (int i = 0; i < spell.ops().length; i++) cost += nextCost(c, id, spell.ops()[i], spell.args()[i], repeatGrowth);
                    pay(c, id, vitals, cost * FIZZLE_COST);
                    CastEffects.tellFizzled(caster);
                    return false;
                }
                Growth.learn(caster, runes);
            }
            CastEffects.showCircle(c, id);
            Growth.practice(caster, runes, CastEffects.danger(caster, vitals, c.vitals[id]));
            c.endChant(id);
        }

        for (int n = 0; n < OPS_PER_TICK && c.next[id] < spell.ops().length; n++) {
            byte op = spell.ops()[c.next[id]];
            double arg = spell.args()[c.next[id]];
            c.next[id]++;

            if (!pay(c, id, vitals, nextCost(c, id, op, arg, repeatGrowth))) return false;

            switch (op) {
                case Op.SELF -> c.target[id] = caster;
                case Op.LOOK -> CastEffects.look(c, id, arg);
                case Op.SHOOT -> CastEffects.shoot(c, id, arg);
                case Op.DAMAGE -> CastEffects.damage(c, id, arg);
                case Op.PUSH -> CastEffects.push(c, id, arg);
                case Op.PULL -> CastEffects.push(c, id, -arg);
                case Op.WAIT -> c.waitTicks[id] = (int) Math.round(arg * 20);
                case Op.CHECK -> {
                    if (CastEffects.target(c, id) == null) return false;
                }
                case Op.AIM -> CastEffects.aim(c, id, arg);
                case Op.HIT -> {
                    if (CastEffects.target(c, id) == null) {
                        while (c.next[id] < spell.ops().length && spell.ops()[c.next[id]] != Op.REPEAT) c.next[id]++;
                    }
                }
                case Op.REPEAT -> {
                    double limit = limit(spell);
                    if (limit == 0 || c.run[id] < limit) {
                        c.run[id]++;
                        c.next[id] = 0;
                        c.target[id] = null;
                    }
                }
            }
            // 가디언처럼 되받아치는 대상을 때리면 효과를 처리하는 도중에 끊길 수 있다.
            if (c.spell[id] == null) return false;
            if (c.waitTicks[id] > 0 || c.flightTicks[id] > 0) return true;
        }
        return c.next[id] < spell.ops().length;
    }

    /** 이 연산을 실행하는 비용. 부를 때마다 같은 연산의 다음 비용이 커진다. */
    private static double nextCost(Casts c, int id, byte op, double arg, double repeatGrowth) {
        int repeat = id * Op.COUNT + op;
        double cost = (Op.BASE_COST[op] + Op.ARG_COST[op] * arg) * c.costScale[id] * c.repeatScale[repeat];
        c.repeatScale[repeat] *= repeatGrowth;
        return cost;
    }

    /** 마나를 치르고 그만큼 성장한다. 마나가 바닥났으면 false */
    private static boolean pay(Casts c, int id, Vitals vitals, double cost) {
        ServerPlayer caster = c.caster[id];
        if (caster.isCreative()) return true;
        if (!VitalsSystem.spendMana(vitals, c.vitals[id], cost)) return false;
        VitalsSystem.growMana(vitals, c.vitals[id], cost * CastEffects.danger(caster, vitals, c.vitals[id]));
        return true;
    }

    /** 마법 전체의 실행 횟수 제한. 0이면 제한이 없다. */
    private static double limit(Spell spell) {
        double limit = 0;
        for (int i = 0; i < spell.ops().length; i++) if (spell.ops()[i] == Op.LIMIT) limit += spell.args()[i];
        return limit;
    }
}
