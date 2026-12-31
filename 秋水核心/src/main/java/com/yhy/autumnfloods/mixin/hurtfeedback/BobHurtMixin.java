package com.yhy.autumnfloods.mixin.hurtfeedback;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yhy.autumnfloods.hurtfeedback.HurtFeedback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class BobHurtMixin {
    // 死亡时的镜头歪倒走同一方法，保留
    @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$noShake(PoseStack pose, float partialTick, CallbackInfo info) {
        if (Minecraft.getInstance().getCameraEntity() instanceof LivingEntity camera
                && !camera.isDeadOrDying() && HurtFeedback.muted(camera)) info.cancel();
    }
}
