package pangch.pangchMagicMod.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * 노드 방식의 조각. 조각들의 목록이 마법 하나이고, 맨 앞의 시작 조각부터 이어진 순서로 실행한다.
 *
 * @param x      책상 위의 자리
 * @param next   다음 조각의 위치. 없으면 -1
 * @param inside 조건이나 반복 안에서 실행할 조각의 위치. 없으면 -1
 */
public record Node(Kind kind, double value, int x, int y, int next, int inside) {

    public static final int MAX_NODES = 64;
    /** 조각을 늘어놓는 간격 */
    public static final int ROW = 22;
    public static final int INDENT = 10;
    private static final int ROWS = 8;
    private static final int COLUMN = 100;

    public enum Kind implements StringRepresentable {
        START(Op.JUMP),
        SELF(Op.SELF), LOOK(Op.LOOK, 20), AIM(Op.AIM, 16),
        SHOOT(Op.SHOOT, 20), HOMING(Op.HOMING), AREA(Op.AREA, 3), CONE(Op.CONE, 8), RAY(Op.RAY, 16), PILLAR(Op.PILLAR, 2), STRIKE(Op.STRIKE, 3),
        STEP(Op.STEP, 2), SCATTER(Op.SCATTER, 4), FAN(Op.FAN, 3), RING(Op.RING, 8), VOLLEY(Op.VOLLEY, 5),
        DAMAGE(Op.DAMAGE, 4), PUSH(Op.PUSH, 1), PULL(Op.PULL, 1), LIFT(Op.LIFT, 0.5), BURN(Op.BURN, 3), FREEZE(Op.FREEZE, 2), STUN(Op.STUN, 2), ROOT(Op.ROOT, 3),
        FIRE(Element.FIRE), ICE(Element.ICE), LIGHTNING(Element.LIGHTNING), WIND(Element.WIND), NATURE(Element.NATURE),
        SPEAR(Op.FORM, 0, 0), BLADE(Op.FORM, 1, 0), SPHERE(Op.FORM, 2, 0),
        LENGTH(Op.LENGTH, 2), WIDTH(Op.WIDTH, 2), THICKNESS(Op.THICKNESS, 0.2), POINT(Op.POINT, 1), BIND(Op.BIND, 3),
        BLINK(Op.BLINK, 8), RETREAT(Op.RETREAT, 5), SHIELD(Op.SHIELD, 5), ORB(Op.ORB, 5), REFLECT(Op.MIRROR, 1),
        WAIT(Op.WAIT, 1), HOLD(Op.HOLD, 10), WIELD(Op.WIELD, 30),
        /** 대상이 있으면 안쪽을 실행한다. 발사 바로 뒤에 두면 빗나가도 마법이 끝나지 않는다. */
        HIT(Op.HIT), MISS(Op.HIT),
        LOOP(Op.REPEAT, 3, 1000), SPENT(Op.SPENT, 50, 1_000_000), STOP(Op.LIMIT),
        // 여기부터는 스크롤에 담긴 마법을 볼 때만 나온다.
        CHECK(Op.CHECK), DROP(Op.DROP, 20), SPIRIT(Op.SPIRIT), KIN(Op.KIN, 16), GATHER(Op.GATHER, 1),
        BLIND(Op.BLIND, 3), SILENCE(Op.SILENCE, 3), RABBIT(Op.MORPH, 0, 0), PIG(Op.MORPH, 1, 0), BANISH(Op.BANISH, 10), TRACK(Op.TRACK, 30),
        BUFF(Op.BUFF, 1), BLAZE(Op.BLAZE, 10), CLEANSE(Op.CLEANSE), BLAST(Op.BLAST, 2), DRY(Op.DRY, 4), DISPEL(Op.DISPEL, 5), GROW(Op.GROW, 1),
        WARP(Op.WARP, 100), SEND(Op.SEND, 32), TOWER(Op.TOWER, 5), WALL(Op.WALL, 3), MIRAGE(Op.MIRAGE, 10), TWIN(Op.TWIN, 10), PUPPET(Op.PUPPET, 60),
        EYE(Op.EYE, 48), SCROLL(Op.SCROLL);

        private final byte op;
        /** 처음 놓았을 때의 수. 수를 정하는 조각이 아니면 연산에 그대로 쓴다. */
        public final double initial;
        public final double max;
        /** 수를 정할 수 있는지 */
        public final boolean adjustable;

        Kind(byte op) {
            this(op, 0, 0);
        }

        Kind(Element element) {
            this(Op.ELEMENT, element.ordinal(), 0);
        }

        Kind(byte op, double initial) {
            this(op, initial, Op.MAX_ARG[op]);
        }

        Kind(byte op, double initial, double max) {
            this.op = op;
            this.initial = initial;
            this.max = max;
            adjustable = max > 0;
        }

        /** 노드로 짤 때 쓸 수 있는 조각인지 */
        public boolean craftable() {
            return ordinal() <= STOP.ordinal();
        }

        /** 안쪽에 다른 조각을 이을 수 있는지 */
        public boolean hasInside() {
            return this == HIT || this == MISS || this == LOOP || this == SPENT;
        }

        /** 대상에게 작용하는 조각. 쉬운 방식이라 안전 확인이 함께 들어간다. */
        private boolean needsTarget() {
            return ordinal() >= DAMAGE.ordinal() && ordinal() <= ROOT.ordinal();
        }

        /** 조각에 새기는 문양. 시작 조각에는 없다. */
        public @Nullable Rune rune() {
            return this == START ? null : Rune.of(op, initial);
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public Component displayName() {
            return Component.translatable("node.pangch-magic-mod." + getSerializedName());
        }

        public Component description() {
            return Component.translatable("node.pangch-magic-mod." + getSerializedName() + ".desc");
        }
    }

    private static final Codec<Node> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            StringRepresentable.fromEnum(Kind::values).fieldOf("kind").forGetter(Node::kind),
            Codec.DOUBLE.fieldOf("value").forGetter(Node::value),
            Codec.INT.fieldOf("x").forGetter(Node::x),
            Codec.INT.fieldOf("y").forGetter(Node::y),
            Codec.INT.fieldOf("next").forGetter(Node::next),
            Codec.INT.fieldOf("inside").forGetter(Node::inside)
    ).apply(instance, Node::new));
    /** 크리에이티브 모드의 유저는 아이템의 데이터를 마음대로 보낼 수 있으므로 읽을 때마다 검사한다. 이어진 선이 돌고 있으면 변환이 끝나지 않는다. */
    public static final Codec<List<Node>> LIST_CODEC = CODEC.listOf(0, MAX_NODES).validate(
            nodes -> nodes.isEmpty() || isValid(nodes) ? DataResult.success(nodes) : DataResult.error(() -> "invalid nodes"));
    public static final StreamCodec<FriendlyByteBuf, List<Node>> LIST_STREAM_CODEC = StreamCodec.<FriendlyByteBuf, Node>of((buf, node) -> {
        buf.writeEnum(node.kind);
        buf.writeDouble(node.value);
        buf.writeShort(node.x);
        buf.writeShort(node.y);
        buf.writeByte(node.next);
        buf.writeByte(node.inside);
    }, buf -> new Node(buf.readEnum(Kind.class), buf.readDouble(), buf.readShort(), buf.readShort(), buf.readByte(), buf.readByte()))
            .apply(ByteBufCodecs.<FriendlyByteBuf, Node>list(MAX_NODES))
            .map(nodes -> {
                if (!nodes.isEmpty() && !isValid(nodes)) throw new DecoderException("invalid nodes");
                return nodes;
            }, nodes -> nodes);

    public static Node of(Kind kind, int x, int y) {
        return new Node(kind, kind.initial, x, y, -1, -1);
    }

    public Node withValue(double newValue) {
        return new Node(kind, newValue, x, y, next, inside);
    }

    public Node at(int newX, int newY) {
        return new Node(kind, value, newX, newY, next, inside);
    }

    public Node linked(int newNext, int newInside) {
        return new Node(kind, value, x, y, newNext, newInside);
    }

    /** 유저가 보낸 조각들이 올바른지. 조각마다 들어오는 선이 하나뿐이고 도는 곳이 없어야 한다. */
    public static boolean isValid(List<Node> nodes) {
        if (nodes.isEmpty() || nodes.size() > MAX_NODES) return false;
        boolean[] entered = new boolean[nodes.size()];
        for (int i = 0; i < nodes.size(); i++) {
            Node node = nodes.get(i);
            if ((node.kind == Kind.START) != (i == 0) || !node.kind.craftable()) return false;
            if (!(node.kind.adjustable ? node.value >= 0 && node.value <= node.kind.max : node.value == node.kind.initial)) return false;
            if (node.inside != -1 && !node.kind.hasInside()) return false;
            for (int link : new int[]{node.next, node.inside}) {
                if (link == -1) continue;
                if (link < 1 || link >= nodes.size() || entered[link]) return false;
                entered[link] = true;
            }
        }
        // 이어지지 않은 곳에서 저희끼리 도는 조각도 막는다. 들어오는 선이 없는 조각에서 모두 닿아야 한다.
        int reached = 0;
        for (int i = 0; i < nodes.size(); i++) if (!entered[i]) reached += count(nodes, i);
        return reached == nodes.size();
    }

    private static int count(List<Node> nodes, int index) {
        return index == -1 ? 0 : 1 + count(nodes, nodes.get(index).next) + count(nodes, nodes.get(index).inside);
    }

    /** 코드와 화면에 쓰는 수. 정수이면 소수점을 붙이지 않는다. */
    public String amount() {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
    }

    // ---- 연산으로 ----

    /** 올바른 조각들을 연산으로 바꾼다. 시작에서 이어지지 않은 조각은 빠진다. */
    public static Spell compile(List<Node> nodes) {
        return new Compiler(nodes).compile();
    }

    private static final class Compiler {
        final List<Node> nodes;
        byte[] ops = new byte[32];
        double[] args = new double[32];
        int size;
        /** 반복마다 남은 횟수를 세는 변수 */
        int counters;

        Compiler(List<Node> nodes) {
            this.nodes = nodes;
        }

        Spell compile() {
            int reserve = emit(Op.LOCALS, 0);
            follow(nodes.getFirst().next);
            args[reserve] = counters;
            return new Spell(CraftMethod.NODE, Arrays.copyOf(ops, size), Arrays.copyOf(args, size));
        }

        int emit(byte op, double arg) {
            if (size == ops.length) {
                ops = Arrays.copyOf(ops, size * 2);
                args = Arrays.copyOf(args, size * 2);
            }
            ops[size] = op;
            args[size] = arg;
            return size++;
        }

        void follow(int index) {
            for (int i = index; i != -1; i = nodes.get(i).next) {
                Node node = nodes.get(i);
                switch (node.kind) {
                    case HIT, MISS -> {
                        emit(Op.FOUND, 0);
                        if (node.kind == Kind.MISS) emit(Op.NOT, 0);
                        inside(node);
                    }
                    case SPENT -> {
                        emit(Op.CONST, node.value);
                        emit(Op.SPENT, 0);
                        emit(Op.LE, 0);
                        inside(node);
                    }
                    case LOOP -> {
                        int counter = counters++;
                        emit(Op.CONST, node.value);
                        emit(Op.GSTORE, counter);
                        int start = emit(Op.CONST, 0);
                        emit(Op.GLOAD, counter);
                        emit(Op.LT, 0);
                        int exit = emit(Op.UNLESS, 0);
                        emit(Op.GLOAD, counter);
                        emit(Op.CONST, 1);
                        emit(Op.SUB, 0);
                        emit(Op.GSTORE, counter);
                        follow(node.inside);
                        emit(Op.JUMP, start);
                        args[exit] = size;
                    }
                    case STOP -> emit(Op.JUMP, Spell.MAX_LENGTH);
                    default -> {
                        if (node.kind.needsTarget()) emit(Op.CHECK, 0);
                        emit(node.kind.op, node.value);
                    }
                }
            }
        }

        private void inside(Node node) {
            int skip = emit(Op.UNLESS, 0);
            follow(node.inside);
            args[skip] = size;
        }
    }

    // ---- 다른 방식과의 변환 ----

    public static List<Node> fromRunes(List<Rune> runes) {
        return from(Rune.compile(runes));
    }

    /** 룬으로 만들었거나 이름난 마법을 조각으로 옮긴다. 반복은 처음부터 REPEAT까지를 감싸고, HIT은 그 뒤를 안에 넣는다. */
    public static List<Node> from(Spell spell) {
        List<Node> nodes = new ArrayList<>(List.of(of(Kind.START, 0, 0)));
        int parent = 0;
        int loop = -1;
        for (byte op : spell.ops()) {
            if (op != Op.REPEAT) continue;
            double limit = CastSystem.limit(spell);
            loop = parent = append(nodes, 0, false, Kind.LOOP, limit == 0 ? Kind.LOOP.max : limit);
            break;
        }
        boolean inside = loop != -1;
        for (int i = 0; i < spell.ops().length; i++) {
            byte op = spell.ops()[i];
            if (op == Op.REPEAT && loop != -1) {
                parent = loop;
                loop = -1;
                inside = false;
            }
            // 룬의 안전 확인은 조각에 이미 들어 있고, 제한은 반복 조각의 횟수가 되었다.
            if (op == Op.REPEAT || op == Op.LIMIT || op == Op.CHECK && spell.method() == CraftMethod.RUNE) continue;
            for (Kind kind : Kind.values()) {
                if (kind.op != op || !kind.adjustable && kind.initial != spell.args()[i]) continue;
                parent = append(nodes, parent, inside, kind, kind.adjustable ? spell.args()[i] : kind.initial);
                inside = kind.hasInside();
                break;
            }
        }
        return nodes;
    }

    private static int append(List<Node> nodes, int parent, boolean inside, Kind kind, double value) {
        int index = nodes.size();
        Node from = nodes.get(parent);
        // 코드처럼 안쪽을 들여 써서 여덟 개씩 세로로 늘어놓는다.
        int indent = from.x - parent / ROWS * COLUMN + (inside ? INDENT : 0);
        nodes.add(of(kind, index / ROWS * COLUMN + indent, index % ROWS * ROW).withValue(value));
        nodes.set(parent, inside ? from.linked(from.next, index) : from.linked(index, from.inside));
        return index;
    }

    /**
     * 조각을 코드로 옮긴다.
     *
     * @param checked 조각에 든 안전 확인까지 옮긴다. 필요 없으면 직접 지워야 낭비가 준다. 이름난 마법에는 그런 확인이 없다.
     */
    public static String toCode(List<Node> nodes, boolean checked) {
        StringBuilder code = new StringBuilder("target = None\n");
        write(nodes, nodes.getFirst().next, "", checked, code);
        return code.toString();
    }

    private static void write(List<Node> nodes, int index, String indent, boolean checked, StringBuilder code) {
        for (int i = index; i != -1; i = nodes.get(i).next) {
            Node node = nodes.get(i);
            String number = node.amount();
            if (checked && node.kind.needsTarget()) code.append(indent).append("if not target: stop()\n");
            code.append(indent).append(switch (node.kind) {
                case HIT -> "if target:";
                case MISS -> "if not target:";
                case LOOP -> "for i in range(" + number + "):";
                case SPENT -> "if spent() >= " + number + ":";
                case STOP -> "stop()";
                case CHECK -> "if not target: stop()";
                case PIG -> "pig(target)";
                case SCROLL -> "# " + Component.translatable("gui.pangch-magic-mod.no_function").getString();
                case FIRE, ICE, LIGHTNING, WIND, NATURE -> "element(\"" + Code.ELEMENTS.get((int) node.value) + "\")";
                case SPEAR, BLADE, SPHERE -> "shape(\"" + Code.FORMS.get((int) node.value) + "\")";
                default -> {
                    Code.Function function = Code.function(node.kind.op);
                    String args = switch (function.takes()) {
                        case NOTHING -> "";
                        case AMOUNT -> number;
                        case TARGET -> "target";
                        default -> "target, " + number;
                    };
                    yield (function.marks() ? "target = " : "") + function.name() + "(" + args + ")";
                }
            }).append('\n');
            if (!node.kind.hasInside()) continue;
            if (node.inside == -1) code.append(indent).append("    pass\n");
            else write(nodes, node.inside, indent + "    ", checked, code);
        }
    }
}
