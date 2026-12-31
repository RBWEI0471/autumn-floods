package com.yhy.autumnfloods.mixin.stealth;

import at.petrak.hexcasting.api.casting.iota.EntityIota;
import com.yhy.autumnfloods.stealth.StealthService;
import com.yhy.autumnfloods.stealth.StealthShell;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 取实体、序列化、显示、相等比较都经 getEntity；载荷本身不动，解除后旧引用恢复。
@Mixin(value = EntityIota.class, remap = false)
abstract class EntityIotaStealthMixin {
    @Inject(method = "getEntity", at = @At("RETURN"), cancellable = true)
    private void autumnfloods$shell(CallbackInfoReturnable<Entity> cir) {
        Entity entity = cir.getReturnValue();
        if (StealthService.INSTANCE.anyDeep() && StealthService.INSTANCE.deep(entity))
            cir.setReturnValue(StealthShell.get(entity.getServer()));
    }
}
