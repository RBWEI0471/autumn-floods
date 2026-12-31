package com.yhy.autumnfloods.mixin.imprison;
import com.yhy.autumnfloods.imprison.ImprisonService;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingImprisonMixin {
    @Inject(method = "randomTeleport", at = @At("HEAD"), cancellable = true)
    private void af$holdRandomTeleport(CallbackInfoReturnable<Boolean> cir) {
        if (ImprisonService.locked((LivingEntity) (Object) this)) cir.setReturnValue(false);
    }
}
