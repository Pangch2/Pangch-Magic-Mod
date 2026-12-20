package pangch.pangchMagicMod.spell;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import pangch.pangchMagicMod.PangchMagicMod;

/**
 * 실행된 연산을 주변 클라이언트에 알린다. 입자는 각 클라이언트가 만든다.
 *
 * @param op     {@link Op#SHOOT}이면 투사체가 한 틱 동안 from에서 to로 날아갔고, {@link Op#DAMAGE}면 to에 피해를 입혔다.
 * @param source 분신이 이펙트를 따라 낼 몸의 엔티티 ID. 따라 낼 분신이 없으면 -1이다.
 * @param power  연산의 위력
 * @param length 이어지는 폭, 두께, 뾰족함과 함께 지금의 모양을 나타낸다. 모양이 없는 이펙트면 모두 0이다.
 */
public record EffectPayload(byte op, Element element, int source, float power, Vec3 from, Vec3 to,
                            float length, float width, float thickness, float point) implements CustomPacketPayload {

    // 연산이 아닌 이펙트. 연산의 코드와 겹치지 않게 뒤에서부터 쓴다.
    /** 상쇄된 온도나 마른 물에서 피어오르는 수증기 */
    public static final byte STEAM = 127;
    /** 마법끼리 부딪혀 위력이 깎였다. */
    public static final byte CLASH = 126;
    /** 막이나 얼음이 깨졌다. */
    public static final byte SHATTER = 125;
    /** 전기가 옮겨 붙었다. */
    public static final byte ARC = 124;
    /** 젖은 몸에서 물이 떨어진다. */
    public static final byte DRIP = 123;
    /** 몸에 쌓인 성질이 새어 나온다. */
    public static final byte AURA = 122;
    /** 넓은 불 위로 상승 기류가 인다. 겉날개로 나는 사람의 클라이언트가 스스로 떠오른다. */
    public static final byte UPDRAFT = 121;

    public static final Type<EffectPayload> TYPE = new Type<>(PangchMagicMod.id("effect"));
    static final StreamCodec<RegistryFriendlyByteBuf, EffectPayload> CODEC = StreamCodec.of((buf, effect) -> {
        buf.writeByte(effect.op);
        buf.writeEnum(effect.element);
        buf.writeVarInt(effect.source);
        buf.writeFloat(effect.power);
        Vec3.STREAM_CODEC.encode(buf, effect.from);
        Vec3.STREAM_CODEC.encode(buf, effect.to);
        buf.writeFloat(effect.length);
        buf.writeFloat(effect.width);
        buf.writeFloat(effect.thickness);
        buf.writeFloat(effect.point);
    }, buf -> new EffectPayload(buf.readByte(), buf.readEnum(Element.class), buf.readVarInt(), buf.readFloat(), Vec3.STREAM_CODEC.decode(buf), Vec3.STREAM_CODEC.decode(buf),
            buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat()));

    public EffectPayload(byte op, Element element, int source, float power, Vec3 from, Vec3 to) {
        this(op, element, source, power, from, to, 0, 0, 0, 0);
    }

    @Override
    public Type<EffectPayload> type() {
        return TYPE;
    }
}
