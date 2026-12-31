package com.yhy.autumnfloods.mixin.flight;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Abilities;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 隐士之飞行、旅者之飞行：原本已经能飞就直接放弃，这里总是用新记录换掉旧的。
@Mixin(targets = "at.petrak.hexcasting.common.casting.actions.spells.OpFlight$Spell", remap = false)
abstract class FlightSpellMixin {
    @Shadow @Final private ServerPlayer target;

    @Redirect(method = "cast(Lat/petrak/hexcasting/api/casting/eval/CastingEnvironment;)V",
            at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/player/Abilities;mayfly:Z",
                    opcode = Opcodes.GETFIELD, remap = true))
    private boolean autumnfloods$alwaysApply(Abilities abilities) {
        return false;
    }

    @Inject(method = "cast(Lat/petrak/hexcasting/api/casting/eval/CastingEnvironment;)V", at = @At("TAIL"))
    private void autumnfloods$hoverInAir(CastingEnvironment env, CallbackInfo callback) {
        if (target.onGround() || target.isInWater() || target.isPassenger()) return;
        com.yhy.autumnfloods.flight.FlightService.INSTANCE.hover(target);
    }
}
