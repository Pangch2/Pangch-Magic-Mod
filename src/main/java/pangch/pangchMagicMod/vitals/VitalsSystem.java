package pangch.pangchMagicMod.vitals;

public final class VitalsSystem {

    public static final double MAX = 1_000_000;
    /** 임시 값. 쓴 마나 중 최대치로 쌓이는 비율 */
    private static final double MANA_GROWTH = 0.01;
    // 임시 값: 명상
    /** 명상 중 마나 회복이 3배에서 6배까지 빨라지는 데 걸리는 시간 */
    static final int FOCUS_TICKS = 5 * 60 * 20;
    static final int MAX_FOCUS_TICKS = 4 * FOCUS_TICKS;
    /** 쉬지 않고 명상할 때 영구히 오르는 초당 마나 회복량의 한계 */
    static final double MANA_REGEN_GROWTH = 0.05;
    /** 명상 중 초당 생명력 회복 비율 */
    private static final double MEDITATION_LIFE = 0.01;
    static final int WEAK_TICKS = 5 * 60 * 20;
    private static final double WEAK_SCALE = 0.5;
    private static final double SECONDS_PER_TICK = 1 / 20.0;

    public static void tick(Vitals v) {
        for (int id = 0; id < v.maxMana.length; id++) {
            // 고갈되면 회복하지 않는다. 회복하면 0이 된 틱에 죽지 않고 되살아난다. 빈 자리도 여기서 걸러진다.
            if (isDepleted(v, id)) continue;
            double manaRegen = v.manaRegen[id];
            double lifeRegen = v.lifeRegen[id];
            if (v.meditating[id]) {
                double focus = (double) v.focusTicks[id] / FOCUS_TICKS;
                manaRegen *= 3 + 3 * Math.min(1, focus);
                lifeRegen += MEDITATION_LIFE;
                // 오래 할수록 적게 오른다. 쉬지 않고 다시 시작해도 focus가 남아 있어 소용없다.
                v.manaRegen[id] += MANA_REGEN_GROWTH / FOCUS_TICKS * Math.exp(-focus);
                if (v.focusTicks[id] < MAX_FOCUS_TICKS) v.focusTicks[id]++;
            } else if (v.focusTicks[id] > 0) {
                v.focusTicks[id]--;
            }
            v.mana[id] = Math.min(v.mana[id] + manaRegen * SECONDS_PER_TICK, maxMana(v, id));
            v.life[id] = Math.min(v.life[id] + (lifeRegen * v.maxLife[id] + v.baseLifeRegen[id]) * SECONDS_PER_TICK, maxLife(v, id));
            if (v.weakTicks[id] > 0) v.weakTicks[id]--;
        }
    }

    /** 비용을 치른다. 모자라면 남은 마나를 모두 쓰고 false를 준다. */
    public static boolean spendMana(Vitals v, int id, double cost) {
        v.mana[id] = Math.max(0, v.mana[id] - cost);
        return v.mana[id] > 0;
    }

    /** 쓴 마나가 많을수록 최대 마나가 는다. */
    public static void growMana(Vitals v, int id, double effort) {
        v.maxMana[id] = Math.min(MAX, v.maxMana[id] + effort * MANA_GROWTH);
    }

    public static boolean isDepleted(Vitals v, int id) {
        return v.mana[id] <= 0 || v.life[id] <= 0;
    }

    /** 부활 후 일시적 감소를 반영한 최대 마나 */
    public static double maxMana(Vitals v, int id) {
        return v.weakTicks[id] > 0 ? v.maxMana[id] * WEAK_SCALE : v.maxMana[id];
    }

    /** 부활 후 일시적 감소를 반영한 최대 생명력 */
    public static double maxLife(Vitals v, int id) {
        return v.weakTicks[id] > 0 ? v.maxLife[id] * WEAK_SCALE : v.maxLife[id];
    }

    public static void refill(Vitals v, int id) {
        v.mana[id] = maxMana(v, id);
        v.life[id] = maxLife(v, id);
    }

    public static void weaken(Vitals v, int id) {
        v.weakTicks[id] = WEAK_TICKS;
        refill(v, id);
    }
}
