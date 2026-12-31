package com.yhy.autumnfloods.mixin.ambit;

import com.yhy.autumnfloods.ambit.MoveGathering;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// teleportRelative、teleportToWithTicket、randomTeleport 都汇到这里。
@Mixin(Entity.class)
abstract class EntityGatherMixin {
    @Inject(method = "teleportTo(DDD)V", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$gather(double x, double y, double z, CallbackInfo ci) {
        var entity = (Entity) (Object) this;
        var level = MoveGathering.target(entity);
        if (level == null) return;
        MoveGathering.move(entity, level, x, y, z);
        ci.cancel();
    }
}
