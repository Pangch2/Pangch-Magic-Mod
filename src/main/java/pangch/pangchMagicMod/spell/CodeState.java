package pangch.pangchMagicMod.spell;

import net.minecraft.world.entity.LivingEntity;

import java.util.Arrays;

/** 계산 연산을 쓰는 마법 하나가 기억하는 수와 대상. 크기가 정해져 있어 실행하는 동안 새로 할당하지 않는다. */
final class CodeState {

    private static final int STACK = 256;
    private static final int CALLS = 32;
    // shortcut: 표식은 최근 64개만 기억한다, 오래된 대상을 계속 들고 있는 코드가 많아지면 변수가 놓아준 표식만 다시 쓴다
    private static final int MARKS = 64;
    /** 표식을 나타내는 수의 시작. 대상이 없는 표식은 거짓으로 치므로 따로 구분한다. 보통의 계산으로는 닿지 않는 크기다. */
    private static final double MARK = 0x1p50;
    private static final double EMPTY_MARK = 0x1p51;

    /** 변수와 계산 중인 값이 함께 쌓인다. 맨 아래가 마법 전체의 변수다. */
    private final double[] stack;
    private int top;
    /** 지금 함수의 변수가 시작하는 곳 */
    private int base;
    /** 돌아갈 연산의 위치와 부른 함수의 base가 번갈아 쌓인다. */
    private final int[] calls;
    private int depth;
    private final LivingEntity[][] marks;
    /** 표식마다 x, y, z. 자리가 없으면 x가 NaN이다. */
    private final double[] places;
    private int marked;
    /** TAKE로 정한 다음 연산의 인자. 없으면 NaN이다. */
    private double taken = Double.NaN;

    CodeState() {
        stack = new double[STACK];
        calls = new int[CALLS * 2];
        marks = new LivingEntity[MARKS][];
        places = new double[MARKS * 3];
    }

    /** 갈래가 이어받을 사본 */
    CodeState(CodeState from) {
        stack = from.stack.clone();
        top = from.top;
        base = from.base;
        calls = from.calls.clone();
        depth = from.depth;
        marks = from.marks.clone();
        places = from.places.clone();
        marked = from.marked;
        taken = from.taken;
    }

    /** 다음 연산의 인자를 꺼낸다. 코드가 정하지 않았으면 연산에 적힌 값이다. */
    double take(byte op, double written) {
        if (Double.isNaN(taken)) return written;
        double arg = Math.clamp(taken, 0, Op.MAX_ARG[op]);
        taken = Double.NaN;
        return arg;
    }

    /** 계산 하나를 실행한다. 너무 깊이 부르거나 쌓아서 이어 갈 수 없으면 false */
    static boolean run(Casts c, int id, byte op, double arg) {
        if (c.code[id] == null) c.code[id] = new CodeState();
        return c.code[id].step(c, id, op, arg);
    }

    private boolean step(Casts c, int id, byte op, double arg) {
        if (top + 1 >= STACK) return false;
        int n = (int) arg;
        switch (op) {
            case Op.CONST -> stack[top++] = arg;
            case Op.LOAD -> stack[top++] = stack[base + n];
            case Op.STORE -> stack[base + n] = stack[--top];
            case Op.GLOAD -> stack[top++] = stack[n];
            case Op.GSTORE -> stack[n] = stack[--top];
            case Op.POP -> top--;
            case Op.ADD -> stack[--top - 1] += stack[top];
            case Op.SUB -> stack[--top - 1] -= stack[top];
            case Op.MUL -> stack[--top - 1] *= stack[top];
            case Op.DIV -> stack[--top - 1] /= stack[top];
            case Op.MOD -> {
                // Python처럼 나머지의 부호는 나누는 수를 따른다.
                double by = stack[--top];
                stack[top - 1] -= Math.floor(stack[top - 1] / by) * by;
            }
            case Op.NEG -> stack[top - 1] = -stack[top - 1];
            case Op.LT -> stack[--top - 1] = stack[top - 1] < stack[top] ? 1 : 0;
            case Op.LE -> stack[--top - 1] = stack[top - 1] <= stack[top] ? 1 : 0;
            case Op.EQ -> stack[--top - 1] = stack[top - 1] == stack[top] ? 1 : 0;
            case Op.NOT -> stack[top - 1] = isTrue(stack[top - 1]) ? 0 : 1;
            case Op.JUMP -> c.next[id] = n;
            case Op.UNLESS -> {
                if (!isTrue(stack[--top])) c.next[id] = n;
            }
            case Op.CALL -> {
                if (depth == calls.length) return false;
                calls[depth++] = c.next[id];
                calls[depth++] = base;
                c.next[id] = n;
            }
            case Op.ENTER -> base = top - n;
            case Op.LOCALS -> {
                if (top + n >= STACK) return false;
                Arrays.fill(stack, top, top + n, 0);
                top += n;
            }
            case Op.RETURN -> {
                double value = stack[top - 1];
                top = base;
                base = calls[--depth];
                c.next[id] = calls[--depth];
                stack[top++] = value;
            }
            case Op.TAKE -> {
                double value = stack[--top];
                taken = Double.isNaN(value) ? 0 : value;
            }
            case Op.TARGET -> restore(c, id, stack[--top]);
            case Op.MARK -> stack[top++] = mark(c, id);
            case Op.FOUND -> stack[top++] = CastAim.target(c, id) == null ? 0 : 1;
            case Op.SPAWN -> {
                int branch = c.fork(id);
                if (branch >= 0) c.ledger[branch] = c.ledger[id];
                // 정해 둔 인자는 갈래가 쓴다.
                taken = Double.NaN;
                c.next[id] = n;
            }
            case Op.SPENT -> stack[top++] = c.ledger[id][Op.COUNT];
        }
        return true;
    }

    private static boolean isTrue(double value) {
        return value != 0 && value < EMPTY_MARK;
    }

    private double mark(Casts c, int id) {
        int slot = marked++ % MARKS;
        marks[slot] = c.targets[id];
        places[slot * 3] = c.placed[id] ? c.x[id] : Double.NaN;
        places[slot * 3 + 1] = c.y[id];
        places[slot * 3 + 2] = c.z[id];
        return (CastAim.target(c, id) == null ? EMPTY_MARK : MARK) + slot;
    }

    /** 표식이 아닌 수는 아무도 가리키지 않는다. */
    private void restore(Casts c, int id, double value) {
        double slot = value - (value >= EMPTY_MARK ? EMPTY_MARK : MARK);
        boolean valid = slot >= 0 && slot < Math.min(marked, MARKS);
        c.targets[id] = valid ? marks[(int) slot] : Casts.NOBODY;
        c.placed[id] = valid && !Double.isNaN(places[(int) slot * 3]);
        if (!c.placed[id]) return;
        c.x[id] = places[(int) slot * 3];
        c.y[id] = places[(int) slot * 3 + 1];
        c.z[id] = places[(int) slot * 3 + 2];
    }
}
