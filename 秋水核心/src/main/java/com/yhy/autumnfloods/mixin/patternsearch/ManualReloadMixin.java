package com.yhy.autumnfloods.mixin.patternsearch;

import com.yhy.autumnfloods.patternsearch.PatternCatalog;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vazkii.patchouli.client.book.ClientBookRegistry;

@Mixin(value = ClientBookRegistry.class, remap = false)
abstract class ManualReloadMixin {
    @Inject(method = "reload", at = @At("RETURN"))
    private void autumnfloods$reloaded(CallbackInfo info) {
        PatternCatalog.invalidate();
    }
}
