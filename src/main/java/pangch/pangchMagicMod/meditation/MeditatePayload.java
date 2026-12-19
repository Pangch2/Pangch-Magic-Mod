package pangch.pangchMagicMod.meditation;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import pangch.pangchMagicMod.PangchMagicMod;

/** 명상을 시작하거나 끝내 달라는 요청 */
public record MeditatePayload() implements CustomPacketPayload {

    public static final Type<MeditatePayload> TYPE = new Type<>(PangchMagicMod.id("meditate"));
    static final StreamCodec<ByteBuf, MeditatePayload> CODEC = StreamCodec.unit(new MeditatePayload());

    @Override
    public Type<MeditatePayload> type() {
        return TYPE;
    }
}
