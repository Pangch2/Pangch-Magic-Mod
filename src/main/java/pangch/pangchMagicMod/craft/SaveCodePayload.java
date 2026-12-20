package pangch.pangchMagicMod.craft;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.spell.Memo;

/** 코드를 슬롯에 기억해 달라는 요청. 코드가 비어 있으면 잊는다. */
public record SaveCodePayload(int slot, Memo memo) implements CustomPacketPayload {

    public static final Type<SaveCodePayload> TYPE = new Type<>(PangchMagicMod.id("save_code"));
    public static final StreamCodec<FriendlyByteBuf, SaveCodePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SaveCodePayload::slot, Memo.STREAM_CODEC, SaveCodePayload::memo, SaveCodePayload::new);

    @Override
    public Type<SaveCodePayload> type() {
        return TYPE;
    }
}
