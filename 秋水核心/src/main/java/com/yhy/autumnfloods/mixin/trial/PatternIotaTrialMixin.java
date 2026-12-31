package com.yhy.autumnfloods.mixin.trial;

import at.petrak.hexcasting.api.casting.PatternShapeMatch;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.iota.PatternIota;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.yhy.autumnfloods.trial.TrialService;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = PatternIota.class, remap = false)
abstract class PatternIotaTrialMixin {
    // 虚拟机刚查过表，直接用它的结果。
    @WrapOperation(method = "lookupAndOperate", at = @At(value = "INVOKE", target =
            "Lat/petrak/hexcasting/common/casting/PatternRegistryManifest;matchPattern(Lat/petrak/hexcasting/api/casting/math/HexPattern;Lat/petrak/hexcasting/api/casting/eval/CastingEnvironment;)Lat/petrak/hexcasting/api/casting/PatternShapeMatch;"))
    private PatternShapeMatch autumnfloods$trial(HexPattern pattern, CastingEnvironment env,
            Operation<PatternShapeMatch> original, @Local(argsOnly = true) boolean inParens) {
        var lookup = original.call(pattern, env);
        var record = TrialService.record(env);
        if (record != null) TrialService.pattern(record, lookup, inParens);
        return lookup;
    }
}
