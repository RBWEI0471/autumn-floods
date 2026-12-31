package com.yhy.autumnfloods.mixin.stealth;

import com.yhy.autumnfloods.stealth.StealthObserver;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 脚本施加隐藏的非玩家生物走基类的旁观判定；玩家在 ServerPlayerStealthMixin。
@Mixin(Entity.class)
abstract class EntitySpectatorStealthMixin {
    @Inject(method = "isSpectator", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$spectator(CallbackInfoReturnable<Boolean> cir) {
        if (StealthObserver.seesAsSpectator((Entity) (Object) this)) cir.setReturnValue(true);
    }
}
