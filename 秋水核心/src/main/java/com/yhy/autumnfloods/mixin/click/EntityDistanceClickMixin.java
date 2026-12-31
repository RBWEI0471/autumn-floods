package com.yhy.autumnfloods.mixin.click;

import com.yhy.autumnfloods.click.ClickService;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 原版方块界面的距离判断（含 Container.stillValidBlockEntity）都落在这个方法上；接口静态方法本身注入不了。
@Mixin(Entity.class)
public abstract class EntityDistanceClickMixin {
    @Inject(method = "distanceToSqr(DDD)D", at = @At("HEAD"), cancellable = true)
    private void af$remoteMenu(double x, double y, double z, CallbackInfoReturnable<Double> cir) {
        if (ClickService.INSTANCE.ignoresDistance(this)) cir.setReturnValue(0.0);
    }
}
