package com.yhy.autumnfloods.mixin.stealth;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.common.casting.actions.selectors.OpGetEntitiesBy;
import com.yhy.autumnfloods.stealth.StealthService;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 咒法的统一选取判定：深层与旁观者一样不被选取。
@Mixin(value = OpGetEntitiesBy.Companion.class, remap = false)
abstract class SelectableStealthMixin {
    @Inject(method = "isReasonablySelectable", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$unselectable(CastingEnvironment env, Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (StealthService.INSTANCE.deep(entity)) cir.setReturnValue(false);
    }
}
