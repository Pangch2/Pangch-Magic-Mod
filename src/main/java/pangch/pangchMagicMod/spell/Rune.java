package pangch.pangchMagicMod.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 룬 방식의 재료. 룬 하나는 기본 연산의 묶음이고 세기가 정해져 있다.
 * 자동 조준과 안전 확인이 함께 들어 있어 쓰기 쉬운 대신 낭비가 있다.
 */
public enum Rune implements StringRepresentable {
    SELF(0, Op.SELF, 0),
    GAZE(0, Op.LOOK, 20),
    SHOOT(0, Op.AIM, 16, Op.SHOOT, 20),
    DAMAGE(0, Op.CHECK, 0, Op.DAMAGE, 4),
    PUSH(0, Op.CHECK, 0, Op.PUSH, 1),
    PULL(0, Op.CHECK, 0, Op.PULL, 1),
    WAIT(0, Op.WAIT, 1),
    // 임시 값: 2단계 룬은 정밀도 3에 열린다.
    HIT(3, Op.HIT, 0),
    REPEAT(3, Op.REPEAT, 0),
    LIMIT(3, Op.LIMIT, 3),
    // 임시 값: 범위와 속성, 막을 다루는 룬. 속성 룬은 정밀도가 아니라 속성의 이해도로 깨닫는다.
    AREA(4, Op.AREA, 3),
    FIRE(Rune.BY_UNDERSTANDING, Op.ELEMENT, Element.FIRE.ordinal()),
    ICE(Rune.BY_UNDERSTANDING, Op.ELEMENT, Element.ICE.ordinal()),
    LIGHTNING(Rune.BY_UNDERSTANDING, Op.ELEMENT, Element.LIGHTNING.ordinal()),
    WIND(Rune.BY_UNDERSTANDING, Op.ELEMENT, Element.WIND.ordinal()),
    NATURE(Rune.BY_UNDERSTANDING, Op.ELEMENT, Element.NATURE.ordinal()),
    FAN(6, Op.FAN, 3),
    BLINK(6, Op.BLINK, 8),
    SHIELD(7, Op.SHIELD, 5),
    REFLECT(8, Op.MIRROR, 1),
    // 임시 값: 형태를 정하는 룬
    SPEAR(4, Op.FORM, 0),
    BLADE(4, Op.FORM, 1),
    SPHERE(4, Op.FORM, 2),
    WIELD(6, Op.WIELD, 30);

    /** 정밀도로는 깨달을 수 없다. */
    private static final int BY_UNDERSTANDING = Integer.MAX_VALUE;
    /** 마법 하나에 놓을 수 있는 룬의 수 */
    public static final int MAX_RUNES = 27;
    static final Codec<Rune> CODEC = StringRepresentable.fromEnum(Rune::values);
    public static final Codec<List<Rune>> LIST_CODEC = CODEC.listOf(0, MAX_RUNES);
    static final StreamCodec<FriendlyByteBuf, Rune> STREAM_CODEC = StreamCodec.of(
            (buf, rune) -> buf.writeEnum(rune), buf -> buf.readEnum(Rune.class));
    /** 클라이언트가 보낸 값도 이 코덱으로 읽는다. 개수가 넘치거나 없는 룬이면 연결이 끊긴다. */
    public static final StreamCodec<FriendlyByteBuf, List<Rune>> LIST_STREAM_CODEC = STREAM_CODEC.apply(ByteBufCodecs.list(MAX_RUNES));

    /** 제작자가 직접 쓴 구절의 최대 글자 수 */
    public static final int MAX_PHRASE_LENGTH = 30;
    /** 마법 하나에서 제작자가 직접 쓴 구절. 없는 룬은 정해진 구절을 읊는다. */
    public static final Codec<Map<Rune, String>> PHRASES_CODEC = Codec.unboundedMap(CODEC, Codec.STRING.validate(
            phrase -> phrase.length() <= MAX_PHRASE_LENGTH ? DataResult.success(phrase) : DataResult.error(() -> "phrase is too long")));
    public static final StreamCodec<FriendlyByteBuf, Map<Rune, String>> PHRASES_STREAM_CODEC = ByteBufCodecs.map(HashMap::new,
            STREAM_CODEC, ByteBufCodecs.stringUtf8(MAX_PHRASE_LENGTH), MAX_RUNES);

    private final int precision;
    private final double[] opsAndArgs;

    Rune(int precision, double... opsAndArgs) {
        this.precision = precision;
        this.opsAndArgs = opsAndArgs;
    }

    /** 저장과 번역, 그림 파일에 쓰는 이름. 저장되는 값이므로 바꾸지 않는다. */
    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** 이 룬을 깨닫는 마력정밀도. 속성 룬은 어떤 정밀도로도 깨닫지 못한다. */
    int precision() {
        return precision;
    }

    /** 아직 배우지 않은 룬의 이름과 깨닫는 방법 */
    public Component lockedName() {
        return precision == BY_UNDERSTANDING ? Component.translatable("gui.pangch-magic-mod.unfelt_rune", displayName())
                : Component.translatable("gui.pangch-magic-mod.locked_rune", displayName(), precision);
    }

    public Component displayName() {
        return Component.translatable("rune.pangch-magic-mod." + getSerializedName());
    }

    /** 이 룬을 영창할 때 읊는 구절. 익숙해지면 짧은 구절을 쓴다. */
    public Component phrase(boolean brief) {
        return Component.translatable("chant.pangch-magic-mod." + getSerializedName() + (brief ? ".brief" : "")).withColor(color());
    }

    /** 계열색 */
    public int color() {
        return element().color;
    }

    /** 속성을 입히는 룬이 아니면 마력계열이다. */
    public Element element() {
        return opsAndArgs[0] == Op.ELEMENT ? Element.values()[(int) opsAndArgs[1]] : Element.MANA;
    }

    /** 연산과 뜻이 가장 가까운 룬. 계산이거나 속성 없는 마력이면 null이다. */
    static @Nullable Rune of(byte op, double arg) {
        if (Op.isMath(op)) return null;
        return switch (op) {
            case Op.LOOK, Op.CHECK, Op.EYE, Op.TRACK -> GAZE;
            case Op.SHOOT, Op.AIM, Op.RAY, Op.HOMING, Op.DROP, Op.SPIRIT -> SHOOT;
            case Op.DAMAGE, Op.BLAST -> DAMAGE;
            case Op.PUSH, Op.LIFT -> PUSH;
            case Op.PULL, Op.GATHER -> PULL;
            case Op.WAIT, Op.HOLD, Op.GROW -> WAIT;
            case Op.HIT -> HIT;
            case Op.REPEAT -> REPEAT;
            case Op.LIMIT, Op.SILENCE, Op.ROOT, Op.STUN, Op.BANISH, Op.BIND -> LIMIT;
            case Op.AREA, Op.CONE, Op.KIN, Op.STEP, Op.SCATTER, Op.PILLAR, Op.STRIKE, Op.DRY, Op.DISPEL -> AREA;
            case Op.FAN, Op.RING, Op.VOLLEY, Op.MIRAGE, Op.TWIN, Op.PUPPET, Op.SCROLL -> FAN;
            case Op.BLINK, Op.RETREAT, Op.WARP, Op.SEND -> BLINK;
            case Op.ORB, Op.SHIELD, Op.TOWER, Op.WALL -> SHIELD;
            case Op.MIRROR -> REFLECT;
            case Op.BURN, Op.BLAZE -> FIRE;
            case Op.FREEZE -> ICE;
            case Op.FORM -> arg == 0 ? SPEAR : arg == 1 ? BLADE : SPHERE;
            case Op.WIELD -> WIELD;
            case Op.LENGTH, Op.POINT -> SPEAR;
            case Op.WIDTH -> BLADE;
            case Op.THICKNESS -> SPHERE;
            case Op.ELEMENT -> switch (Element.values()[(int) arg]) {
                case MANA -> null;
                case FIRE -> FIRE;
                case ICE -> ICE;
                case LIGHTNING -> LIGHTNING;
                case WIND -> WIND;
                case NATURE -> NATURE;
            };
            default -> SELF;
        };
    }

    /** 룬이 아닌 방식으로 만든 마법을 영창할 때 읊는 룬. 연산 순서를 따르고, 잇따라 나오는 같은 룬은 한 번만 읊는다. */
    public static List<Rune> glyphs(Spell spell) {
        List<Rune> glyphs = new ArrayList<>();
        for (int i = 0; i < spell.ops().length && glyphs.size() < MAX_RUNES; i++) {
            byte op = spell.ops()[i];
            // 앞으로 돌아가는 것은 반복이다.
            Rune rune = op == Op.JUMP && spell.args()[i] < i ? REPEAT : of(op, spell.args()[i]);
            if (rune != null && (glyphs.isEmpty() || glyphs.getLast() != rune)) glyphs.add(rune);
        }
        return List.copyOf(glyphs);
    }

    /** 놓인 순서대로 룬을 펼친다. 연산이 너무 많으면 IllegalArgumentException을 던진다. */
    public static Spell compile(List<Rune> runes) {
        int length = 0;
        for (Rune rune : runes) length += rune.opsAndArgs.length / 2;
        byte[] ops = new byte[length];
        double[] args = new double[length];
        int i = 0;
        for (Rune rune : runes) {
            for (int j = 0; j < rune.opsAndArgs.length; j += 2, i++) {
                ops[i] = (byte) rune.opsAndArgs[j];
                args[i] = rune.opsAndArgs[j + 1];
            }
        }
        return new Spell(CraftMethod.RUNE, ops, args);
    }
}
