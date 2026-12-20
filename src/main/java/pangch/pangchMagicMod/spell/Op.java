package pangch.pangchMagicMod.spell;

/** 기본 연산. 모든 제작 방식의 마법이 이 연산들로 변환된다. 코드는 저장되는 값이므로 바꾸지 않는다. */
public final class Op {

    /** 대상을 자신으로 바꾼다. */
    public static final byte SELF = 0;
    /** 인자(블록) 거리 안에서 바라보는 생물로 대상을 바꾼다. 없으면 대상이 사라지고 바라보는 자리만 남는다. */
    public static final byte LOOK = 1;
    /** 대상이나 바라보는 쪽으로 초당 인자(블록)의 속도로 쏜다. 맞은 생물이 대상이 되고, 빗나가면 마법이 끝난다. */
    public static final byte SHOOT = 2;
    /** 대상에게 인자만큼 피해를 준다. 속성을 입힌 마법이면 그 성질도 남긴다. */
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
    /** 마법을 처음부터 다시 실행한다. 마법 안의 LIMIT 인자를 모두 더한 횟수만큼 실행했으면 다음 연산으로 넘어간다. 자리는 그대로 남는다. */
    public static final byte REPEAT = 10;
    /** 마법의 실행 횟수를 제한한다. 놓인 위치와 상관없이 REPEAT가 읽는다. */
    public static final byte LIMIT = 11;

    /** 이후의 연산에 속성을 입힌다. 인자는 {@link Element}의 순서다. */
    public static final byte ELEMENT = 12;

    // 여럿을 대상으로 잡는 연산. 대상이 하나면 그 생물을, 아니면 정해 둔 자리를 중심으로 하고 마법을 쓴 몸은 빠진다.
    /** 중심에서 인자(블록) 안의 생물 모두를 대상으로 잡는다. SHOOT 바로 뒤에 있으면 부딪힌 자리에서 터진다. */
    public static final byte AREA = 13;
    /** 인자(블록) 거리 안에서 앞쪽 40도 안의 생물 모두를 대상으로 잡는다. */
    public static final byte CONE = 14;
    /** 바라보는 쪽으로 인자(블록)만큼 뻗은 줄기에 닿은 생물 모두를 대상으로 잡는다. */
    public static final byte RAY = 15;
    /** 대상과 같은 종인 생물을 인자(블록) 안에서 모두 대상으로 잡는다. */
    public static final byte KIN = 16;
    /** 땅을 따라 앞으로 인자(블록)만큼 자리를 옮긴다. 방향은 처음 쓸 때 정해진다. */
    public static final byte STEP = 17;
    /** 자리를 인자(블록) 안의 무작위 땅으로 옮긴다. */
    public static final byte SCATTER = 18;
    /** 중심에서 솟는 반지름 인자(블록)의 기둥에 닿은 생물 모두를 대상으로 잡는다. */
    public static final byte PILLAR = 19;
    /** 중심에 벼락을 내리고 인자(블록) 안의 생물 모두를 대상으로 잡는다. */
    public static final byte STRIKE = 20;

    // 갈래. 남은 연산을 갈래마다 따로 실행하고 비용도 따로 낸다.
    /** 앞쪽에 부채꼴로 인자만큼 갈라진다. */
    public static final byte FAN = 21;
    /** 사방으로 인자만큼 갈라진다. */
    public static final byte RING = 22;
    /** 인자만큼 갈라져 조금씩 흔들리며 잇따라 나간다. */
    public static final byte VOLLEY = 23;

    /** 이후의 투사체가 대상을 쫓아간다. */
    public static final byte HOMING = 24;
    /** 자리의 인자(블록) 위에서 투사체를 떨어뜨린다. */
    public static final byte DROP = 25;
    /** 어깨 위에 정령을 띄워 이후의 투사체를 대신 쏘게 한다. */
    public static final byte SPIRIT = 26;

    // 상태. 인자는 초다.
    public static final byte BURN = 27;
    /** 얼음에 가둬 움직이지 못하게 한다. */
    public static final byte FREEZE = 28;
    /** 기절시켜 움직이지도 마법을 쓰지도 못하게 한다. */
    public static final byte STUN = 29;
    /** 발을 묶는다. */
    public static final byte ROOT = 30;
    public static final byte BLIND = 31;
    /** 실행 중인 마법을 끊고 새 마법도 막는다. 스크롤은 막지 못한다. */
    public static final byte SILENCE = 32;
    /** 대상의 모습을 20초 동안 바꿔 공격하지 못하게 한다. 인자가 0이면 토끼, 1이면 돼지다. */
    public static final byte MORPH = 33;
    /** 대상을 현실에서 떼어 놓는다. 대상이 날뛸수록 빨리 끝난다. */
    public static final byte BANISH = 34;
    /** 대상이 남기는 발자국을 시전자에게 밝힌다. */
    public static final byte TRACK = 35;
    /** 대상의 신체 능력을 인자의 단계로 30초 동안 높인다. */
    public static final byte BUFF = 36;
    /** 대상의 몸을 불덩어리로 만든다. 불에 다치지 않고, 가까운 생물을 태운다. */
    public static final byte BLAZE = 37;
    /** 대상의 얼음과 속박을 걷어낸다. */
    public static final byte CLEANSE = 38;

    /** 대상을 인자의 세기로 띄운다. */
    public static final byte LIFT = 39;
    /** 대상을 중심으로 끌어모은다. */
    public static final byte GATHER = 40;
    /** 중심의 지형을 인자의 세기로 부순다. */
    public static final byte BLAST = 41;
    /** 중심에서 인자(블록) 안의 물을 말린다. */
    public static final byte DRY = 42;
    /** 중심에서 인자(블록) 안에 있는 남의 마법과 막을 없앤다. */
    public static final byte DISPEL = 43;

    /** 앞이 막힌 곳까지 인자(블록)만큼 순간이동한다. */
    public static final byte BLINK = 44;
    /** 뒤로 인자(블록)만큼 순간이동한다. */
    public static final byte RETREAT = 45;
    /** 대상을 스크롤에 적힌 좌표로 보낸다. 좌표가 없으면 바라보는 쪽으로 인자(블록)만큼 떨어진 땅이다. */
    public static final byte WARP = 46;
    /** 대상을 시전자가 바라보는 자리로 보낸다. 인자(블록)보다 먼 곳은 안 된다. */
    public static final byte SEND = 47;

    /** 시전자가 웅크릴 때까지 인자(초) 동안 기다린다. 웅크리지 않으면 마법이 끝난다. */
    public static final byte HOLD = 48;
    /** 인자(초) 동안 중심에서 힘을 부풀린다. */
    public static final byte GROW = 49;

    // 막
    /** 몸을 감싸 마법을 되돌린다. 인자는 초다. */
    public static final byte MIRROR = 50;
    /** 몸을 감싸 열기를 막는다. 인자는 초다. */
    public static final byte ORB = 51;
    /** 앞에서 오는 마법 아닌 공격을 막는다. 인자는 초다. */
    public static final byte SHIELD = 52;
    /** 앞에서 오는 것을 모두 막는다. 인자는 초다. */
    public static final byte TOWER = 53;
    /** 앞에 마법을 막는 벽을 12초 동안 세운다. 인자는 폭(블록)이다. */
    public static final byte WALL = 54;

    // 분신
    /** 본체를 따라 움직이고 마법의 이펙트도 함께 내는 분신을 인자만큼 만든다. */
    public static final byte MIRAGE = 55;
    /** 혼자 싸우고 마법도 쓰는 분신을 인자(초) 동안 만든다. */
    public static final byte TWIN = 56;
    /** 시키는 대로 따라다니지만 아무것도 만질 수 없는 사람을 인자(초) 동안 만든다. */
    public static final byte PUPPET = 57;

    /** 인자(블록)만큼 떨어진 하늘에 눈을 띄워 그곳을 본다. 마법이 끝나면 돌아온다. */
    public static final byte EYE = 58;
    /** 다른 손의 마법서로 스크롤을 만들거나, 주인 있는 스크롤을 누구나 쓸 수 있게 바꾼다. */
    public static final byte SCROLL = 59;

    // 계산. 코드와 노드의 변수, 조건, 반복이 쓰며 {@link CodeState}에 쌓인 수를 꺼내고 올린다. SPENT까지 모두 계산이다.
    /** 인자를 올린다. */
    public static final byte CONST = 60;
    /** 지금 함수의 인자번째 변수를 올린다. STORE는 꺼내서 넣는다. */
    public static final byte LOAD = 61;
    public static final byte STORE = 62;
    /** 마법 전체의 인자번째 변수를 올린다. GSTORE는 꺼내서 넣는다. */
    public static final byte GLOAD = 63;
    public static final byte GSTORE = 64;
    public static final byte POP = 65;
    public static final byte ADD = 66;
    public static final byte SUB = 67;
    public static final byte MUL = 68;
    public static final byte DIV = 69;
    public static final byte MOD = 70;
    public static final byte NEG = 71;
    public static final byte LT = 72;
    public static final byte LE = 73;
    public static final byte EQ = 74;
    public static final byte NOT = 75;
    /** 인자번째 연산으로 건너뛴다. 끝을 넘으면 마법이 끝난다. */
    public static final byte JUMP = 76;
    /** 꺼낸 값이 거짓이면 인자번째 연산으로 건너뛴다. */
    public static final byte UNLESS = 77;
    /** 인자번째 연산부터 시작하는 함수를 부른다. */
    public static final byte CALL = 78;
    /** 함수의 시작. 쌓인 수 가운데 위에서 인자만큼이 첫 변수가 된다. */
    public static final byte ENTER = 79;
    /** 변수 자리를 인자만큼 더 만든다. */
    public static final byte LOCALS = 80;
    /** 값 하나를 들고 부른 곳으로 돌아간다. */
    public static final byte RETURN = 81;
    /** 꺼낸 값을 다음 연산의 인자로 쓴다. */
    public static final byte TAKE = 82;
    /** 꺼낸 표식이 가리키는 대상과 자리로 되돌린다. */
    public static final byte TARGET = 83;
    /** 지금의 대상과 자리를 기억하고 그 표식을 올린다. */
    public static final byte MARK = 84;
    /** 대상이 있으면 1, 없으면 0을 올린다. */
    public static final byte FOUND = 85;
    /** 다음 연산부터는 갈래가 따로 실행하고, 본래의 마법은 인자번째 연산으로 건너뛴다. 갈래도 같은 시전으로 쳐서 반복 배율을 함께 쓴다. */
    public static final byte SPAWN = 86;
    /** 이 마법이 지금까지 쓴 마나를 올린다. */
    public static final byte SPENT = 87;

    // 형태. 이후의 연산이 이 모양으로 나간다. 정하지 않은 값은 속성의 타고난 모양을 따른다. 쓰임은 {@link Form}에 있다.
    /** 정해진 모양으로 바꾼다. 인자가 0이면 창, 1이면 칼날, 2면 구다. */
    public static final byte FORM = 88;
    /** 인자는 블록이다. BIND까지 이어진 순서가 {@link Form}에 놓이는 순서다. */
    public static final byte LENGTH = 89;
    public static final byte WIDTH = 90;
    public static final byte THICKNESS = 91;
    /** 0이면 뭉툭하고 1이면 뾰족하다. */
    public static final byte POINT = 92;
    /** 모양을 인자의 힘으로 붙잡아 덜 흐트러지게 한다. */
    public static final byte BIND = 93;

    /** 모양대로 만든 무기를 최대 인자(초) 동안 손에 쥔다. 공격 키로 찌르거나 휘두르면 맞은 생물에게, 시전 키로 던지면 부딪힌 생물에게 남은 연산을 실행한다. */
    public static final byte WIELD = 94;

    static final int COUNT = 95;
    static final double[] BASE_COST = new double[COUNT];
    static final double[] ARG_COST = new double[COUNT];
    static final double[] MAX_ARG = new double[COUNT];

    // 임시 비용. 비용 = 기본 + 인자 × 인자 비용. 기본이 0이면 무한히 커진 반복 배율과 곱해 NaN이 되므로 0을 쓰지 않는다.
    static {
        define(SELF, 0.1, 0, 0);
        define(LOOK, 0.5, 0.01, 64);
        define(SHOOT, 1, 0.02, 100);
        define(DAMAGE, 0.1, 0.5, 1_000_000);
        define(PUSH, 0.1, 1, 10);
        define(PULL, 0.1, 1, 10);
        define(WAIT, 0.1, 0, 60);
        define(CHECK, 0.2, 0, 0);
        define(AIM, 1, 0.02, 48);
        define(HIT, 0.1, 0, 0);
        define(REPEAT, 0.1, 0, 0);
        define(LIMIT, 0.1, 0, 100);

        define(ELEMENT, 0.5, 0, Element.values().length - 1);
        define(AREA, 1, 0.5, 32);
        define(CONE, 1, 0.3, 32);
        define(RAY, 1, 0.1, 64);
        define(KIN, 1, 0.1, 32);
        define(STEP, 0.3, 0.1, 16);
        define(SCATTER, 0.1, 0, 32);
        define(PILLAR, 3, 1, 16);
        define(STRIKE, 2, 1, 16);
        define(FAN, 1, 0.5, 16);
        define(RING, 1, 0.5, 36);
        define(VOLLEY, 1, 0.5, 100);
        define(HOMING, 2, 0, 0);
        define(DROP, 1, 0.05, 64);
        define(SPIRIT, 3, 0, 0);

        define(BURN, 0.1, 0.5, 60);
        define(FREEZE, 1, 2, 30);
        define(STUN, 1, 2, 30);
        define(ROOT, 1, 1, 30);
        define(BLIND, 1, 0.5, 30);
        define(SILENCE, 5, 3, 30);
        define(MORPH, 50, 0, 1);
        define(BANISH, 50, 10, 60);
        define(TRACK, 5, 0.2, 600);
        define(BUFF, 10, 10, 10);
        define(BLAZE, 5, 3, 60);
        define(CLEANSE, 3, 0, 0);

        define(LIFT, 0.1, 1, 5);
        define(GATHER, 1, 3, 5);
        define(BLAST, 20, 30, 10);
        define(DRY, 2, 1, 8);
        define(DISPEL, 20, 3, 32);
        define(BLINK, 2, 0.5, 32);
        define(RETREAT, 1, 0.3, 16);
        define(WARP, 40, 0.3, 1000);
        define(SEND, 30, 0.5, 64);
        define(HOLD, 0.1, 0, 60);
        define(GROW, 0.1, 0, 10);

        define(MIRROR, 1, 5, 60);
        define(ORB, 2, 1, 60);
        define(SHIELD, 2, 1, 60);
        define(TOWER, 4, 4, 60);
        define(WALL, 5, 5, 16);
        define(MIRAGE, 20, 1, 200);
        define(TWIN, 50, 5, 120);
        define(PUPPET, 10, 0.5, 600);
        define(EYE, 10, 0.2, 160);
        define(SCROLL, 20, 0, 0);

        define(FORM, 0.1, 0, 2);
        define(LENGTH, 0.1, 0, 8);
        define(WIDTH, 0.1, 0, 8);
        define(THICKNESS, 0.1, 0, 4);
        define(POINT, 0.1, 0, 1);
        define(BIND, 0.1, 0, 10);
        define(WIELD, 1, 0, 120);

        for (byte op = CONST; op <= SPENT; op++) define(op, 0.01, 0, Spell.MAX_LENGTH);
        MAX_ARG[CONST] = 1_000_000_000;
    }

    private static void define(byte op, double base, double perArg, double maxArg) {
        BASE_COST[op] = base;
        ARG_COST[op] = perArg;
        MAX_ARG[op] = maxArg;
    }

    static double cost(byte op, double arg) {
        return BASE_COST[op] + ARG_COST[op] * arg;
    }

    /** SHOOT와 DROP 바로 뒤에 있으면 빗나가도 마법이 이어지는 연산 */
    static boolean followsMiss(byte op) {
        return op == HIT || op == AREA || op == PILLAR || op == STRIKE || op == MARK || op == FOUND;
    }

    /** 세상에 아무 일도 하지 않는 연산 */
    static boolean isMath(byte op) {
        return op >= CONST && op <= SPENT;
    }

    /** 모양이 비용에 영향을 주는 연산 */
    static boolean usesForm(byte op) {
        return op == SHOOT || op == DROP || op == DAMAGE || op == WIELD || op == AREA || op == CONE || op == RAY || op == PILLAR || op == STRIKE || raisesBarrier(op);
    }

    static boolean raisesBarrier(byte op) {
        return op >= MIRROR && op <= WALL;
    }

    /** 쏘기 전에 겨누거나 다듬기만 하는 연산 */
    static boolean aims(byte op) {
        return op == AIM || op == LOOK || op == HOMING || op == WAIT || op == ELEMENT || op >= FORM && op <= BIND;
    }

    /** 시전자에게서 새로 시작하는 연산. 꿰뚫고 나간 갈래는 맞힌 생물에게 할 일만 하고 여기서 끝난다. */
    static boolean startsAnew(byte op) {
        return switch (op) {
            case SELF, LOOK, AIM, SHOOT, DROP, CONE, RAY, STEP, REPEAT, HOLD, FAN, RING, VOLLEY, HOMING, SPIRIT, BLINK, RETREAT,
                 MIRROR, ORB, SHIELD, TOWER, WALL, MIRAGE, TWIN, PUPPET, EYE, SCROLL, WIELD -> true;
            default -> false;
        };
    }
}
