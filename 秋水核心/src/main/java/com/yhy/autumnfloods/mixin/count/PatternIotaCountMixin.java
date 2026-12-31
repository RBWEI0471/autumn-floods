package com.yhy.autumnfloods.mixin.count;

import at.petrak.hexcasting.api.casting.PatternShapeMatch;
import at.petrak.hexcasting.api.casting.castables.Action;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.eval.OperationResult;
import at.petrak.hexcasting.api.casting.eval.ParenthesizedOperationResult;
import at.petrak.hexcasting.api.casting.eval.ResolvedPatternType;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.PatternIota;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.yhy.autumnfloods.count.CountService;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 在图案实际执行处计数：抛事故的到不了这里。 */
@Mixin(value = PatternIota.class, remap = false)
abstract class PatternIotaCountMixin {
    @WrapOperation(method = "lookupAndOperate", at = @At(value = "INVOKE",
            target = "Lat/petrak/hexcasting/api/casting/castables/Action;operate(Lat/petrak/hexcasting/api/casting/eval/CastingEnvironment;Lat/petrak/hexcasting/api/casting/eval/vm/CastingImage;Lat/petrak/hexcasting/api/casting/eval/vm/SpellContinuation;)Lat/petrak/hexcasting/api/casting/eval/OperationResult;"))
    private OperationResult autumnfloods$count(Action action, CastingEnvironment env, CastingImage image,
            SpellContinuation continuation, Operation<OperationResult> original,
            @Local PatternShapeMatch lookup) {
        OperationResult result = original.call(action, env, image, continuation);
        CountService.INSTANCE.record(env, lookup, result.getSideEffects());
        return result;
    }

    // 内省中只记下的图案是 ESCAPED，不算。
    @WrapOperation(method = "lookupAndOperate", at = @At(value = "INVOKE",
            target = "Lat/petrak/hexcasting/api/casting/castables/Action;operateInParens(Lat/petrak/hexcasting/api/casting/eval/CastingEnvironment;Lat/petrak/hexcasting/api/casting/eval/vm/CastingImage;Lat/petrak/hexcasting/api/casting/eval/vm/SpellContinuation;Lat/petrak/hexcasting/api/casting/iota/Iota;)Lat/petrak/hexcasting/api/casting/eval/ParenthesizedOperationResult;"))
    private ParenthesizedOperationResult autumnfloods$countInParens(Action action, CastingEnvironment env,
            CastingImage image, SpellContinuation continuation, Iota iota,
            Operation<ParenthesizedOperationResult> original, @Local PatternShapeMatch lookup) {
        ParenthesizedOperationResult result = original.call(action, env, image, continuation, iota);
        if (result.getResolutionType() != ResolvedPatternType.ESCAPED)
            CountService.INSTANCE.record(env, lookup, result.getSideEffects());
        return result;
    }
}
