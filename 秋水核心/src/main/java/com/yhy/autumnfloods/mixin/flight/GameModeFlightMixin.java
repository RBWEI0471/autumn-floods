package com.yhy.autumnfloods.mixin.flight;

import com.yhy.autumnfloods.flight.FlightService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 切换游戏模式和登录读档都经这里按模式重置能力；别的来源仍在时保住许可和飞行状态。
@Mixin(ServerPlayerGameMode.class)
abstract class GameModeFlightMixin {
    @Shadow @Final protected ServerPlayer player;
    @Unique private boolean autumnfloods$wasFlying;

    @Inject(method = "setGameModeForPlayer", at = @At("HEAD"))
    private void autumnfloods$rememberFlying(GameType mode, GameType previous, CallbackInfo callback) {
        autumnfloods$wasFlying = player.getAbilities().flying;
    }

    @Inject(method = "setGameModeForPlayer", at = @At("TAIL"))
    private void autumnfloods$keepFlight(GameType mode, GameType previous, CallbackInfo callback) {
        if (!FlightService.sustained(player)) return;
        player.getAbilities().mayfly = true;
        if (autumnfloods$wasFlying) player.getAbilities().flying = true;
    }
}
