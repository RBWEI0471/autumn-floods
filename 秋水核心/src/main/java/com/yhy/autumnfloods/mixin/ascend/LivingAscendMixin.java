package com.yhy.autumnfloods.mixin.ascend;

import com.yhy.autumnfloods.ascend.AscendService;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class LivingAscendMixin {
    @Inject(method = "actuallyHurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"))
    private void autumnfloods$damageStart(DamageSource source, float amount, CallbackInfo ci) {
        AscendService.INSTANCE.damageStart((LivingEntity) (Object) this);
    }

    @Inject(method = "actuallyHurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V", shift = At.Shift.AFTER))
    private void autumnfloods$damageEnd(DamageSource source, float amount, CallbackInfo ci) {
        AscendService.INSTANCE.damageEnd((LivingEntity) (Object) this);
    }

    @Inject(method = "getMaxHealth", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$lockMaxHealth(CallbackInfoReturnable<Float> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (AscendService.INSTANCE.locked(self)) cir.setReturnValue(AscendService.INSTANCE.maxHealth(self));
    }

    // 生命值未归零时，直接调用的处死无效。
    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$noDeath(DamageSource source, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (AscendService.INSTANCE.locked(self) && self.getHealth() > 0) ci.cancel();
    }

    @Inject(method = "remove", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$noKillRemoval(Entity.RemovalReason reason, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (reason == Entity.RemovalReason.KILLED && AscendService.INSTANCE.locked(self) && self.getHealth() > 0)
            ci.cancel();
    }
}
