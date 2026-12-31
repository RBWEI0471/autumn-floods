package com.yhy.autumnfloods.mixin.trial;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import com.yhy.autumnfloods.trial.TrialService;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "at.petrak.hexcasting.common.casting.actions.spells.OpConjureBlock$Spell", remap = false)
abstract class ConjureSpellTrialMixin {
    @Shadow @Final private boolean light;

    // 方块真的放下之后才会上色；权限不足等会静默跳过。
    @Inject(method = "cast(Lat/petrak/hexcasting/api/casting/eval/CastingEnvironment;)V", at = @At(value = "INVOKE",
            target = "Lat/petrak/hexcasting/common/blocks/BlockConjured;setColor(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lat/petrak/hexcasting/api/pigment/FrozenPigment;)V"))
    private void autumnfloods$record(CastingEnvironment env, CallbackInfo callback) {
        var record = TrialService.record(env);
        if (record != null && light) record.onLight();
    }
}
