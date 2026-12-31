package com.yhy.autumnfloods.mixin.ascend;

import com.yhy.autumnfloods.ascend.AscendService;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 玩家的伤害结算另有一份实现。
@Mixin(Player.class)
abstract class PlayerAscendMixin {
    @Inject(method = "actuallyHurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;setHealth(F)V"))
    private void autumnfloods$damageStart(DamageSource source, float amount, CallbackInfo ci) {
        AscendService.INSTANCE.damageStart((LivingEntity) (Object) this);
    }

    @Inject(method = "actuallyHurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;setHealth(F)V", shift = At.Shift.AFTER))
    private void autumnfloods$damageEnd(DamageSource source, float amount, CallbackInfo ci) {
        AscendService.INSTANCE.damageEnd((LivingEntity) (Object) this);
    }
}
