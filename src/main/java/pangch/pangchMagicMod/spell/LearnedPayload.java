package pangch.pangchMagicMod.spell;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import pangch.pangchMagicMod.PangchMagicMod;

/** 방금 깨달은 룬. 본인의 화면에 문양이 그려진다. */
public record LearnedPayload(Rune rune) implements CustomPacketPayload {

    public static final Type<LearnedPayload> TYPE = new Type<>(PangchMagicMod.id("learned"));
    static final StreamCodec<FriendlyByteBuf, LearnedPayload> CODEC = Rune.STREAM_CODEC.map(LearnedPayload::new, LearnedPayload::rune);

    @Override
    public Type<LearnedPayload> type() {
        return TYPE;
    }
}
