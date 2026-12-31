package com.yhy.autumnfloods.mixin.hex;

import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import com.yhy.autumnfloods.hex.QuoteState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = CastingVM.class, remap = false)
abstract class CastingVMQuoteMixin {
    @Shadow private CastingImage image;

    @ModifyArg(method = "queueExecuteAndWrapIotas", index = 0, at = @At(value = "INVOKE", target =
            "Lat/petrak/hexcasting/api/casting/eval/ExecutionClientView;<init>(ZLat/petrak/hexcasting/api/casting/eval/ResolvedPatternType;Ljava/util/List;Lnet/minecraft/nbt/CompoundTag;)V"))
    private boolean autumnfloods$keepPendingQuoteOpen(boolean clear) {
        return clear && !QuoteState.isPending(image);
    }
}
