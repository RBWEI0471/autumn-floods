package com.yhy.autumnfloods.mixin.view;

import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.yhy.autumnfloods.view.client.ViewClient;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 远看时按有夜视计算亮度；只改画面，不给玩家添加药水效果。 */
@Mixin(LightTexture.class)
abstract class LightTextureViewMixin {
    @WrapOperation(method = "updateLightTexture", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;hasEffect(Lnet/minecraft/world/effect/MobEffect;)Z"))
    private boolean autumnfloods$nightVision(LocalPlayer player, MobEffect effect, Operation<Boolean> original) {
        return effect == MobEffects.NIGHT_VISION && ViewClient.viewing() || original.call(player, effect);
    }
}
