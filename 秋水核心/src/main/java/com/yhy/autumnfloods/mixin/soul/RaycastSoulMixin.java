package com.yhy.autumnfloods.mixin.soul;

import at.petrak.hexcasting.common.casting.actions.raycast.OpEntityRaycast;
import com.yhy.autumnfloods.soul.SoulPlayer;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// 分身与本体重合，射线起点在本体箱内会直接返回本体。
@Mixin(value = OpEntityRaycast.class, remap = false)
abstract class RaycastSoulMixin {
    @ModifyVariable(method = "getEntityHitResult", at = @At("HEAD"), argsOnly = true)
    private Predicate<Entity> autumnfloods$skipOwner(Predicate<Entity> filter, Entity shooter) {
        if (!(shooter instanceof SoulPlayer soul)) return filter;
        return filter.and(entity -> entity != soul.owner());
    }
}
