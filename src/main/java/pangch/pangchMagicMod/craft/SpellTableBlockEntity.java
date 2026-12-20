package pangch.pangchMagicMod.craft;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** 제작대 위의 책. 저장할 것은 없고, 클라이언트가 책장을 넘기는 시각만 기억한다. */
public final class SpellTableBlockEntity extends BlockEntity {

    /** 책장을 마지막으로 넘기기 시작한 월드 시각 */
    public long flippedAt;

    SpellTableBlockEntity(BlockPos pos, BlockState state) {
        super(MagicContent.SPELL_TABLE_ENTITY, pos, state);
    }
}
