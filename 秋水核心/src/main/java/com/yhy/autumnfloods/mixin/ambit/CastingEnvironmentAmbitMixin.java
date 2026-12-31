package com.yhy.autumnfloods.mixin.ambit;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import com.yhy.autumnfloods.ambit.AmbitService;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 咒法学唯一的世界范围检查。
@Mixin(value = CastingEnvironment.class, remap = false)
abstract class CastingEnvironmentAmbitMixin {
    @Inject(method = "isVecInWorld", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$liftWorldBounds(Vec3 vec, CallbackInfoReturnable<Boolean> cir) {
        if (!AmbitService.INSTANCE.isWorldBoundsLifted((CastingEnvironment) (Object) this)) return;
        // 不检查坐标，极大的数和非有限的数也放行。
        cir.setReturnValue(true);
    }
}
