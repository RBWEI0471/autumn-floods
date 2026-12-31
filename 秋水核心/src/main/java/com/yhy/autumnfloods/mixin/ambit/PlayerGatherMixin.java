package com.yhy.autumnfloods.mixin.ambit;

import com.yhy.autumnfloods.ambit.MoveGathering;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 玩家覆写了这两个方法，直接走连接，不经 Entity 版。
@Mixin(ServerPlayer.class)
abstract class PlayerGatherMixin {
    @Inject(method = "teleportTo(DDD)V", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$gather(double x, double y, double z, CallbackInfo ci) {
        var player = (ServerPlayer) (Object) this;
        var level = MoveGathering.target(player);
        if (level == null) return;
        MoveGathering.move(player, level, x, y, z);
        ci.cancel();
    }

    @Inject(method = "teleportRelative", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$gatherRelative(double x, double y, double z, CallbackInfo ci) {
        var player = (ServerPlayer) (Object) this;
        var level = MoveGathering.target(player);
        if (level == null) return;
        MoveGathering.move(player, level, player.getX() + x, player.getY() + y, player.getZ() + z);
        ci.cancel();
    }
}
