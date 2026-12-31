package com.yhy.autumnfloods.mixin.ambit;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.eval.env.PlayerBasedCastEnv;
import com.yhy.autumnfloods.ambit.AmbitService;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 只放开玩家施法环境自身的距离，其他组件叠加的限制照常生效；法术环不在内。
@Mixin(value = PlayerBasedCastEnv.class, remap = false)
abstract class PlayerRangeAmbitMixin {
    @Inject(method = "isVecInRangeEnvironment", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$extendRange(Vec3 vec, CallbackInfoReturnable<Boolean> cir) {
        var caster = ((CastingEnvironment) (Object) this).getCastingEntity();
        if (caster != null && AmbitService.INSTANCE.isExtended(caster)) cir.setReturnValue(true);
    }
}
