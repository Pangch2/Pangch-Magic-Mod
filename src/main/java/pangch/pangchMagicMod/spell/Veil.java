package pangch.pangchMagicMod.spell;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/**
 * 주변 클라이언트에 보이는 막 하나. 벽이 아니면 주인을 따라다니므로 자리와 방향은 클라이언트가 주인의 몸에서 구한다.
 *
 * @param op     {@link Op#MIRROR}, {@link Op#ORB}, {@link Op#SHIELD}, {@link Op#TOWER}, {@link Op#WALL}
 * @param half   구의 반지름이거나 판의 폭의 반
 * @param height 판의 높이
 * @param whole  깨지기까지 남은 비율. 닳을수록 옅어진다.
 * @param center 벽의 중심
 * @param normal 벽이 바라보는 방향
 */
public record Veil(byte op, float half, float height, float whole, Vec3 center, Vec3 normal) {

    static final StreamCodec<ByteBuf, Veil> CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE, Veil::op, ByteBufCodecs.FLOAT, Veil::half, ByteBufCodecs.FLOAT, Veil::height, ByteBufCodecs.FLOAT, Veil::whole,
            Vec3.STREAM_CODEC, Veil::center, Vec3.STREAM_CODEC, Veil::normal, Veil::new);
}
