package com.yhy.autumnfloods.mixin.soul;

import com.yhy.autumnfloods.soul.SoulPlayer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity")
abstract class TrackedEntitySoulMixin {
    @Inject(method = "updatePlayer", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$skipSoul(ServerPlayer player, CallbackInfo ci) {
        if (player instanceof SoulPlayer) ci.cancel();
    }
}
