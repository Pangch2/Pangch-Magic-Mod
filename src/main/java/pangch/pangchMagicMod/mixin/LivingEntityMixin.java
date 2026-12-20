package pangch.pangchMagicMod.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pangch.pangchMagicMod.spell.Afflictions;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {

    /** 기절하거나 얼어붙으면 입력과 AI가 모두 멈춘다. */
    @ModifyReturnValue(method = "isImmobile", at = @At("RETURN"))
    private boolean pangchMagicMod$hold(boolean immobile) {
        return immobile || Afflictions.isHeld((LivingEntity) (Object) this);
    }

    /** 추방된 생물은 몬스터의 눈에도 보이지 않는다. */
    @ModifyReturnValue(method = "canBeSeenAsEnemy", at = @At("RETURN"))
    private boolean pangchMagicMod$vanish(boolean seen) {
        return seen && !((LivingEntity) (Object) this).hasEffect(Afflictions.BANISHED);
    }
}
