package com.yhy.autumnfloods.mixin.hex;

import at.petrak.hexcasting.api.casting.eval.CastResult;
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation;
import at.petrak.hexcasting.api.casting.iota.Iota;
import com.yhy.autumnfloods.hex.ProbeAction;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CastingVM.class, remap = false)
abstract class CastingVMProbeMixin {
    @Inject(method = "executeInner", at = @At("RETURN"), cancellable = true)
    private void autumnfloods$probe(Iota iota, ServerLevel world, SpellContinuation continuation,
            CallbackInfoReturnable<CastResult> cir) {
        cir.setReturnValue(ProbeAction.handle(iota, (CastingVM) (Object) this, cir.getReturnValue(), continuation));
    }
}
