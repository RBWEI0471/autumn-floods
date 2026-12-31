package com.yhy.autumnfloods.mixin.hurtfeedback;

import com.yhy.autumnfloods.hurtfeedback.HurtFeedback;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 本人听到的声音由客户端收伤害事件时放，旁人听到的由服务端放，两路都从这里取声音
@Mixin(Player.class)
public abstract class PlayerHurtSoundMixin {
    @Inject(method = "getHurtSound", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$muteHurtSound(DamageSource source, CallbackInfoReturnable<SoundEvent> result) {
        if (HurtFeedback.muted((Player) (Object) this)) result.setReturnValue(null);
    }
}
