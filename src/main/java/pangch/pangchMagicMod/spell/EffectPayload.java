package pangch.pangchMagicMod.spell;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import pangch.pangchMagicMod.PangchMagicMod;

/**
 * 실행된 연산을 주변 클라이언트에 알린다. 입자는 각 클라이언트가 만든다.
 *
 * @param op    {@link Op#SHOOT}이면 투사체가 한 틱 동안 from에서 to로 날아갔고, {@link Op#DAMAGE}면 to에 피해를 입혔다.
 * @param power 연산의 위력
 */
public record EffectPayload(byte op, float power, Vec3 from, Vec3 to) implements CustomPacketPayload {

    public static final Type<EffectPayload> TYPE = new Type<>(PangchMagicMod.id("effect"));
    static final StreamCodec<RegistryFriendlyByteBuf, EffectPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE, EffectPayload::op,
            ByteBufCodecs.FLOAT, EffectPayload::power,
            Vec3.STREAM_CODEC, EffectPayload::from,
            Vec3.STREAM_CODEC, EffectPayload::to,
            EffectPayload::new);

    @Override
    public Type<EffectPayload> type() {
        return TYPE;
    }
}
