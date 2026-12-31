package com.yhy.autumnfloods.mixin.paralysis;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yhy.autumnfloods.paralysis.ParalysisService;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 只换掉实体自身的 tick；旧位置、tickCount 和乘客仍照原版走，时停在更外层取消。
@Mixin(ClientLevel.class)
abstract class ClientLevelParalysisMixin {
    @WrapOperation(method = "tickNonPassenger", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;tick()V"))
    private void autumnfloods$paralyzedTick(Entity entity, Operation<Void> original) {
        ParalysisService.runTick(entity, original);
    }

    @WrapOperation(method = "tickPassenger", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;rideTick()V"))
    private void autumnfloods$paralyzedRideTick(Entity entity, Operation<Void> original) {
        ParalysisService.runRideTick(entity, original);
    }
}
