package com.yhy.autumnfloods.mixin.phase;

import com.yhy.autumnfloods.phase.PhaseService;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "ram.talia.hexal.common.entities.BaseWisp", remap = false)
abstract class WispPhaseMixin {
    @Inject(method = "maxMove", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$passThrough(Vec3 step, CallbackInfoReturnable<Vec3> callback) {
        if (PhaseService.INSTANCE.isPhasing((Entity) (Object) this)) callback.setReturnValue(step);
    }
}
