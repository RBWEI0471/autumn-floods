package com.yhy.autumnfloods.mixin.hex;

import at.petrak.hexcasting.api.casting.ActionRegistryEntry;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import com.yhy.autumnfloods.hex.PatternRewrite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ActionRegistryEntry.class, remap = false)
abstract class ActionPrototypeRewriteMixin {
    @Inject(method = "prototype", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$rewrite(CallbackInfoReturnable<HexPattern> cir) {
        HexPattern pattern = PatternRewrite.override((ActionRegistryEntry) (Object) this);
        if (pattern != null) cir.setReturnValue(pattern);
    }
}
