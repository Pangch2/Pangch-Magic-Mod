package pangch.pangchMagicMod.spell;

/** 완성된 마법. 연산 코드와 인자를 같은 순서로 저장한다. */
public record Spell(CraftMethod method, byte[] ops, double[] args) {

    static final int MAX_LENGTH = 1024;

    /** 마법은 유저가 만들므로 여기서 모두 검사한다. 음수나 NaN 인자는 마나를 늘릴 수 있다. */
    public Spell {
        if (ops.length != args.length || ops.length > MAX_LENGTH) throw new IllegalArgumentException("invalid spell length");
        for (int i = 0; i < ops.length; i++) {
            if (ops[i] < 0 || ops[i] >= Op.COUNT) throw new IllegalArgumentException("unknown op " + ops[i]);
            if (!(args[i] >= 0 && args[i] <= Op.MAX_ARG[ops[i]])) throw new IllegalArgumentException("invalid argument " + args[i]);
        }
    }
}
