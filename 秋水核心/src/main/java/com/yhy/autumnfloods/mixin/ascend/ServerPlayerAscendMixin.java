package com.yhy.autumnfloods.mixin.ascend;

import com.yhy.autumnfloods.ascend.AscendService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// ServerPlayer.die 不调用父类实现。
@Mixin(ServerPlayer.class)
abstract class ServerPlayerAscendMixin {
    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$noDeath(DamageSource source, CallbackInfo ci) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        if (AscendService.INSTANCE.locked(self) && self.getHealth() > 0) ci.cancel();
    }
}
