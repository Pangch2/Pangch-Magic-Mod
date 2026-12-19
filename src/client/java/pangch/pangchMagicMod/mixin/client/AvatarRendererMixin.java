package pangch.pangchMagicMod.mixin.client;

import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pangch.pangchMagicMod.meditation.PlayerMeditation;

/** 명상하는 플레이어를 앉은 자세로 그린다. */
@Mixin(AvatarRenderer.class)
abstract class AvatarRendererMixin {

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
    private void pangchMagicMod$sit(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        if (!avatar.hasAttached(PlayerMeditation.SEAT)) return;
        // 탈것에 앉은 자세를 쓰고, 다리가 땅에 닿도록 내린다.
        state.isPassenger = true;
        state.isCrouching = false;
        state.passengerOffset = new Vec3(0, -0.58 * state.scale, 0);
    }
}
