package pangch.pangchMagicMod.spell;

import net.minecraft.world.phys.Vec3;

/** 날아가는 마법끼리의 충돌. 결과는 조합표가 아니라 {@link Element}의 성질 값으로 계산하고, 부딪힌 마법은 합치지 않고 각자 값만 바꾼다. */
final class CollisionSystem {

    // 임시 값
    private static final double REACH = 0.25;
    private static final double BLOW = 0.15;
    private static final float SCATTER = 0.1f;

    // shortcut: 날아가는 마법을 모두 짝지어 본다, 한 서버에서 수백 발이 늘 날아다니면 구역으로 나눈다
    static void tick(Casts c) {
        for (int i = 0; i < c.spell.length; i++) {
            if (!isFlying(c, i)) continue;
            for (int j = i + 1; j < c.spell.length; j++) {
                // 한 사람이 잇따라 쏜 마법이 서로 지우지 않게 남의 마법과만 부딪힌다.
                if (isFlying(c, j) && c.caster[i] != c.caster[j] && c.level[i] == c.level[j] && meet(c, i, j)) clash(c, i, j);
                if (!isFlying(c, i)) break;
            }
        }
    }

    private static boolean isFlying(Casts c, int id) {
        return c.spell[id] != null && c.flightTicks[id] > 0 && c.might[id] > 0;
    }

    /** 지난 한 틱 동안 스쳤는지 */
    private static boolean meet(Casts c, int i, int j) {
        double vx = c.vx[i] - c.vx[j], vy = c.vy[i] - c.vy[j], vz = c.vz[i] - c.vz[j];
        double x = c.x[i] - c.x[j] - vx, y = c.y[i] - c.y[j] - vy, z = c.z[i] - c.z[j] - vz;
        double speed = vx * vx + vy * vy + vz * vz;
        double at = speed == 0 ? 0 : Math.clamp(-(x * vx + y * vy + z * vz) / speed, 0, 1);
        x += vx * at;
        y += vy * at;
        z += vz * at;
        double reach = radius(c, i) + radius(c, j);
        return x * x + y * y + z * z < reach * reach;
    }

    private static double radius(Casts c, int id) {
        return REACH + Math.max(Form.now(c, id, Form.WIDTH), Form.now(c, id, Form.THICKNESS)) / 2;
    }

    private static void clash(Casts c, int i, int j) {
        Element a = c.element[i], b = c.element[j];
        double mine = power(c, i), theirs = power(c, j);
        if (a.flow > 0) blow(c, i, j, mine / (mine + theirs));
        if (b.flow > 0) blow(c, j, i, theirs / (mine + theirs));

        boolean cooled = a.heat * b.heat < 0;
        // 마력은 성질이 없어 위력만 상쇄된다.
        if (!cooled && a.life * b.life >= 0 && a != Element.MANA && b != Element.MANA) return;
        double lost = Math.min(mine, theirs);
        c.might[i] = mine == lost ? 0 : c.might[i] * (mine - lost) / mine;
        c.might[j] = theirs == lost ? 0 : c.might[j] * (theirs - lost) / theirs;
        Vec3 at = new Vec3((c.x[i] + c.x[j]) / 2, (c.y[i] + c.y[j]) / 2, (c.z[i] + c.z[j]) / 2);
        CastEffects.send(c.level[i], cooled ? EffectPayload.STEAM : EffectPayload.CLASH, mine < theirs ? b : a, lost, at, at, c.body[i]);
    }

    private static double power(Casts c, int id) {
        return Math.max(CastAim.MIN_POWER, CastAim.power(c, id)) * Form.force(c, id) * c.might[id];
    }

    /** 흐름이 있는 마법이 상대를 밀고 흩트린다. */
    private static void blow(Casts c, int by, int on, double share) {
        double strength = BLOW * c.element[by].flow * share;
        c.vx[on] += c.vx[by] * strength;
        c.vy[on] += c.vy[by] * strength;
        c.vz[on] += c.vz[by] * strength;
        c.drift[on] = Math.min(1, c.drift[on] + SCATTER * c.element[by].flow);
    }
}
