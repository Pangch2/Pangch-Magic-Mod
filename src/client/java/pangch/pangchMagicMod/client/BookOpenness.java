package pangch.pangchMagicMod.client;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import pangch.pangchMagicMod.craft.SpellBookItem;
import pangch.pangchMagicMod.spell.CastCircle;
import pangch.pangchMagicMod.spell.PlayerCasts;

/** 손에 든 마법서가 펼쳐진 정도. 영창하는 동안 펼쳐지고, 끝나면 덮인다. 책 모델을 고르는 데 쓴다. */
record BookOpenness() implements RangeSelectItemModelProperty {

    private static final float TURN_TICKS = 6;
    static final MapCodec<BookOpenness> CODEC = MapCodec.unit(new BookOpenness());

    @Override
    public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        if (level == null || owner == null || !(owner.asLivingEntity() instanceof Player player) || SpellBookItem.held(player) != stack) return 0;
        CastCircle circle = player.getAttached(PlayerCasts.CIRCLE);
        if (circle == null) return 0;
        float turned = Math.min(1, (level.getGameTime() - circle.since()) / TURN_TICKS);
        if (MagicCircle.finished(circle)) return 1 - turned;
        return circle.phrase() > 0 ? 1 : turned;
    }

    @Override
    public MapCodec<BookOpenness> type() {
        return CODEC;
    }
}
