package com.yhy.autumnfloods.mixin.silence;

import at.petrak.hexcasting.api.casting.eval.env.StaffCastEnv;
import com.yhy.autumnfloods.silence.SilentEnv;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = StaffCastEnv.class, remap = false)
abstract class StaffSilenceMixin {
    @Redirect(method = "postExecution", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/server/level/ServerLevel;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"))
    private void autumnfloods$defer(ServerLevel level, Player except, double x, double y, double z,
            SoundEvent sound, SoundSource source, float volume, float pitch) {
        ((SilentEnv) this).autumnfloods$defer(() -> level.playSound(except, x, y, z, sound, source, volume, pitch));
    }
}
