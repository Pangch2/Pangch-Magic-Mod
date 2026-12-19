package pangch.pangchMagicMod.spell;

/** 기본 연산. 모든 제작 방식의 마법이 이 연산들로 변환된다. 코드는 저장되는 값이므로 바꾸지 않는다. */
public final class Op {

    /** 대상을 자신으로 바꾼다. */
    public static final byte SELF = 0;
    /** 인자(블록) 거리 안에서 바라보는 생물로 대상을 바꾼다. 없으면 대상이 사라진다. */
    public static final byte LOOK = 1;
    /** 대상이나 바라보는 쪽으로 초당 인자(블록)의 속도로 쏜다. 맞은 생물이 대상이 되고, 빗나가면 마법이 끝난다. */
    public static final byte SHOOT = 2;
    /** 대상에게 인자만큼 피해를 준다. */
    public static final byte DAMAGE = 3;
    /** 대상을 인자의 세기로 밀어낸다. 자신이 대상이면 바라보는 쪽으로 나아간다. */
    public static final byte PUSH = 4;
    /** 대상을 인자의 세기로 끌어당긴다. */
    public static final byte PULL = 5;
    /** 인자(초)만큼 기다린다. */
    public static final byte WAIT = 6;
    /** 안전 확인. 대상이 없으면 마법을 끝내 남은 연산의 비용을 아낀다. */
    public static final byte CHECK = 7;
    /** 자동 조준. 남을 대상으로 잡지 않았으면 인자(블록) 거리 안에서 시야 중심에 가장 가까운 생물을 대상으로 잡는다. */
    public static final byte AIM = 8;

    /** 대상이 없으면 다음 REPEAT까지 건너뛴다. SHOOT 바로 뒤에 있으면 빗나가도 마법이 끝나지 않는다. */
    public static final byte HIT = 9;
    /** 마법을 처음부터 다시 실행한다. 마법 안의 LIMIT 인자를 모두 더한 횟수만큼 실행했으면 다음 연산으로 넘어간다. */
    public static final byte REPEAT = 10;
    /** 마법의 실행 횟수를 제한한다. 놓인 위치와 상관없이 REPEAT가 읽는다. */
    public static final byte LIMIT = 11;

    // 임시 비용. 비용 = 기본 + 인자 × 인자 비용. 기본이 0이면 무한히 커진 반복 배율과 곱해 NaN이 되므로 0을 쓰지 않는다.
    //                                           SELF  LOOK  SHOOT  DAMAGE     PUSH  PULL  WAIT  CHECK  AIM   HIT   REPEAT  LIMIT
    static final double[] BASE_COST = new double[]{0.1, 0.5,  1,     0.1,       0.1,  0.1,  0.1,  0.2,   1,    0.1,  0.1,    0.1};
    static final double[] ARG_COST = new double[]{ 0,   0.01, 0.02,  0.5,       1,    1,    0,    0,     0.02, 0,    0,      0};
    static final double[] MAX_ARG = new double[]{  0,   32,   100,   1_000_000, 10,   10,   60,   0,     32,   0,    0,      100};

    static final int COUNT = BASE_COST.length;
}
