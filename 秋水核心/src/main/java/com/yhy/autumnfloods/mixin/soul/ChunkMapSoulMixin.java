package com.yhy.autumnfloods.mixin.soul;

import com.yhy.autumnfloods.soul.SoulPlayer;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 分身不参与区块加载和实体追踪。 */
@Mixin(ChunkMap.class)
abstract class ChunkMapSoulMixin {
    @Inject(method = "updatePlayerStatus", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$skipStatus(ServerPlayer player, boolean added, CallbackInfo ci) {
        if (player instanceof SoulPlayer) ci.cancel();
    }

    @Inject(method = "move", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$skipMove(ServerPlayer player, CallbackInfo ci) {
        if (player instanceof SoulPlayer) ci.cancel();
    }
}
