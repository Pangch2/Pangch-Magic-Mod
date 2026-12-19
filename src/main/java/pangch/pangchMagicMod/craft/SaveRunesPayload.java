package pangch.pangchMagicMod.craft;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.spell.Rune;

import java.util.List;
import java.util.Map;

/** 제작 화면에서 놓은 룬과 직접 쓴 구절을 들고 있는 마법서의 슬롯에 적어 달라는 요청 */
public record SaveRunesPayload(int slot, List<Rune> runes, Map<Rune, String> phrases) implements CustomPacketPayload {

    public static final Type<SaveRunesPayload> TYPE = new Type<>(PangchMagicMod.id("save_runes"));
    public static final StreamCodec<FriendlyByteBuf, SaveRunesPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SaveRunesPayload::slot, Rune.LIST_STREAM_CODEC, SaveRunesPayload::runes,
            Rune.PHRASES_STREAM_CODEC, SaveRunesPayload::phrases, SaveRunesPayload::new);

    @Override
    public Type<SaveRunesPayload> type() {
        return TYPE;
    }
}
