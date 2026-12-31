package com.yhy.autumnfloods.mixin.media;

import at.petrak.hexcasting.api.casting.eval.env.PlayerBasedCastEnv;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PlayerBasedCastEnv.class, remap = false)
public abstract class ZeroCostMediaMixin {
    // 费用为 0 就不扫背包，也不记媒质统计、不触发消耗进度。Pre/Post 扣费组件在外层，照常运行。
    @Inject(method = "extractMediaFromInventory", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$skipZeroCost(long costLeft, boolean allowOvercast, boolean simulate,
            CallbackInfoReturnable<Long> callback) {
        if (costLeft <= 0) callback.setReturnValue(costLeft);
    }
}
