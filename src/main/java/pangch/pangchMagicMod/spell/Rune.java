package pangch.pangchMagicMod.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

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
    LIMIT(3, Op.LIMIT, 3);

    /** 마법 하나에 놓을 수 있는 룬의 수 */
    public static final int MAX_RUNES = 27;
    static final Codec<Rune> CODEC = StringRepresentable.fromEnum(Rune::values);
    public static final Codec<List<Rune>> LIST_CODEC = CODEC.listOf(0, MAX_RUNES);
    private static final StreamCodec<FriendlyByteBuf, Rune> STREAM_CODEC = StreamCodec.of(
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

    /** 마력계열의 색. 지금은 모든 룬이 마력계열이다. */
    public static final int MANA_COLOR = 0x8FE9FF;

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

    /** 이 룬을 깨닫는 마력정밀도 */
    public int precision() {
        return precision;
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
        return MANA_COLOR;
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
