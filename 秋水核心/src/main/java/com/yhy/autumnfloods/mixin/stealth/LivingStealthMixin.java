package com.yhy.autumnfloods.mixin.stealth;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yhy.autumnfloods.stealth.StealthObserver;
import com.yhy.autumnfloods.stealth.StealthService;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class LivingStealthMixin {
    // 生物思考期间，别的对生物隐藏者被当作旁观者。
    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;serverAiStep()V"))
    private void autumnfloods$think(LivingEntity self, Operation<Void> original) {
        if (self.level().isClientSide) {
            original.call(self);
            return;
        }
        var previous = StealthObserver.enter(self, true);
        try {
            original.call(self);
        } finally {
            StealthObserver.restore(previous);
        }
    }

    // 战斗索敌条件和 canAttack 都经过这里。
    @Inject(method = "canBeSeenAsEnemy", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$notEnemy(CallbackInfoReturnable<Boolean> cir) {
        if (StealthService.INSTANCE.hiddenFromMobs((LivingEntity) (Object) this)) cir.setReturnValue(false);
    }

    // 深层不可被选中：投射物（经 canBeHitByProjectile）和射线穿过去。
    @Inject(method = "isPickable", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$unpickable(CallbackInfoReturnable<Boolean> cir) {
        if (StealthService.INSTANCE.deep((LivingEntity) (Object) this)) cir.setReturnValue(false);
    }
}
