package pangch.pangchMagicMod.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pangch.pangchMagicMod.client.AgingDeath;
import pangch.pangchMagicMod.client.BodyLooks;

/** 늙어 죽거나 마법에 걸린 몸의 자세와 색을 바꾼다. */
@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererMixin {

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
    private void pangchMagicMod$wither(LivingEntity entity, LivingEntityRenderState state, float partialTick, CallbackInfo ci) {
        AgingDeath.wither(entity, state, partialTick);
        BodyLooks.extract(entity, state);
    }

    @ModifyReturnValue(method = "getModelTint", at = @At("RETURN"))
    private int pangchMagicMod$darken(int tint, LivingEntityRenderState state) {
        Integer look = state.getData(BodyLooks.TINT);
        if (look != null) tint = ARGB.multiply(tint, look);
        Float progress = state.getData(AgingDeath.PROGRESS);
        return progress == null ? tint : ARGB.multiply(tint, ARGB.srgbLerp(progress, 0xFFFFFFFF, 0xFF504C46));
    }

    /** 흰색을 덧씌우면 원래 색이 빠져 잿빛이 된다. */
    @ModifyReturnValue(method = "getWhiteOverlayProgress", at = @At("RETURN"))
    private float pangchMagicMod$bleach(float white, LivingEntityRenderState state) {
        Float progress = state.getData(AgingDeath.PROGRESS);
        return progress == null ? white : progress * 0.7f;
    }
}
