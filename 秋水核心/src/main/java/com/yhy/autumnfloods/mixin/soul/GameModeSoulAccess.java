package com.yhy.autumnfloods.mixin.soul;

import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ServerPlayerGameMode.class)
public interface GameModeSoulAccess {
    @Invoker("setGameModeForPlayer") void autumnfloods$setGameMode(GameType mode, GameType previous);
}
