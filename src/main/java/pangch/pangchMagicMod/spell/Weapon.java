package pangch.pangchMagicMod.spell;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import pangch.pangchMagicMod.PangchMagicMod;

/** 손에 쥔 무기의 모습. 클라이언트가 손에 그리고, 공격 키를 가로챌지 판단한다. */
public record Weapon(Element element, float length, float width, float thickness, float point) {

    private static final StreamCodec<RegistryFriendlyByteBuf, Weapon> CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(i -> Element.values()[i], Element::ordinal), Weapon::element,
            ByteBufCodecs.FLOAT, Weapon::length,
            ByteBufCodecs.FLOAT, Weapon::width,
            ByteBufCodecs.FLOAT, Weapon::thickness,
            ByteBufCodecs.FLOAT, Weapon::point,
            Weapon::new);
    public static final AttachmentType<Weapon> HELD = AttachmentRegistry.create(PangchMagicMod.id("weapon"),
            builder -> builder.syncWith(CODEC, AttachmentSyncPredicate.all()));

    /** 붙임 데이터는 접속하기 전에 등록해야 동기화된다. */
    static void init() {
    }
}
