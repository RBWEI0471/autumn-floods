package com.yhy.autumnfloods.mixin.soul;

import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ServerPlayer.class)
public interface ServerPlayerSoulAccess {
    @Accessor("spawnInvulnerableTime") void autumnfloods$setSpawnInvulnerableTime(int ticks);
}
