package pangch.pangchMagicMod.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pangch.pangchMagicMod.client.BodyLooks;

/** 추방된 몸을 감추고 변이한 몸을 짐승으로 바꿔 그린다. */
@Mixin(LevelExtractor.class)
abstract class LevelExtractorMixin {

    @ModifyReturnValue(method = "isEntityVisible", at = @At("RETURN"))
    private boolean pangchMagicMod$hide(boolean visible, @Local(argsOnly = true) Entity entity) {
        return visible && !BodyLooks.isHidden(entity);
    }

    /** 1인칭의 손은 사람의 상태에서 그리므로 월드에 그리는 몸만 바꾼다. */
    @WrapOperation(method = "extractVisibleEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;extractEntity(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"))
    private EntityRenderState pangchMagicMod$disguise(LevelExtractor extractor, Entity entity, float partialTick, Operation<EntityRenderState> original) {
        return original.call(extractor, BodyLooks.shown(entity), partialTick);
    }
}
