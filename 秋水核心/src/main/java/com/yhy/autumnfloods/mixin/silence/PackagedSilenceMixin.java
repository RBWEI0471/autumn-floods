package com.yhy.autumnfloods.mixin.silence;

import at.petrak.hexcasting.api.casting.eval.env.PackagedItemCastEnv;
import at.petrak.hexcasting.api.casting.eval.sideeffects.EvalSound;
import at.petrak.hexcasting.common.lib.hex.HexEvalSounds;
import com.yhy.autumnfloods.silence.SilentEnv;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PackagedItemCastEnv.class, remap = false)
abstract class PackagedSilenceMixin {
    @Inject(method = "getSound", at = @At("RETURN"), cancellable = true)
    private void autumnfloods$mute(CallbackInfoReturnable<EvalSound> callback) {
        if (((SilentEnv) this).autumnfloods$silent()) callback.setReturnValue(HexEvalSounds.NOTHING);
    }
}
