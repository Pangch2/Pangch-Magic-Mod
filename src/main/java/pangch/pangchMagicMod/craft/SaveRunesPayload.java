package pangch.pangchMagicMod.craft;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.spell.Rune;

import java.util.List;

/** 제작 화면에서 놓은 룬을 들고 있는 마법서에 적어 달라는 요청 */
public record SaveRunesPayload(List<Rune> runes) implements CustomPacketPayload {

    public static final Type<SaveRunesPayload> TYPE = new Type<>(PangchMagicMod.id("save_runes"));
    public static final StreamCodec<FriendlyByteBuf, SaveRunesPayload> CODEC = Rune.LIST_STREAM_CODEC.map(SaveRunesPayload::new, SaveRunesPayload::runes);

    @Override
    public Type<SaveRunesPayload> type() {
        return TYPE;
    }
}
