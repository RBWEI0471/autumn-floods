package com.yhy.autumnfloods.mixin.trial;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.eval.OperationResult;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation;
import at.petrak.hexcasting.common.casting.actions.eval.OpEval;
import com.yhy.autumnfloods.trial.TrialService;
import com.yhy.autumnfloods.trial.TrialFrame;
import at.petrak.hexcasting.api.casting.eval.vm.FrameEvaluate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = OpEval.class, remap = false)
abstract class OpEvalTrialMixin {
    @Inject(method = "operate", at = @At("RETURN"))
    private void autumnfloods$hermes(CastingEnvironment env, CastingImage image, SpellContinuation continuation,
            CallbackInfoReturnable<OperationResult> callback) {
        var record = TrialService.record(env);
        if (record == null) return;
        record.onHermes(image.getStack());
        if (!record.checkingSelfRuns()) return;
        var next = (SpellContinuation.NotDone) callback.getReturnValue().getNewContinuation();
        var frame = (FrameEvaluate) next.getFrame();
        ((TrialFrame) (Object) frame).autumnfloods$node(record.enter(frame.getList(), image.getStack()));
    }
}
