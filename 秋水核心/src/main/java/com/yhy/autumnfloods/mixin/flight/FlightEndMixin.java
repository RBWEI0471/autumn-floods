package com.yhy.autumnfloods.mixin.flight;

import com.yhy.autumnfloods.flight.FlightService;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// 咒法学飞行到期、出圈或换维度时，原版只放过创造和旁观；脚本登记仍在时同样不收回。
@Mixin(targets = "at.petrak.hexcasting.common.casting.actions.spells.OpFlight$Companion", remap = false)
abstract class FlightEndMixin {
    @Redirect(method = "tickDownFlight",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;isCreative()Z", remap = true))
    private boolean autumnfloods$keepOtherSource(ServerPlayer player) {
        return player.isCreative() || FlightService.hasGrant(player);
    }
}
