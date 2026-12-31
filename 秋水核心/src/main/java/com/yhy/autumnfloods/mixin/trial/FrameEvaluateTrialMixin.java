package com.yhy.autumnfloods.mixin.trial;

import at.petrak.hexcasting.api.casting.SpellList;
import at.petrak.hexcasting.api.casting.eval.CastResult;
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import at.petrak.hexcasting.api.casting.eval.vm.ContinuationFrame;
import at.petrak.hexcasting.api.casting.eval.vm.FrameEvaluate;
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation;
import com.llamalad7.mixinextras.sugar.Local;
import com.yhy.autumnfloods.trial.TrialFrame;
import com.yhy.autumnfloods.trial.TrialNode;
import com.yhy.autumnfloods.trial.TrialService;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FrameEvaluate.class, remap = false)
abstract class FrameEvaluateTrialMixin implements TrialFrame {
    @Shadow public abstract SpellList getList();
    @Unique private TrialNode autumnfloods$run;

    @Override public TrialNode autumnfloods$node() { return autumnfloods$run; }
    @Override public void autumnfloods$node(TrialNode node) { autumnfloods$run = node; }

    @Inject(method = "evaluate", at = @At("HEAD"))
    private void autumnfloods$running(SpellContinuation continuation, ServerLevel level, CastingVM harness,
            CallbackInfoReturnable<CastResult> callback) {
        var record = TrialService.record(harness.getEnv());
        if (record != null && record.checkingSelfRuns()) {
            if (autumnfloods$run == null) autumnfloods$run = new TrialNode(getList(), 0, null);
            record.onFrame(autumnfloods$run);
        }
    }

    @ModifyArg(method = "evaluate", at = @At(value = "INVOKE", target =
            "Lat/petrak/hexcasting/api/casting/eval/vm/SpellContinuation;pushFrame(Lat/petrak/hexcasting/api/casting/eval/vm/ContinuationFrame;)Lat/petrak/hexcasting/api/casting/eval/vm/SpellContinuation;"))
    private ContinuationFrame autumnfloods$carry(ContinuationFrame rest,
            @Local(argsOnly = true) CastingVM harness) {
        var record = TrialService.record(harness.getEnv());
        if (record != null && record.checkingSelfRuns()) {
            ((TrialFrame) rest).autumnfloods$node(autumnfloods$run);
        }
        return rest;
    }
}
