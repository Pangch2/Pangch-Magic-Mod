package pangch.pangchMagicMod.spell;

import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/** 텍스트 방식. Python 문법으로 쓴 코드를 연산으로 바꾼다. 실제 Python을 실행하지 않고 정해 둔 문법만 읽는다. */
public final class Code {

    public static final int MAX_LENGTH = 4000;
    /** 괄호와 블록이 겹칠 수 있는 깊이. 해석하는 쪽의 스택이 넘치지 않게 한다. */
    private static final int MAX_DEPTH = 24;
    private static final int MAX_VARIABLES = 100;
    private static final Set<String> KEYWORDS = Set.of("if", "elif", "else", "while", "for", "in", "range", "def", "return", "break", "continue", "pass",
            "and", "or", "not", "True", "False", "None");
    private static final Set<String> ASSIGNMENTS = Set.of("=", "+=", "-=", "*=", "/=");
    private static final Set<String> COMPARISONS = Set.of("<", "<=", ">", ">=", "==", "!=");
    /** 코드에 쓰는 속성의 이름. {@link Element}와 순서가 같다. */
    static final List<String> ELEMENTS = List.of("마력", "화염", "냉기", "전격", "바람", "자연");
    /** 코드에 쓰는 모양의 이름. {@link Op#FORM}의 인자와 순서가 같다. */
    static final List<String> FORMS = List.of("창", "칼날", "구");
    private static final List<String> ENGLISH_FORMS = List.of("spear", "blade", "sphere");

    /** 함수가 받는 값 */
    public enum Takes {
        NOTHING(""), AMOUNT("n"), TARGET("target"), BOTH("target, n"), LAUNCH("target, def, n"), TEXT("\"...\"");

        /** 코드에 쓰는 모양이라 번역하지 않는다. */
        final String signature;

        Takes(String signature) {
            this.signature = signature;
        }
    }

    /**
     * 연산 하나를 부르는 함수
     *
     * @param amount 수를 생략했을 때의 값. 수를 받지 않으면 그대로 연산의 인자가 된다.
     * @param marks  잡은 대상이나 자리를 돌려주는지
     */
    public record Function(String name, byte op, Takes takes, double amount, boolean marks) {

        public String usage() {
            return name + "(" + takes.signature + ")";
        }

        /** 이 룬을 배워야 쓸 수 있다. 없으면 누구나 쓴다. */
        public @Nullable Rune rune() {
            return Rune.of(op, amount);
        }

        public Component description() {
            return Component.translatable("function.pangch-magic-mod." + name);
        }
    }

    public static final List<Function> FUNCTIONS = List.of(
            new Function("me", Op.SELF, Takes.NOTHING, 0, true),
            new Function("look", Op.LOOK, Takes.AMOUNT, 20, true),
            new Function("aim", Op.AIM, Takes.AMOUNT, 16, true),
            new Function("shoot", Op.SHOOT, Takes.LAUNCH, 20, true),
            new Function("drop", Op.DROP, Takes.LAUNCH, 20, true),
            new Function("area", Op.AREA, Takes.BOTH, 3, true),
            new Function("cone", Op.CONE, Takes.AMOUNT, 8, true),
            new Function("ray", Op.RAY, Takes.AMOUNT, 16, true),
            new Function("pillar", Op.PILLAR, Takes.BOTH, 2, true),
            new Function("strike", Op.STRIKE, Takes.BOTH, 3, true),
            new Function("kin", Op.KIN, Takes.BOTH, 16, true),
            new Function("step", Op.STEP, Takes.AMOUNT, 2, true),
            new Function("scatter", Op.SCATTER, Takes.BOTH, 4, true),
            new Function("element", Op.ELEMENT, Takes.TEXT, 0, false),
            new Function("shape", Op.FORM, Takes.TEXT, 0, false),
            new Function("length", Op.LENGTH, Takes.AMOUNT, 2, false),
            new Function("width", Op.WIDTH, Takes.AMOUNT, 2, false),
            new Function("thickness", Op.THICKNESS, Takes.AMOUNT, 0.2, false),
            new Function("point", Op.POINT, Takes.AMOUNT, 1, false),
            new Function("bind", Op.BIND, Takes.AMOUNT, 3, false),
            new Function("damage", Op.DAMAGE, Takes.BOTH, 4, false),
            new Function("push", Op.PUSH, Takes.BOTH, 1, false),
            new Function("pull", Op.PULL, Takes.BOTH, 1, false),
            new Function("lift", Op.LIFT, Takes.BOTH, 0.5, false),
            new Function("gather", Op.GATHER, Takes.BOTH, 1, false),
            new Function("burn", Op.BURN, Takes.BOTH, 3, false),
            new Function("freeze", Op.FREEZE, Takes.BOTH, 2, false),
            new Function("stun", Op.STUN, Takes.BOTH, 2, false),
            new Function("root", Op.ROOT, Takes.BOTH, 3, false),
            new Function("blind", Op.BLIND, Takes.BOTH, 3, false),
            new Function("silence", Op.SILENCE, Takes.BOTH, 3, false),
            new Function("rabbit", Op.MORPH, Takes.TARGET, 0, false),
            new Function("pig", Op.MORPH, Takes.TARGET, 1, false),
            new Function("banish", Op.BANISH, Takes.BOTH, 10, false),
            new Function("track", Op.TRACK, Takes.BOTH, 30, false),
            new Function("buff", Op.BUFF, Takes.BOTH, 1, false),
            new Function("blaze", Op.BLAZE, Takes.BOTH, 10, false),
            new Function("cleanse", Op.CLEANSE, Takes.TARGET, 0, false),
            new Function("blast", Op.BLAST, Takes.BOTH, 2, false),
            new Function("dry", Op.DRY, Takes.BOTH, 4, false),
            new Function("dispel", Op.DISPEL, Takes.BOTH, 5, false),
            new Function("blink", Op.BLINK, Takes.AMOUNT, 8, false),
            new Function("retreat", Op.RETREAT, Takes.AMOUNT, 5, false),
            new Function("warp", Op.WARP, Takes.BOTH, 100, false),
            new Function("send", Op.SEND, Takes.BOTH, 32, false),
            new Function("reflect", Op.MIRROR, Takes.AMOUNT, 1, false),
            new Function("orb", Op.ORB, Takes.AMOUNT, 5, false),
            new Function("shield", Op.SHIELD, Takes.AMOUNT, 5, false),
            new Function("tower", Op.TOWER, Takes.AMOUNT, 5, false),
            new Function("wall", Op.WALL, Takes.AMOUNT, 3, false),
            new Function("mirage", Op.MIRAGE, Takes.AMOUNT, 10, false),
            new Function("twin", Op.TWIN, Takes.AMOUNT, 10, false),
            new Function("puppet", Op.PUPPET, Takes.AMOUNT, 60, false),
            new Function("eye", Op.EYE, Takes.AMOUNT, 48, false),
            new Function("homing", Op.HOMING, Takes.NOTHING, 0, false),
            new Function("spirit", Op.SPIRIT, Takes.NOTHING, 0, false),
            new Function("fan", Op.FAN, Takes.AMOUNT, 3, false),
            new Function("ring", Op.RING, Takes.AMOUNT, 8, false),
            new Function("volley", Op.VOLLEY, Takes.AMOUNT, 5, false),
            new Function("grow", Op.GROW, Takes.BOTH, 1, false),
            new Function("wait", Op.WAIT, Takes.AMOUNT, 1, false),
            new Function("hold", Op.HOLD, Takes.AMOUNT, 10, false),
            new Function("wield", Op.WIELD, Takes.AMOUNT, 30, true),
            new Function("spent", Op.SPENT, Takes.NOTHING, 0, false),
            new Function("stop", Op.JUMP, Takes.NOTHING, Spell.MAX_LENGTH, false),
            new Function("cast", Op.CALL, Takes.TEXT, 0, false));

    /** 틀린 줄과 이유 */
    public static final class CodeException extends Exception {

        private final Component reason;

        private CodeException(int line, Component reason) {
            super(reason.getString(), null, false, false);
            this.reason = Component.translatable("code.pangch-magic-mod.at", line, reason);
        }

        public Component reason() {
            return reason;
        }
    }

    private enum Kind {NAME, NUMBER, TEXT, SYMBOL, LINE, INDENT, DEDENT, END}

    private record Token(Kind kind, String text, int line) {
    }

    /** 유저가 정의한 함수. 부르는 곳이 정의보다 앞에 있을 수 있어 시작 위치를 나중에 채운다. */
    private static final class Defined {
        final int parameters;
        int entry = -1;
        final List<Integer> calls = new ArrayList<>();

        Defined(int parameters) {
            this.parameters = parameters;
        }
    }

    /** 부른 다른 마법까지 함께 쌓이는 연산 */
    private static final class Output {
        final byte[] ops = new byte[Spell.MAX_LENGTH];
        final double[] args = new double[Spell.MAX_LENGTH];
        int size;
        int variables;
        /** 버려도 되는 빈 값을 올린 직후의 위치 */
        int placeholder = -1;
        final Map<String, Integer> spells = new HashMap<>();
        final UnaryOperator<String> remembered;
        final Predicate<Rune> known;

        Output(UnaryOperator<String> remembered, Predicate<Rune> known) {
            this.remembered = remembered;
            this.known = known;
        }
    }

    private final Output out;
    private final List<Token> tokens;
    private int at;
    private int depth;
    private final Map<String, Defined> functions = new HashMap<>();
    private final Map<String, Integer> globals = new HashMap<>();
    /** 지금 읽는 함수의 변수. 함수 밖이면 null이다. */
    private Map<String, Integer> locals;
    private int localCount;
    /** 지금 읽는 반복문의 시작과, 끝으로 건너뛸 곳들. 반복문 밖이면 null이다. */
    private List<Integer> breaks;
    private int loopStart;

    /**
     * @param remembered 기억한 다른 마법의 이름을 코드로 바꾼다. 없으면 null을 준다.
     * @param known      배운 룬인지
     */
    public static Spell compile(String source, UnaryOperator<String> remembered, Predicate<Rune> known) throws CodeException {
        if (source.length() > MAX_LENGTH) throw error(1, "too_long");
        Output out = new Output(remembered, known);
        Code code = new Code(source, out);
        code.emit(Op.LOCALS, 0);
        code.program();
        out.args[0] = out.variables;
        Spell spell = new Spell(CraftMethod.TEXT, Arrays.copyOf(out.ops, out.size), Arrays.copyOf(out.args, out.size));
        if (Rune.glyphs(spell).isEmpty()) throw error(1, "nothing");
        return spell;
    }

    private Code(String source, Output out) throws CodeException {
        this.out = out;
        tokens = read(source);
    }

    private static CodeException error(int line, String reason, Object... args) {
        return new CodeException(line, Component.translatable("code.pangch-magic-mod." + reason, args));
    }

    private CodeException error(String reason, Object... args) {
        return error(tokens.get(at).line, reason, args);
    }

    // ---- 낱말 ----

    private static List<Token> read(String source) throws CodeException {
        List<Token> tokens = new ArrayList<>();
        Deque<Integer> indents = new ArrayDeque<>(List.of(0));
        int parens = 0;
        String[] lines = source.replace("\r", "").split("\n", -1);
        for (int n = 1; n <= lines.length; n++) {
            String text = lines[n - 1];
            int i = 0;
            int indent = 0;
            for (; i < text.length() && Character.isWhitespace(text.charAt(i)); i++) indent = text.charAt(i) == '\t' ? (indent / 4 + 1) * 4 : indent + 1;
            if (i == text.length() || text.charAt(i) == '#') continue;
            if (parens == 0) {
                if (indent > indents.peek()) {
                    indents.push(indent);
                    tokens.add(new Token(Kind.INDENT, "", n));
                }
                while (indent < indents.peek()) {
                    indents.pop();
                    tokens.add(new Token(Kind.DEDENT, "", n));
                }
                if (indent != indents.peek()) throw error(n, "indent");
            }
            while (i < text.length()) {
                char c = text.charAt(i);
                int start = i++;
                if (Character.isWhitespace(c)) continue;
                if (c == '#') break;
                if (Character.isLetter(c) || c == '_') {
                    while (i < text.length() && (Character.isLetterOrDigit(text.charAt(i)) || text.charAt(i) == '_')) i++;
                    tokens.add(new Token(Kind.NAME, text.substring(start, i), n));
                } else if (c >= '0' && c <= '9' || c == '.') {
                    while (i < text.length() && (text.charAt(i) >= '0' && text.charAt(i) <= '9' || text.charAt(i) == '.')) i++;
                    tokens.add(new Token(Kind.NUMBER, text.substring(start, i), n));
                } else if (c == '"' || c == '\'') {
                    int end = text.indexOf(c, i);
                    if (end < 0) throw error(n, "unclosed_text");
                    tokens.add(new Token(Kind.TEXT, text.substring(i, end), n));
                    i = end + 1;
                } else {
                    if (i < text.length() && text.charAt(i) == '=' && "=!<>+-*/".indexOf(c) >= 0) i++;
                    String symbol = text.substring(start, i);
                    if (symbol.length() == 1 && "()+-*/%<>=:,".indexOf(c) < 0) throw error(n, "unexpected", symbol);
                    if (c == '(') parens++;
                    if (c == ')') parens = Math.max(0, parens - 1);
                    tokens.add(new Token(Kind.SYMBOL, symbol, n));
                }
            }
            if (parens == 0) tokens.add(new Token(Kind.LINE, "", n));
        }
        if (parens > 0) throw error(lines.length, "unclosed");
        for (; indents.size() > 1; indents.pop()) tokens.add(new Token(Kind.DEDENT, "", lines.length));
        tokens.add(new Token(Kind.END, "", lines.length));
        return tokens;
    }

    private Token peek() {
        return tokens.get(at);
    }

    private boolean isNext(String text) {
        return (peek().kind == Kind.NAME || peek().kind == Kind.SYMBOL) && peek().text.equals(text);
    }

    private boolean accept(String text) {
        if (!isNext(text)) return false;
        at++;
        return true;
    }

    private void expect(String text) throws CodeException {
        if (!accept(text)) throw error("expected", text);
    }

    private boolean accept(Kind kind) {
        if (peek().kind != kind) return false;
        at++;
        return true;
    }

    private String expect(Kind kind) throws CodeException {
        String text = peek().text;
        if (kind == Kind.NAME && KEYWORDS.contains(text) || !accept(kind)) throw unexpected();
        return text;
    }

    private CodeException unexpected() {
        return switch (peek().kind) {
            case LINE, END -> error("unfinished");
            case INDENT, DEDENT -> error("indent");
            default -> error("unexpected", peek().text);
        };
    }

    // ---- 연산 ----

    private int emit(byte op, double arg) throws CodeException {
        if (out.size == Spell.MAX_LENGTH) throw error("too_long");
        Rune rune = Rune.of(op, arg);
        if (rune != null && !out.known.test(rune)) throw error("unlearned", rune.displayName());
        out.ops[out.size] = op;
        out.args[out.size] = arg;
        out.placeholder = -1;
        return out.size++;
    }

    /** 건너뛰는 연산이 지금 위치로 오게 한다. */
    private void land(int jump) {
        out.args[jump] = out.size;
    }

    private void load(int slot) throws CodeException {
        emit(locals == null ? Op.GLOAD : Op.LOAD, slot);
    }

    private void store(int slot) throws CodeException {
        emit(locals == null ? Op.GSTORE : Op.STORE, slot);
    }

    private int newVariable() throws CodeException {
        int slot = locals == null ? out.variables++ : localCount++;
        if (slot >= MAX_VARIABLES) throw error("too_long");
        return slot;
    }

    // ---- 문장 ----

    private void program() throws CodeException {
        survey();
        while (peek().kind != Kind.END) statement();
        for (Defined function : functions.values()) for (int call : function.calls) out.args[call] = function.entry;
    }

    /** 함수와 변수의 이름을 먼저 모은다. 뒤에 정의한 함수도 부를 수 있고, 함수 안에서 바깥 변수를 읽을 수 있다. */
    private void survey() throws CodeException {
        for (at = 0; peek().kind != Kind.END; at++) {
            if (isNext("def") && tokens.get(at + 1).kind == Kind.NAME) {
                String name = tokens.get(at + 1).text;
                if (isReserved(name) || functions.containsKey(name)) throw error("reserved", name);
                int parameters = 0;
                for (int i = at + 2; tokens.get(i).kind != Kind.LINE && tokens.get(i).kind != Kind.END && !tokens.get(i).text.equals(":"); i++) {
                    if (tokens.get(i).kind == Kind.NAME) parameters++;
                }
                functions.put(name, new Defined(parameters));
                at = blockEnd(at) - 1;
            } else {
                String name = assigned(at);
                if (name != null && !globals.containsKey(name)) globals.put(name, newVariable());
            }
        }
        for (String name : functions.keySet()) if (globals.containsKey(name)) throw error("reserved", name);
        at = 0;
    }

    private static boolean isReserved(String name) {
        return KEYWORDS.contains(name) || function(name) != null;
    }

    static Function function(String name) {
        for (Function function : FUNCTIONS) if (function.name.equals(name)) return function;
        return null;
    }

    static Function function(byte op) {
        for (Function function : FUNCTIONS) if (function.op == op) return function;
        throw new IllegalArgumentException("no function for op " + op);
    }

    /** index에서 시작하는 문장이 값을 넣는 변수. 없으면 null */
    private String assigned(int index) throws CodeException {
        if (tokens.get(index).kind != Kind.NAME) return null;
        Token before = index == 0 ? null : tokens.get(index - 1);
        if (before != null && (before.kind == Kind.NAME || before.kind == Kind.NUMBER || before.kind == Kind.SYMBOL && !before.text.equals(":"))) return null;
        Token after = tokens.get(index + 1);
        boolean loops = tokens.get(index).text.equals("for") && after.kind == Kind.NAME;
        if (!loops && !(after.kind == Kind.SYMBOL && ASSIGNMENTS.contains(after.text))) return null;
        String name = loops ? after.text : tokens.get(index).text;
        if (isReserved(name)) throw error(after.line, "reserved", name);
        return name;
    }

    /** index의 def가 끝나는 곳 */
    private int blockEnd(int index) {
        int i = index;
        while (tokens.get(i).kind != Kind.LINE && tokens.get(i).kind != Kind.END) i++;
        if (tokens.get(i).kind == Kind.END || tokens.get(i + 1).kind != Kind.INDENT) return i;
        int inside = 0;
        for (i++; ; i++) {
            if (tokens.get(i).kind == Kind.INDENT) inside++;
            if (tokens.get(i).kind == Kind.DEDENT && --inside == 0) return i + 1;
        }
    }

    private void statement() throws CodeException {
        if (peek().kind == Kind.INDENT) throw error("indent");
        if (accept("if")) branch();
        else if (accept("while")) {
            int start = out.size;
            expression();
            repeat(start, emit(Op.UNLESS, 0));
        } else if (accept("for")) count();
        else if (accept("def")) define();
        else simple();
    }

    private void block() throws CodeException {
        expect(":");
        if (!accept(Kind.LINE)) {
            simple();
            return;
        }
        if (!accept(Kind.INDENT)) throw error("empty_block");
        if (++depth > MAX_DEPTH) throw error("too_deep");
        while (!accept(Kind.DEDENT)) statement();
        depth--;
    }

    private void branch() throws CodeException {
        expression();
        int otherwise = emit(Op.UNLESS, 0);
        block();
        if (!isNext("elif") && !isNext("else")) {
            land(otherwise);
            return;
        }
        int end = emit(Op.JUMP, 0);
        land(otherwise);
        if (accept("elif")) branch();
        else {
            at++;
            block();
        }
        land(end);
    }

    /** 조건을 이미 검사한 반복문의 나머지 */
    private void repeat(int start, int exit) throws CodeException {
        List<Integer> outerBreaks = breaks;
        int outerStart = loopStart;
        breaks = new ArrayList<>();
        loopStart = start;
        block();
        emit(Op.JUMP, start);
        land(exit);
        for (int jump : breaks) land(jump);
        breaks = outerBreaks;
        loopStart = outerStart;
    }

    private void count() throws CodeException {
        int shown = slot(expect(Kind.NAME));
        expect("in");
        expect("range");
        expect("(");
        int index = newVariable();
        int end = newVariable();
        int step = newVariable();
        expression();
        boolean ranged = accept(",");
        store(ranged ? index : end);
        if (ranged) expression();
        else emit(Op.CONST, 0);
        store(ranged ? end : index);
        if (ranged && accept(",")) expression();
        else emit(Op.CONST, 1);
        store(step);
        expect(")");

        // 거꾸로 셀 때도 같은 비교를 쓰도록 양쪽에 간격을 곱한다.
        int start = out.size;
        load(index);
        load(step);
        emit(Op.MUL, 0);
        load(end);
        load(step);
        emit(Op.MUL, 0);
        emit(Op.LT, 0);
        int exit = emit(Op.UNLESS, 0);
        load(index);
        store(shown);
        load(index);
        load(step);
        emit(Op.ADD, 0);
        store(index);
        repeat(start, exit);
    }

    private void define() throws CodeException {
        if (locals != null || depth > 0) throw error("nested_def");
        int begin = at - 1;
        Defined function = functions.get(expect(Kind.NAME));
        locals = new HashMap<>();
        localCount = 0;
        expect("(");
        while (!accept(")")) {
            if (localCount > 0) expect(",");
            String name = expect(Kind.NAME);
            if (isReserved(name) || locals.containsKey(name)) throw error("reserved", name);
            locals.put(name, newVariable());
        }
        for (int i = at; i < blockEnd(begin); i++) {
            String name = assigned(i);
            if (name != null && !locals.containsKey(name)) locals.put(name, newVariable());
        }
        int skip = emit(Op.JUMP, 0);
        function.entry = out.size;
        emit(Op.ENTER, function.parameters);
        int reserve = emit(Op.LOCALS, 0);
        block();
        emit(Op.CONST, 0);
        emit(Op.RETURN, 0);
        out.args[reserve] = localCount - function.parameters;
        locals = null;
        land(skip);
    }

    private void simple() throws CodeException {
        if (accept("return")) {
            if (locals == null) throw error("outside_def");
            if (peek().kind == Kind.LINE) emit(Op.CONST, 0);
            else expression();
            emit(Op.RETURN, 0);
        } else if (isNext("break") || isNext("continue")) {
            if (breaks == null) throw error("outside_loop");
            if (accept("continue")) emit(Op.JUMP, loopStart);
            else {
                at++;
                breaks.add(emit(Op.JUMP, 0));
            }
        } else if (!accept("pass")) {
            String name = assigned(at);
            if (name != null) {
                at++;
                String how = tokens.get(at++).text;
                if (!how.equals("=")) load(slot(name));
                expression();
                switch (how) {
                    case "+=" -> emit(Op.ADD, 0);
                    case "-=" -> emit(Op.SUB, 0);
                    case "*=" -> emit(Op.MUL, 0);
                    case "/=" -> emit(Op.DIV, 0);
                }
                store(slot(name));
            } else {
                expression();
                if (out.placeholder == out.size) out.size--;
                else emit(Op.POP, 0);
            }
        }
        if (!accept(Kind.LINE)) throw unexpected();
    }

    /** 지금 자리에서 값을 넣는 변수. 함수 안이면 함수의 변수다. */
    private int slot(String name) {
        return (locals == null ? globals : locals).get(name);
    }

    // ---- 식 ----

    private void expression() throws CodeException {
        if (++depth > MAX_DEPTH) throw error("too_deep");
        both();
        while (accept("or")) {
            emit(Op.NOT, 0);
            int decided = emit(Op.UNLESS, 0);
            both();
            settle(decided, 1);
        }
        depth--;
    }

    private void both() throws CodeException {
        negated();
        while (accept("and")) {
            int decided = emit(Op.UNLESS, 0);
            negated();
            settle(decided, 0);
        }
    }

    /** 앞의 값만으로 정해졌으면 뒤를 건너뛰고 그 값을 올린다. */
    private void settle(int decided, double value) throws CodeException {
        int end = emit(Op.JUMP, 0);
        land(decided);
        emit(Op.CONST, value);
        land(end);
    }

    private void negated() throws CodeException {
        boolean negate = false;
        while (accept("not")) negate = !negate;
        compared();
        if (negate) emit(Op.NOT, 0);
    }

    private void compared() throws CodeException {
        sum();
        if (peek().kind != Kind.SYMBOL || !COMPARISONS.contains(peek().text)) return;
        String how = tokens.get(at++).text;
        sum();
        emit(switch (how) {
            case "<", ">=" -> Op.LT;
            case "<=", ">" -> Op.LE;
            default -> Op.EQ;
        }, 0);
        if (how.equals(">=") || how.equals(">") || how.equals("!=")) emit(Op.NOT, 0);
        if (peek().kind == Kind.SYMBOL && COMPARISONS.contains(peek().text)) throw error("chained");
    }

    private void sum() throws CodeException {
        product();
        while (isNext("+") || isNext("-")) {
            byte op = accept("+") ? Op.ADD : Op.SUB;
            if (op == Op.SUB) at++;
            product();
            emit(op, 0);
        }
    }

    private void product() throws CodeException {
        signed();
        while (isNext("*") || isNext("/") || isNext("%")) {
            String how = tokens.get(at++).text;
            signed();
            emit(how.equals("*") ? Op.MUL : how.equals("/") ? Op.DIV : Op.MOD, 0);
        }
    }

    private void signed() throws CodeException {
        boolean negate = false;
        while (isNext("-") || isNext("+")) if (tokens.get(at++).text.equals("-")) negate = !negate;
        atom();
        if (negate) emit(Op.NEG, 0);
    }

    private void atom() throws CodeException {
        Token token = peek();
        if (accept("(")) {
            expression();
            expect(")");
        } else if (accept(Kind.NUMBER)) {
            emit(Op.CONST, number(token));
        } else if (accept("True")) {
            emit(Op.CONST, 1);
        } else if (accept("False") || accept("None")) {
            emit(Op.CONST, 0);
        } else {
            String name = expect(Kind.NAME);
            if (accept("(")) {
                call(token);
                return;
            }
            at--;
            if (locals != null && locals.containsKey(name)) emit(Op.LOAD, locals.get(name));
            else if (globals.containsKey(name)) emit(Op.GLOAD, globals.get(name));
            else throw error(functions.containsKey(name) || isReserved(name) ? "needs_call" : "unknown_name", name);
            at++;
        }
    }

    private static double number(Token token) throws CodeException {
        double value;
        try {
            value = Double.parseDouble(token.text);
        } catch (NumberFormatException e) {
            throw error(token.line, "unexpected", token.text);
        }
        if (value > Op.MAX_ARG[Op.CONST]) throw error(token.line, "too_big", token.text);
        return value;
    }

    // ---- 부르기 ----

    /** 여는 괄호까지 읽은 뒤의 함수 호출. 값 하나를 올린다. */
    private void call(Token token) throws CodeException {
        Defined defined = functions.get(token.text);
        if (defined != null) {
            int count = 0;
            while (!accept(")")) {
                if (count++ > 0) expect(",");
                expression();
            }
            if (count != defined.parameters) throw error(token.line, "arguments", token.text, defined.parameters);
            defined.calls.add(emit(Op.CALL, 0));
            return;
        }
        Function function = function(token.text);
        if (function == null) throw error(token.line, "unknown_name", token.text);
        switch (function.op) {
            case Op.CALL -> recite();
            case Op.ELEMENT -> {
                String name = expect(Kind.TEXT);
                Element element = element(name);
                if (element == null) throw error(token.line, "unknown_element", name);
                emit(Op.ELEMENT, element.ordinal());
                nothing();
            }
            case Op.FORM -> {
                String name = expect(Kind.TEXT);
                int form = Math.max(FORMS.indexOf(name), ENGLISH_FORMS.indexOf(name.toLowerCase(Locale.ROOT)));
                if (form < 0) throw error(token.line, "unknown_shape", name);
                emit(Op.FORM, form);
                nothing();
            }
            case Op.SPENT -> emit(Op.SPENT, 0);
            case Op.SHOOT, Op.DROP -> launch(function);
            default -> {
                // 이미 잡은 대상이 있으면 조준하지 않으므로 먼저 놓는다.
                if (function.op == Op.AIM) emit(Op.CONST, 0);
                boolean targeted = function.takes == Takes.TARGET || function.takes == Takes.BOTH;
                if (targeted) expression();
                double amount = function.amount;
                if (function.takes == Takes.BOTH && accept(",") || function.takes == Takes.AMOUNT && !isNext(")")) amount = amount(function.op);
                if (targeted || function.op == Op.AIM) emit(Op.TARGET, 0);
                emit(function.op, amount);
                if (function.marks) emit(Op.MARK, 0);
                else nothing();
            }
        }
        if (!accept(")")) throw error(token.line, "usage", function.usage());
    }

    /** 영어 이름도 받는다. 없으면 null */
    private static Element element(String name) {
        for (Element element : Element.values()) if (ELEMENTS.get(element.ordinal()).equals(name) || element.name().equalsIgnoreCase(name)) return element;
        return null;
    }

    /** 돌려줄 값이 없는 함수 */
    private void nothing() throws CodeException {
        emit(Op.CONST, 0);
        out.placeholder = out.size;
    }

    /** 연산의 인자. 수를 그대로 적었으면 연산에 바로 적어 계산을 아낀다. */
    private double amount(byte op) throws CodeException {
        int start = out.size;
        expression();
        if (out.size != start + 1 || out.ops[start] != Op.CONST) {
            emit(Op.TAKE, 0);
            return 0;
        }
        double value = out.args[start];
        if (value > Op.MAX_ARG[op]) throw error("too_big", (long) Op.MAX_ARG[op]);
        out.size--;
        return value;
    }

    /** 함수를 주면 기다리지 않고, 부딪힌 순간 따로 실행한다. 주지 않으면 부딪힐 때까지 기다려 맞은 대상을 돌려준다. */
    private void launch(Function function) throws CodeException {
        expression();
        Defined then = null;
        double amount = function.amount;
        if (accept(",")) {
            then = functions.get(peek().text);
            if (then != null) at++;
            if (then == null || accept(",")) amount = amount(function.op);
        }
        emit(Op.TARGET, 0);
        if (then == null) {
            emit(function.op, amount);
            emit(Op.MARK, 0);
            return;
        }
        if (then.parameters > 1) throw error("callback");
        int after = emit(Op.SPAWN, 0);
        emit(function.op, amount);
        emit(Op.MARK, 0);
        if (then.parameters == 0) emit(Op.POP, 0);
        then.calls.add(emit(Op.CALL, 0));
        emit(Op.JUMP, Spell.MAX_LENGTH);
        land(after);
        nothing();
    }

    /** 기억한 다른 마법을 함수처럼 부른다. 같은 마법은 한 번만 옮겨 적는다. */
    private void recite() throws CodeException {
        int line = peek().line;
        String name = expect(Kind.TEXT);
        Integer entry = out.spells.get(name);
        if (entry == null) {
            String source = out.remembered.apply(name);
            if (source == null) throw error(line, "unknown_spell", name);
            int skip = emit(Op.JUMP, 0);
            entry = out.size;
            out.spells.put(name, entry);
            emit(Op.ENTER, 0);
            try {
                new Code(source, out).program();
            } catch (CodeException e) {
                throw error(line, "broken_spell", name);
            }
            emit(Op.CONST, 0);
            emit(Op.RETURN, 0);
            land(skip);
        }
        emit(Op.CALL, entry);
    }
}
