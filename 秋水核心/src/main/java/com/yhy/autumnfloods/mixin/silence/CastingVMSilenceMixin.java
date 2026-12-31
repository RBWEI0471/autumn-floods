package com.yhy.autumnfloods.mixin.silence;

import at.petrak.hexcasting.api.casting.eval.CastResult;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.eval.ExecutionClientView;
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import at.petrak.hexcasting.common.lib.hex.HexEvalSounds;
import com.yhy.autumnfloods.silence.SilenceService;
import com.yhy.autumnfloods.silence.SilentEnv;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CastingVM.class, remap = false)
abstract class CastingVMSilenceMixin {
    @Shadow public abstract CastingEnvironment getEnv();

    @ModifyArg(method = "queueExecuteAndWrapIotas", at = @At(value = "INVOKE",
            target = "Lat/petrak/hexcasting/api/casting/eval/CastingEnvironment;postExecution(Lat/petrak/hexcasting/api/casting/eval/CastResult;)V"))
    private CastResult autumnfloods$mute(CastResult result) {
        if (!SilenceService.INSTANCE.isSilent(getEnv())) return result;
        return result.copy(result.getCast(), result.getContinuation(), result.getNewData(), result.getSideEffects(),
                result.getResolutionType(), HexEvalSounds.NOTHING);
    }

    // 法杖和法术环的音效延到整段执行完再放：后面的图案静音时，前面的也一起消掉。
    @Inject(method = "queueExecuteAndWrapIotas", at = @At("RETURN"))
    private void autumnfloods$flush(CallbackInfoReturnable<ExecutionClientView> callback) {
        ((SilentEnv) getEnv()).autumnfloods$flush(!SilenceService.INSTANCE.isSilent(getEnv()));
    }
}
