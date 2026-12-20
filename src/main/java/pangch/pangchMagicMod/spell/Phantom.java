package pangch.pangchMagicMod.spell;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * 마나로 만든 사람임을 알리는 표시. 클라이언트로 동기화되어, 본체가 쓴 마법의 이펙트를 분신에서도 그린다.
 *
 * @param op    {@link Op#MIRAGE}, {@link Op#TWIN}, {@link Op#PUPPET}
 * @param owner 본체의 엔티티 ID
 */
public record Phantom(byte op, int owner) {

    static final StreamCodec<ByteBuf, Phantom> CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE, Phantom::op, ByteBufCodecs.VAR_INT, Phantom::owner, Phantom::new);
}
