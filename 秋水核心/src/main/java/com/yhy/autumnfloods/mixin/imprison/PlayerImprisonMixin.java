package com.yhy.autumnfloods.mixin.imprison;
import com.yhy.autumnfloods.imprison.ImprisonService;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public abstract class PlayerImprisonMixin {
    @Inject(method = "teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDFF)V", at = @At("HEAD"), cancellable = true)
    private void af$holdDimensionTeleport(CallbackInfo ci) {
        if (ImprisonService.locked((ServerPlayer) (Object) this)) ci.cancel();
    }
    @Inject(method = "teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDLjava/util/Set;FF)Z", at = @At("HEAD"), cancellable = true)
    private void af$holdTeleport(CallbackInfoReturnable<Boolean> cir) {
        if (ImprisonService.locked((ServerPlayer) (Object) this)) cir.setReturnValue(false);
    }
}
