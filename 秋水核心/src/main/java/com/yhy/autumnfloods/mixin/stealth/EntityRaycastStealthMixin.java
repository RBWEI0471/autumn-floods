package com.yhy.autumnfloods.mixin.stealth;

import at.petrak.hexcasting.common.casting.actions.raycast.OpEntityRaycast;
import com.yhy.autumnfloods.stealth.StealthService;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// 咒法学的实体射线不看 isPickable，另在候选条件里排除深层玩家。
@Mixin(value = OpEntityRaycast.class, remap = false)
abstract class EntityRaycastStealthMixin {
    @ModifyVariable(method = "getEntityHitResult", at = @At("HEAD"), argsOnly = true)
    private Predicate<Entity> autumnfloods$passThrough(Predicate<Entity> filter) {
        return filter.and(entity -> !StealthService.INSTANCE.deep(entity));
    }
}
