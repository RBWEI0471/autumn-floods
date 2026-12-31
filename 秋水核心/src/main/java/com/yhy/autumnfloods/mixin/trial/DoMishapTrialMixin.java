package com.yhy.autumnfloods.mixin.trial;

import at.petrak.hexcasting.api.casting.eval.sideeffects.OperatorSideEffect;
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import com.yhy.autumnfloods.trial.TrialService;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = OperatorSideEffect.DoMishap.class, remap = false)
abstract class DoMishapTrialMixin {
    @Inject(method = "performEffect", at = @At("HEAD"))
    private void autumnfloods$record(CastingVM harness, CallbackInfo callback) {
        var record = TrialService.record(harness.getEnv());
        if (record != null) record.onMishap();
    }
}
