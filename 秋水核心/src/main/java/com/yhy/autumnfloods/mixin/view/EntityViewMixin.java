package com.yhy.autumnfloods.mixin.view;

import com.yhy.autumnfloods.view.client.ViewClient;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class EntityViewMixin {
    @Inject(method = "lerpTo", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$smoothCamera(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport,
            CallbackInfo callback) {
        if (ViewClient.redirectMove((Entity) (Object) this, x, y, z)) callback.cancel();
    }
}
