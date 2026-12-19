package pangch.pangchMagicMod.craft;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import pangch.pangchMagicMod.PangchMagicMod;

/** 시전 키(true)나 취소 키(false)를 눌렀다는 알림 */
public record CastPayload(boolean start) implements CustomPacketPayload {

    public static final Type<CastPayload> TYPE = new Type<>(PangchMagicMod.id("cast"));
    public static final StreamCodec<ByteBuf, CastPayload> CODEC = ByteBufCodecs.BOOL.map(CastPayload::new, CastPayload::start);

    @Override
    public Type<CastPayload> type() {
        return TYPE;
    }
}
