package com.yhy.autumnfloods.mixin.stealth;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yhy.autumnfloods.stealth.StealthObserver;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 在调用点包住整个实体运算：时停等在两个外层方法开头取消，不能靠开头和结尾成对注入。
@Mixin(ServerLevel.class)
abstract class ServerLevelStealthMixin {
    @WrapOperation(method = "tickNonPassenger", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;tick()V"))
    private void autumnfloods$tick(Entity entity, Operation<Void> original) {
        var previous = StealthObserver.enter(entity, false);
        try {
            original.call(entity);
        } finally {
            StealthObserver.restore(previous);
        }
    }

    @WrapOperation(method = "tickPassenger", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;rideTick()V"))
    private void autumnfloods$rideTick(Entity entity, Operation<Void> original) {
        var previous = StealthObserver.enter(entity, false);
        try {
            original.call(entity);
        } finally {
            StealthObserver.restore(previous);
        }
    }
}
