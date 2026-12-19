package pangch.pangchMagicMod.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pangch.pangchMagicMod.vitals.PlayerVitals;

@Mixin(PlayerList.class)
abstract class PlayerListMixin {

    // Fabric의 BEFORE_SAVE는 플레이어 저장보다 늦게 호출돼서 쓸 수 없다.
    @Inject(method = "save", at = @At("HEAD"))
    private void pangch$storeVitals(ServerPlayer player, CallbackInfo ci) {
        PlayerVitals.store(player);
    }
}
