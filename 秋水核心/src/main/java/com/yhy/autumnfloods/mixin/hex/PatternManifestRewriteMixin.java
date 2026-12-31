package com.yhy.autumnfloods.mixin.hex;

import at.petrak.hexcasting.common.casting.PatternRegistryManifest;
import com.yhy.autumnfloods.hex.PatternRewrite;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PatternRegistryManifest.class, remap = false)
abstract class PatternManifestRewriteMixin {
    @Inject(method = "processRegistry", at = @At("HEAD"))
    private static void autumnfloods$rewrite(ServerLevel world, CallbackInfo ci) {
        PatternRewrite.resolve();
    }
}
