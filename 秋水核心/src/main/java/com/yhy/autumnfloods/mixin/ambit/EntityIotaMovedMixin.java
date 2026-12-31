package com.yhy.autumnfloods.mixin.ambit;

import at.petrak.hexcasting.api.casting.iota.EntityIota;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 非玩家实体跨维度时原版按原 UUID 重建，iota 里还是旧对象；改指向新实体。
@Mixin(value = EntityIota.class, remap = false)
abstract class EntityIotaMovedMixin {
    @Inject(method = "getEntity", at = @At("RETURN"), cancellable = true)
    private void autumnfloods$follow(CallbackInfoReturnable<Entity> cir) {
        Entity old = cir.getReturnValue();
        if (old.getRemovalReason() != Entity.RemovalReason.CHANGED_DIMENSION || old.getServer() == null) return;
        for (ServerLevel level : old.getServer().getAllLevels()) {
            Entity moved = level.getEntity(old.getUUID());
            if (moved != null) {
                cir.setReturnValue(moved);
                return;
            }
        }
    }
}
