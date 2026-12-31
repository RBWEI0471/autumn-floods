package com.yhy.autumnfloods.mixin.hex;

import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import at.petrak.hexcasting.api.casting.eval.vm.FrameEvaluate;
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation;
import com.llamalad7.mixinextras.sugar.Local;
import com.yhy.autumnfloods.hex.ReflectAction;
import com.yhy.autumnfloods.hex.ReflectFrame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = FrameEvaluate.class, remap = false)
abstract class FrameEvaluateMixin {
    @ModifyArg(method = "evaluate", index = 2, at = @At(value = "INVOKE", target =
            "Lat/petrak/hexcasting/api/casting/eval/vm/CastingVM;executeInner(Lat/petrak/hexcasting/api/casting/iota/Iota;Lnet/minecraft/server/level/ServerLevel;Lat/petrak/hexcasting/api/casting/eval/vm/SpellContinuation;)Lat/petrak/hexcasting/api/casting/eval/CastResult;"))
    private SpellContinuation autumnfloods$reflect(SpellContinuation next,
            @Local(argsOnly = true) SpellContinuation continuation, @Local(argsOnly = true) CastingVM harness) {
        var frame = (FrameEvaluate) (Object) this;
        var list = frame.getList();
        var image = harness.getImage();
        if (!ReflectAction.is(list.getCar()) || image.getParenCount() > 0 || image.getEscapeNext()
                || !list.getCdr().getNonEmpty()) {
            return next;
        }
        return continuation.pushFrame(new ReflectFrame(list.getCdr(), frame.isMetacasting()));
    }
}
