package com.yhy.autumnfloods.mixin.media;

import at.petrak.hexcasting.api.casting.eval.env.PlayerBasedCastEnv;
import com.yhy.autumnfloods.media.MediaService;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** 玩家各施法环境都在这里决定能否用生命支付，见 MediaService。 */
@Mixin(value = PlayerBasedCastEnv.class, remap = false)
abstract class OvercastMediaMixin {
    @ModifyVariable(method = "extractMediaFromInventory", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private boolean autumnfloods$noOvercast(boolean allowOvercast) {
        return MediaService.INSTANCE.overcastAllowed(allowOvercast);
    }
}
