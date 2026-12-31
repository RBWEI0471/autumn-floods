package com.yhy.autumnfloods.mixin.storage;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 没对着枢纽施放时，Hexal 会把长期和临时绑定一起解除。复写是临时绑定，只该清临时的。
@Mixin(targets = "ram.talia.hexal.common.casting.actions.spells.motes.OpBindStorage$Spell", remap = false)
abstract class OpBindStorageMixin {
    @Shadow @Final private BlockPos pos;
    @Shadow @Final private boolean isTemporaryBinding;

    @Inject(method = "cast(Lat/petrak/hexcasting/api/casting/eval/CastingEnvironment;Lat/petrak/hexcasting/api/casting/eval/vm/CastingImage;)Lat/petrak/hexcasting/api/casting/eval/vm/CastingImage;",
            at = @At("HEAD"), cancellable = true)
    private void autumnfloods$clearTemporaryOnly(CastingEnvironment env, CastingImage image, CallbackInfoReturnable<CastingImage> callback) {
        if (pos != null || !isTemporaryBinding) return;
        CompoundTag userData = image.getUserData().copy();
        userData.remove("hexal:temp_storage");
        callback.setReturnValue(image.copy(image.getStack(), image.getParenCount(), image.getParenthesized(),
                image.getEscapeNext(), image.getOpsConsumed(), userData));
    }
}
