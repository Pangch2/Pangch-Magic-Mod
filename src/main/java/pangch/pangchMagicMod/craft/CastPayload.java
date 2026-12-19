package pangch.pangchMagicMod.craft;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import pangch.pangchMagicMod.PangchMagicMod;

/** 이 슬롯의 마법을 시전하거나, 슬롯이 음수면 취소해 달라는 요청 */
public record CastPayload(int slot) implements CustomPacketPayload {

    public static final CastPayload CANCEL = new CastPayload(-1);
    public static final Type<CastPayload> TYPE = new Type<>(PangchMagicMod.id("cast"));
    public static final StreamCodec<ByteBuf, CastPayload> CODEC = ByteBufCodecs.VAR_INT.map(CastPayload::new, CastPayload::slot);

    @Override
    public Type<CastPayload> type() {
        return TYPE;
    }
}
