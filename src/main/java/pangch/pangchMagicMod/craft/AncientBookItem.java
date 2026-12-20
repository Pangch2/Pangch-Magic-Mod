package pangch.pangchMagicMod.craft;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import pangch.pangchMagicMod.spell.Growth;

/** 구조물에서 나오는 유물. 읽으면 다음 제작 방식을 깨닫고 사라진다. */
final class AncientBookItem extends Item {

    AncientBookItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer reader)) return InteractionResult.SUCCESS;
        if (!Growth.study(reader)) return InteractionResult.FAIL;
        player.getItemInHand(hand).consume(1, player);
        return InteractionResult.SUCCESS;
    }
}
