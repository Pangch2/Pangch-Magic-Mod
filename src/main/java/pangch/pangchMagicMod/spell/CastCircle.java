package pangch.pangchMagicMod.spell;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.List;

/**
 * 시전자 발밑의 마법진과 지금 읊는 구절. 주변 클라이언트로 동기화되어 각자 그린다.
 *
 * @param phrase 지금 새기는 문양의 위치. 룬의 수와 같으면 완성되어 사라지는 중이다.
 * @param since  이 구절을 읊기 시작한 월드 시각
 * @param ticks  이 구절을 읊는 시간
 * @param line   지금 읊는 말. 완성되면 비어 있다.
 */
public record CastCircle(List<Rune> runes, int phrase, long since, int ticks, Component line) {

    static final StreamCodec<RegistryFriendlyByteBuf, CastCircle> CODEC = StreamCodec.composite(
            Rune.LIST_STREAM_CODEC, CastCircle::runes,
            ByteBufCodecs.VAR_INT, CastCircle::phrase,
            ByteBufCodecs.VAR_LONG, CastCircle::since,
            ByteBufCodecs.VAR_INT, CastCircle::ticks,
            ComponentSerialization.STREAM_CODEC, CastCircle::line,
            CastCircle::new);
}
