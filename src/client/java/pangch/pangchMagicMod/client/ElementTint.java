package pangch.pangchMagicMod.client;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import pangch.pangchMagicMod.craft.MagicContent;
import pangch.pangchMagicMod.craft.SpellBookItem;
import pangch.pangchMagicMod.spell.Magic;

/** 스크롤의 인장에 입히는 계열색 */
record ElementTint() implements ItemTintSource {

    static final MapCodec<ElementTint> CODEC = MapCodec.unit(new ElementTint());

    @Override
    public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner) {
        Magic magic = stack.get(MagicContent.MAGIC);
        return magic == null ? MagicCircle.color(SpellBookItem.glyphs(stack, 0)) : ARGB.opaque(magic.element().color);
    }

    @Override
    public MapCodec<ElementTint> type() {
        return CODEC;
    }
}
