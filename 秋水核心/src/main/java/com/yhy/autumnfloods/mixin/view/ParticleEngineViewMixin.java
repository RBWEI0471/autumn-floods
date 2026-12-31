package com.yhy.autumnfloods.mixin.view;

import at.petrak.hexcasting.common.particles.ConjureParticleOptions;
import com.yhy.autumnfloods.view.client.ViewClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 借咒灵视野时它的粒子糊在镜头上：贴着镜头的咒法粒子在本客户端不生成。 */
@Mixin(ParticleEngine.class)
abstract class ParticleEngineViewMixin {
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$clearView(ParticleOptions options, double x, double y, double z,
            double dx, double dy, double dz, CallbackInfoReturnable<Particle> callback) {
        if (options instanceof ConjureParticleOptions && ViewClient.nearCamera(x, y, z)) callback.setReturnValue(null);
    }
}
