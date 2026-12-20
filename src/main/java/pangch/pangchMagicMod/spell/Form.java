package pangch.pangchMagicMod.spell;

import net.minecraft.util.Mth;

/**
 * 마법의 모양이 성능과 비용에 미치는 영향. 마법 하나의 모양은 길이, 폭, 두께(블록), 뾰족함(0~1), 붙잡는 힘이 잇따라 놓인 수이고,
 * 음수면 속성의 타고난 값을 쓴다. 이 파일의 수치는 모두 임시 값이다.
 */
public final class Form {

    static final int SIZE = 5;
    static final int LENGTH = 0;
    static final int WIDTH = 1;
    static final int THICKNESS = 2;
    static final int POINT = 3;
    private static final int BIND = 4;
    static final float NATURAL = -1;

    /** {@link Op#FORM}의 인자 순서대로 창, 칼날, 구의 길이, 폭, 두께, 뾰족함 */
    private static final float[] PRESETS = {
            2.4f, 0.15f, 0.15f, 1,
            0.6f, 2.4f, 0.1f, 0.8f,
            1, 1, 1, 0};
    /** {@link Element}의 순서대로 타고난 모양. 마력은 타고난 모양이 없어 성능이 달라지지 않는 작은 덩어리다. */
    private static final float[] NATURES = {
            0.2f, 0.2f, 0.2f, 0.5f,
            1, 0.7f, 0.7f, 0.3f,
            1, 0.3f, 0.3f, 0.9f,
            2, 0.12f, 0.12f, 1,
            0.5f, 2, 0.1f, 0.7f,
            1.5f, 0.25f, 0.25f, 0.6f};
    /** 타고난 모양에서 멀어지는 만큼 마나가 더 드는 정도. 뾰족할 때와 둥글 때가 다르면 뾰족함에 따라 그 사이가 된다. */
    private static final float[] POINTED_DIFFICULTY = {0.05f, 0.8f, 0.3f, 0.15f, 0.35f, 0.3f};
    private static final float[] ROUND_DIFFICULTY = {0.05f, 0.8f, 0.3f, 1.2f, 0.35f, 0.3f};
    /** 타고난 모양으로 돌아가려는 정도. 마력은 뜻대로 머무르고, 냉기는 굳어서 변하지 않고, 자연은 흐트러지는 대신 자란다. */
    private static final float[] LOOSENESS = {0, 0.08f, 0, 0.06f, 0.06f, 0};
    /** 쥐고 있으면 날아갈 때보다 천천히 흐트러진다. */
    private static final float HELD_LOOSENESS = 0.1f;
    private static final float BIND_HOLD = 0.04f;
    private static final float BIND_COST = 0.15f;
    /** 자연이 다 자라는 데 걸리는 틱과, 갓 만들었을 때의 크기 */
    private static final float GROWING_TICKS = 20;
    private static final float SEED = 0.3f;
    /** 자연을 다 자란 채로 만드는 붙잡는 힘 */
    private static final float FULL_GROWN_BIND = 5;

    /** 모양을 정하는 연산을 모양에 적는다. */
    static void set(float[] form, int id, byte op, double arg) {
        if (op == Op.FORM) System.arraycopy(PRESETS, (int) arg * 4, form, id * SIZE, 4);
        else form[id * SIZE + op - Op.LENGTH] = (float) arg;
    }

    private static float natural(Element element, int part) {
        return NATURES[element.ordinal() * 4 + part];
    }

    private static float wanted(float[] form, int id, Element element, int part) {
        float value = form[id * SIZE + part];
        if (value < 0) return natural(element, part);
        return part == POINT ? value : Math.max(0.05f, value);
    }

    private static float bind(float[] form, int id) {
        return Math.max(0, form[id * SIZE + BIND]);
    }

    /** 흐트러지거나 자란 정도까지 반영한 지금의 값 */
    static float now(Casts c, int id, int part) {
        Element element = c.element[id];
        float wanted = wanted(c.form, id, element, part);
        if (element != Element.NATURE) return Mth.lerp(c.drift[id], wanted, natural(element, part));
        return part == POINT ? wanted : wanted * Mth.lerp(c.drift[id], 1, SEED);
    }

    /** 만들기 어려운 정도. 타고난 모양이면 0이다. */
    private static float strain(float[] form, int id, Element element) {
        float distance = 0;
        for (int part = LENGTH; part <= THICKNESS; part++) {
            distance += (float) Math.abs(Math.log(wanted(form, id, element, part) / natural(element, part))) / 3;
        }
        float point = wanted(form, id, element, POINT);
        distance += Math.abs(point - natural(element, POINT));
        return distance * Mth.lerp(point, ROUND_DIFFICULTY[element.ordinal()], POINTED_DIFFICULTY[element.ordinal()]);
    }

    /** 쥐고 있는 동안 초마다 드는 마나. 바람은 멈춰 있으려 하지 않아 세 배로 친다. */
    static double upkeep(Casts c, int id) {
        Element element = c.element[id];
        double difficulty = Mth.lerp(now(c, id, POINT), ROUND_DIFFICULTY[element.ordinal()], POINTED_DIFFICULTY[element.ordinal()]) * (element == Element.WIND ? 3 : 1);
        return (0.3 + 2 * difficulty) * cost(c.form, id, element, Growth.control(c.caster[id], element));
    }

    static boolean isShaped(float[] form, int id) {
        for (int part = LENGTH; part <= POINT; part++) if (form[id * SIZE + part] >= 0) return true;
        return false;
    }

    /** 막의 두께가 보통의 몇 배인지. 두꺼울수록 잘 버티고 그만큼 비싸다. */
    static double thickness(float[] form, int id, Element element) {
        return isShaped(form, id) ? Math.clamp(wanted(form, id, element, THICKNESS) / 0.3, 0.2, 5) : 1;
    }

    /** 이 연산의 비용이 모양 때문에 몇 배가 되는지 */
    static double scale(byte op, float[] form, int id, Element element, double control) {
        if (!Op.usesForm(op)) return 1;
        if (!Op.raisesBarrier(op)) return cost(form, id, element, control);
        // 바람은 막처럼 멈춘 모양을 싫어한다.
        return cost(form, id, element, element == Element.WIND ? control * 3 : control) * thickness(form, id, element);
    }

    static double cost(float[] form, int id, Element element, double control) {
        return 1 + strain(form, id, element) * control + BIND_COST * bind(form, id);
    }

    /** 새로 만든 모양이 얼마나 빨리 흐트러질지 정한다. */
    static void shape(Casts c, int id) {
        Element element = c.element[id];
        float bind = bind(c.form, id);
        if (element == Element.NATURE) {
            c.drift[id] = Math.max(0, 1 - bind / FULL_GROWN_BIND);
            c.loosening[id] = -1 / GROWING_TICKS;
            return;
        }
        c.drift[id] = 0;
        double control = Growth.control(c.caster[id], element);
        c.loosening[id] = (float) Math.max(0, LOOSENESS[element.ordinal()] * strain(c.form, id, element) * control - BIND_HOLD * bind);
    }

    /** 한 틱만큼 흐트러지거나 자란다. */
    static void loosen(Casts c, int id, boolean held) {
        float by = c.loosening[id];
        c.drift[id] = Math.clamp(c.drift[id] + (held && by > 0 ? by * HELD_LOOSENESS : by), 0, 1);
    }

    /** 휘두르지 않고 찌르는 모양인지 */
    static boolean thrusts(Casts c, int id) {
        return thrust(c, id) > sweep(c, id);
    }

    // ---- 성능. 속도, 관통, 범위, 피해를 나눠 가지므로 하나가 좋아지면 다른 것이 나빠진다. ----

    /** 뾰족하고 길수록 1에 가깝다. */
    private static float thrust(Casts c, int id) {
        float slender = now(c, id, LENGTH) / Mth.sqrt(now(c, id, WIDTH) * now(c, id, THICKNESS));
        return now(c, id, POINT) * Math.max(0, (slender - 1) / (slender + 1));
    }

    /** 얇고 넓을수록 1에 가깝다. */
    private static float sweep(Casts c, int id) {
        float flat = now(c, id, WIDTH) / now(c, id, THICKNESS);
        return Math.max(0, (flat - 1) / (flat + 4));
    }

    /** 둥글수록 1에 가깝다. */
    private static float burst(Casts c, int id) {
        float length = now(c, id, LENGTH);
        float width = now(c, id, WIDTH);
        float thickness = now(c, id, THICKNESS);
        return Math.max(0, 1 - 2 * now(c, id, POINT)) * Math.min(length, Math.min(width, thickness)) / Math.max(length, Math.max(width, thickness));
    }

    /** 속도 배율. 얼음은 무거워서 느리다. */
    static double speed(Casts c, int id) {
        return (1 + 0.8 * thrust(c, id) + 0.3 * sweep(c, id) - 0.4 * burst(c, id)) * (c.element[id] == Element.ICE ? 0.85 : 1);
    }

    /** 처음 맞힌 생물 뒤로 더 맞힐 수 있는 수. 얼음은 부딪히며 깨져서 덜 꿰뚫는다. */
    static int pierce(Casts c, int id) {
        float reach = thrust(c, id) * (1 + now(c, id, LENGTH)) + sweep(c, id) * now(c, id, WIDTH);
        return Math.round(c.element[id] == Element.ICE ? reach / 2 : reach);
    }

    /** 범위와 막의 크기 배율. 정하지 않은 모양은 적힌 크기 그대로다. */
    static double spread(Casts c, int id) {
        return isShaped(c.form, id) ? 1 + 0.5 * burst(c, id) + 0.3 * sweep(c, id) - 0.5 * thrust(c, id) : 1;
    }

    /** 생물에 닿는 넓이. 크고 굵을수록 온도와 전기가 많이 옮는다. */
    static double contact(Casts c, int id) {
        return isShaped(c.form, id) ? Math.clamp(2 * Math.cbrt(now(c, id, LENGTH) * now(c, id, WIDTH) * now(c, id, THICKNESS)), 0.6, 2) : 1;
    }

    /** 피해 배율 */
    static double force(Casts c, int id) {
        double spread = Math.sqrt(Math.max(1, now(c, id, LENGTH) * now(c, id, WIDTH) * now(c, id, THICKNESS)));
        double grown = c.element[id] == Element.NATURE ? 1 - 0.5 * c.drift[id] : 1;
        return grown / ((1 + 0.05 * pierce(c, id)) * (1 + 0.3 * sweep(c, id)) * spread);
    }
}
